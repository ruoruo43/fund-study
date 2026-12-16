package app.lumos.fund

import android.content.Context
import androidx.core.content.edit
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class ApiConfig(val url:String="", val model:String="", val saved:Boolean=false, val hasKey:Boolean=false)

class Vault(context: Context) {
    private val prefs=context.getSharedPreferences("protected_api_v1",Context.MODE_PRIVATE)
    private val alias="fundstudy.secrets.v1"
    private val temp=mutableMapOf<String,String>()
    private val ks get()=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun key(create: Boolean):SecretKey {
        (ks.getKey(alias,null) as? SecretKey)?.let{return it}
        check(create)
        val g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
        return g.generateKey()
    }
    private fun encode(name:String,text:String):String {
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE,key(true))
        c.updateAAD(name.toByteArray())
        check(c.iv.size==12)
        return Base64.encodeToString(c.iv+c.doFinal(text.toByteArray()),Base64.NO_WRAP)
    }
    @Synchronized fun token(name:String):String {
        temp[name]?.let{return it}
        val enc=prefs.getString(name,null) ?: return ""
        return try {
            val bytes=Base64.decode(enc,Base64.NO_WRAP)
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(false),GCMParameterSpec(128,bytes,0,12))
            cipher.updateAAD(name.toByteArray())
            String(cipher.doFinal(bytes,12,bytes.size-12),Charsets.UTF_8)
        } catch (_:Exception) { throw UserError("设备密钥不可用，请重新配置凭据") }
    }
    @Synchronized fun config():ApiConfig {
        val name=apiName()
        return ApiConfig(prefs.getString("url","")!!,prefs.getString("model","")!!,prefs.contains(name),has(name))
    }
    fun apiName(url:String=prefs.getString("url","")!!)="api:"+digest(url.toByteArray())
    @Synchronized fun has(name:String)=temp.containsKey(name)||prefs.contains(name)
    @Synchronized fun saveApi(url:String,model:String,secret:String,remember:Boolean) {
        val endpoint=Policy.endpoint(url)
        val m=Policy.model(model)
        val old=apiName()
        val name=apiName(endpoint)
        if(secret.isBlank() && name!=old && has(old))throw UserError("更改地址需重新输入令牌，原令牌不会转发")
        val value=secret.trim().ifEmpty { token(name) }
        Policy.credential(value)
        val editor=prefs.edit().remove(old).putString("url",endpoint).putString("model",m)
        if(remember && value.isNotEmpty())editor.putString(name,encode(name,value)) else editor.remove(name)
        if(!editor.commit())throw UserError("保存设置失败")
        temp.remove(old)
        if(!remember && value.isNotEmpty())temp[name]=value
    }
    @Synchronized fun forgetApi() {
        temp.remove(apiName())
        prefs.edit { remove(apiName()).remove("url").remove("model") }
    }
    // Remove the obsolete updater credential without decrypting it or touching the AI token.
    init {
        if(prefs.contains("github"))prefs.edit { remove("github") }
    }
    @Synchronized fun clearTemp()=temp.clear()
}

class Progress(context:Context) {
    private val prefs=context.getSharedPreferences("progress_v1",Context.MODE_PRIVATE)
    fun course()=prefs.getInt("subject",1).takeIf { it in Course.names }?:1
    fun select(s:Int){prefs.edit { putInt("subject",s) }}
    fun update(s:Int,id:String,r:Record){
        val obj=JSONObject().put("n",r.times).put("ok",r.hits).put("miss",r.wrong).put("run",r.streak)
            .put("pending",r.pending).put("answer",r.recent).put("star",r.star).put("time",r.time)
        prefs.edit { putString("q$s:$id",obj.toString()) }
    }
    fun records(s:Int):Map<String,Record> = buildMap {
        prefs.all.forEach{(name,value) ->
            if(name.startsWith("q$s:")&&value is String){
                val o=JSONObject(value)
                put(name.substringAfter(':'),Record(o.getInt("n"),o.getInt("ok"),o.getInt("miss"),
                    o.getInt("run"),o.getBoolean("pending"),o.getString("answer"),o.getBoolean("star"),o.getLong("time")))
            }
        }
    }
    fun page(s:Int)=prefs.getString("lastLesson$s",null)
    fun page(s:Int,id:String){prefs.edit { putString("lastLesson$s",id) }}
    fun persist(s:Int,session: Session){
        val target=session.spot
        val r=JSONObject().put("paper",target.paper).put("no",target.number).put("position",session.pos+1).put("id",target.qid)
            .put("choice",session.choice?:"").put("shown",session.revealed).put("name",session.title)
        // Remember the exact order, including a quick practice or a filtered review.
        val list=org.json.JSONArray()
        session.slots.forEach{list.put(it.paper+":"+it.number)}
        r.put("slots",list)
        prefs.edit { putString("resume$s",r.toString()).putInt("pos$s:"+target.paper,target.number) }
    }
    fun resume(s:Int)=prefs.getString("resume$s",null)?.let(::JSONObject)
    fun lastPos(s:Int,paper:String)=prefs.getInt("pos$s:$paper",1)
}

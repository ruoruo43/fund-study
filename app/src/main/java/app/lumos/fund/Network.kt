package app.lumos.fund

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.net.toUri
import android.provider.Settings
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.HttpsURLConnection
import kotlin.math.roundToInt

fun decodePart(file: File, part: PagePart): Bitmap {
    val source=BitmapFactory.decodeFile(file.path)?:throw UserError("配图不可用")
    if(part.begin==0f&&part.end==1f)return source
    val top=(part.begin*source.height).roundToInt().coerceIn(0,source.height-1)
    val end=(part.end*source.height).roundToInt().coerceIn(top+1,source.height)
    val result=Bitmap.createBitmap(source,0,top,source.width,end-top)
    if(result!==source)source.recycle()
    return result
}
fun imageForMessage(file:File,part:PagePart):String {
    val image=decodePart(file,part)
    val bytes=ByteArrayOutputStream()
    try {
        require(image.compress(Bitmap.CompressFormat.JPEG,86,bytes))
        if(bytes.size()>1_240_000)throw UserError("图片较大，请仅发送文字")
        return "data:image/jpeg;base64,"+Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP)
    } finally {image.recycle()}
}

class Network(private val open:(URL)->HttpsURLConnection={it.openConnection() as HttpsURLConnection}) {
    private val active=AtomicReference<HttpsURLConnection?>()
    @Volatile private var cancelled=false
    fun cancel(){
        cancelled=true
        active.getAndSet(null)?.disconnect()
    }
    private fun connection(address:String, bearer:String, accept:String, post:String?=null, github:Boolean=false):HttpsURLConnection {
        check(address.startsWith("https://"))
        require(!github || (bearer.isEmpty() && post==null))
        val c=open(URL(address))
        active.set(c)
        try {
            if(cancelled)throw java.io.InterruptedIOException()
            c.instanceFollowRedirects=false
            c.connectTimeout=12000
            c.readTimeout=if(post!=null)100000 else 35000
            c.useCaches=false
            c.setRequestProperty("Accept",accept)
            c.setRequestProperty("User-Agent","FundStudy-Android")
            c.setRequestProperty("Cache-Control","no-store")
            if(bearer.isNotEmpty()){
                Policy.credential(bearer)
                c.setRequestProperty("Authorization","Bearer $bearer")
            }
            if(github)c.setRequestProperty("X-GitHub-Api-Version","2026-03-10")
            if(post!=null){
                val payload=post.toByteArray(Charsets.UTF_8)
                c.requestMethod="POST"
                c.doOutput=true
                c.setFixedLengthStreamingMode(payload.size)
                c.setRequestProperty("Content-Type","application/json; charset=utf-8")
                c.outputStream.use { it.write(payload) }
            }
            return c
        } catch(e:Exception){c.disconnect();throw e}
    }
    private fun read(c:HttpsURLConnection,github:Boolean):String {
        try {
            if(c.responseCode !in 200..299)throw Policy.error(c.responseCode,github)
            val dest=ByteArrayOutputStream()
            c.inputStream.use { copyChecked(it,dest,1_048_576) }
            return dest.toString("UTF-8")
        } finally { c.disconnect();active.compareAndSet(c,null) }
    }
    fun ask(config:ApiConfig,token:String,clip:ContextClip,history:List<Message>,question:String,image:String?):String {
        val address=Policy.endpoint(config.url)
        check(address==config.url)
        if(token.startsWith("github_pat_")||token.startsWith("ghp_"))throw UserError("GitHub 令牌不能用于答疑")
        val post=TutorProtocol.request(config,clip,history,question,image).toString()
        val raw=read(connection(address,token,"application/json",post),false)
        return TutorProtocol.reply(raw)
    }
    internal fun examRequest(config:ApiConfig,token:String,body:String):String{
        val address=Policy.endpoint(config.url)
        require(address==config.url&&body.length<=48000)
        Policy.credential(token)
        if(token.startsWith("github_pat_")||token.startsWith("ghp_"))throw UserError("请使用答疑服务的令牌")
        val raw=read(connection(address,token,"application/json",body),false)
        return TutorProtocol.reply(raw)
    }
    fun latest():Release =
        parseRelease(read(connection(Policy.releaseBase+"/latest","","application/vnd.github+json",github=true),true))

    fun download(release: Release,write:(InputStream)->Unit) {
        var conn=connection(Policy.releaseBase+"/assets/"+release.id,"","application/octet-stream",github=true)
        try {
            if(conn.responseCode in listOf(302,303,307,308)) {
                val location=Policy.downloadRedirect(conn.getHeaderField("Location")?:"")
                conn.disconnect()
                // Do not forward credentials or cookies to the asset server.
                conn=connection(location,"","application/octet-stream")
            }
            if(conn.responseCode!=200)throw Policy.error(conn.responseCode,true)
            conn.inputStream.use(write)
        } finally {conn.disconnect();active.compareAndSet(conn,null)}
    }
}

/** Android 9/10 and some later archive parsers only call collectCertificates when the
 * legacy request bit is set. Ask for both, but NEVER use PackageInfo.signatures as evidence.
 * Authorized updates still need the entire current apkContentsSigners set. */
@Suppress("DEPRECATION")
internal const val ARCHIVE_SIGNING_FLAGS = PackageManager.GET_SIGNING_CERTIFICATES or
    PackageManager.GET_SIGNATURES

internal data class PackageIdentity(
    val packageName: String,
    val signers: Set<String>,
    val versionCode: Long,
    val versionName: String?
) {
    fun verifyUpgrade(candidate: PackageIdentity, expected: Release?): String {
        if (signers.isEmpty() || candidate.signers.isEmpty())
            throw UserError("未读取到完整的签名证书，已拒绝安装")
        if (candidate.packageName != packageName || candidate.signers != signers)
            throw UserError("软件包名或签名证书不同，已拒绝安装")
        if (candidate.versionCode <= versionCode)
            throw UserError("只能安装比当前版本更新的安装包")
        if (expected != null && (candidate.versionCode != expected.code.toLong() ||
                "v" + candidate.versionName != expected.version))
            throw UserError("下载文件的版本与发布页不符")
        return candidate.versionName ?: "新版"
    }
}

object Updates {
    private fun folder(c:Context)=File(c.cacheDir,"verified-updates").apply { mkdirs() }
    private fun pkg(c:Context)=File(folder(c),Policy.apkName)
    private fun identity(info: PackageInfo) = PackageIdentity(
        info.packageName,
        info.signingInfo?.apkContentsSigners?.map { digest(it.toByteArray()) }?.toSet().orEmpty(),
        info.longVersionCode,
        info.versionName
    )

    @Suppress("DEPRECATION")
    fun checkApk(c: Context, file: File, expected: Release?): String {
        val pm = c.packageManager
        val self = pm.getPackageInfo(c.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val next = pm.getPackageArchiveInfo(file.path, ARCHIVE_SIGNING_FLAGS)
            ?: throw UserError("不是有效的 Android 安装包")
        return identity(self).verifyUpgrade(identity(next), expected)
    }
    fun stage(c:Context,src:InputStream,expected:Release?,onProgress:(Int)->Unit):String {
        val f=File.createTempFile("next-", ".apk",c.cacheDir)
        try{
            val limit=expected?.size?:201_326_592L
            val (size,hash)=f.outputStream().use { out->copyChecked(src,out,limit) { onProgress((it*100/limit).toInt()) } }
            if(expected!=null&&(hash!=expected.sha||size!=expected.size))throw UserError("校验值不匹配，下载已作废")
            val version=checkApk(c,f,expected)
            check(f.renameTo(pkg(c)))
            return version
        } finally {f.delete()}
    }
    fun removeOld(c:Context) {
        val file=pkg(c)
        if(file.exists()&&runCatching {checkApk(c,file,null)}.isFailure)file.delete()
    }
    fun install(c:Context) {
        val file=pkg(c)
        checkApk(c,file,null)
        if(!c.packageManager.canRequestPackageInstalls()) {
            c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,("package:"+c.packageName).toUri()))
            return
        }
        val uri=FileProvider.getUriForFile(c,c.packageName+".updates",file)
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}

package app.lumos.fund

import java.net.URI
import org.json.JSONObject

class UserError(val explanation:String):Exception(explanation)
internal fun Throwable.readable(fallback:String)=when(this) {
    is UserError -> explanation
    is java.net.SocketTimeoutException -> "响应超时，请稍后重试"
    is javax.net.ssl.SSLException -> "无法验证服务器证书，已中止连接"
    is java.net.UnknownHostException -> "无法解析域名，请检查网络或服务地址"
    is java.io.IOException -> "连接中断，请检查网络后重试"
    else -> fallback
}

object Policy {
    const val repository="ruoruo43/fund-study"
    const val releaseBase="https://api.github.com/repos/$repository/releases"
    const val apkName="FundStudy.apk"

    fun downloadRedirect(raw:String):String {
        val uri=runCatching { URI(raw) }.getOrNull() ?: throw UserError("下载地址无效")
        if(uri.scheme!="https"||uri.rawUserInfo!=null||uri.rawFragment!=null||uri.port !in listOf(-1,443)
            ||uri.host?.lowercase() !in setOf("release-assets.githubusercontent.com","objects.githubusercontent.com","github-releases.githubusercontent.com"))
            throw UserError("已拒绝非 GitHub 资源地址")
        return raw
    }
    fun error(code: Int) = UserError(when (code) {
        401, 403 -> "GitHub 暂时限制了访问，请稍后再试或打开发布页"
        404 -> "尚未找到可用的公开正式版"
        429 -> "请求过于频繁，请稍后再试"
        in 300..399 -> "更新地址发生变化，请打开发布页"
        else -> "无法获取更新（HTTP $code）"
    })
    fun versionCode(tag:String):Int {
        val v=Regex("v(\\d{1,3})\\.(\\d{1,2})\\.(\\d{1,2})").matchEntire(tag) ?: throw UserError("发布版本号格式不正确")
        return v.groupValues[1].toInt()*10000+v.groupValues[2].toInt()*100+v.groupValues[3].toInt()
    }
}

data class Release(val version:String,val code:Int,val id:Long,val size:Long,val sha:String)
fun parseRelease(raw:String): Release {
    val data=JSONObject(raw)
    if(data.optBoolean("draft")||data.optBoolean("prerelease"))throw UserError("未找到正式版")
    val tag=data.getString("tag_name")
    val assets=data.getJSONArray("assets")
    val a=(0 until assets.length()).map { assets.getJSONObject(it) }.singleOrNull {
        it.optString("name")==Policy.apkName&&it.optString("state")=="uploaded"
    }?:throw UserError("该版本没有对应的 Android 安装包")
    val sha=a.optString("digest","").removePrefix("sha256:").lowercase()
    val size=a.getLong("size")
    if(!Regex("[a-f0-9]{64}").matches(sha)||size !in 1..67_108_864L||a.getLong("id")<=0)
        throw UserError("安装包缺少可信校验信息或大小异常")
    return Release(tag,Policy.versionCode(tag),a.getLong("id"),size,sha)
}

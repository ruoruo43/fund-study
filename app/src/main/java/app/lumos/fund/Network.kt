package app.lumos.fund

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class Network(private val open:(URL)->HttpsURLConnection={it.openConnection() as HttpsURLConnection}) {
    private fun connection(address: String, accept: String): HttpsURLConnection {
        val url = URL(address)
        require(url.protocol == "https")
        return open(url).apply {
            instanceFollowRedirects = false
            connectTimeout = 12000
            readTimeout = 35000
            useCaches = false
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "FundStudy-Android")
            setRequestProperty("Cache-Control", "no-store")
            if (url.host == "api.github.com") setRequestProperty("X-GitHub-Api-Version", "2026-03-10")
        }
    }

    fun latest(): Release {
        val c = connection(Policy.releaseBase + "/latest", "application/vnd.github+json")
        try {
            if (c.responseCode !in 200..299) throw Policy.error(c.responseCode)
            val dest = ByteArrayOutputStream()
            c.inputStream.use { copyChecked(it, dest, 1_048_576) }
            return parseRelease(dest.toString("UTF-8"))
        } finally {
            c.disconnect()
        }
    }

    fun download(release: Release,write:(InputStream)->Unit) {
        var conn=connection(Policy.releaseBase+"/assets/"+release.id,"application/octet-stream")
        try {
            if(conn.responseCode in listOf(302,303,307,308)) {
                val location=Policy.downloadRedirect(conn.getHeaderField("Location")?:"")
                conn.disconnect()
                // Do not forward credentials or cookies to the asset server.
                conn=connection(location,"application/octet-stream")
            }
            if(conn.responseCode!=200)throw Policy.error(conn.responseCode)
            conn.inputStream.use(write)
        } finally {conn.disconnect()}
    }
}

object Updates {
    private fun folder(c:Context)=File(c.cacheDir,"verified-updates").apply { mkdirs() }
    private fun pkg(c:Context)=File(folder(c),Policy.apkName)
    @Suppress("DEPRECATION")
    private fun signers(info:PackageInfo):Set<String> = info.signingInfo?.apkContentsSigners
        ?.map { digest(it.toByteArray()) }?.toSet().orEmpty()

    @Suppress("DEPRECATION")
    fun checkApk(c:Context,file:File,expected:Release?):String {
        val pm=c.packageManager
        val flags=PackageManager.GET_SIGNING_CERTIFICATES
        val self=pm.getPackageInfo(c.packageName,flags)
        val next=pm.getPackageArchiveInfo(file.path,flags)?:throw UserError("不是有效的 Android 安装包")
        val mine=signers(self)
        if(next.packageName!=c.packageName||mine.isEmpty()||mine!=signers(next))
            throw UserError("软件包名或签名证书不同，已拒绝安装")
        if(next.longVersionCode<=self.longVersionCode)throw UserError("只能安装比当前版本更新的安装包")
        if(expected!=null && (next.longVersionCode!=expected.code.toLong() || "v"+next.versionName!=expected.version))
            throw UserError("下载文件的版本与发布页不符")
        return next.versionName?:"新版"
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

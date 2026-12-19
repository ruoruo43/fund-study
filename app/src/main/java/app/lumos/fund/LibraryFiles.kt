package app.lumos.fund

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

private val imagePath = Regex("body/[13][1-6]-[0-9]{3}\\.webp|figures/[0-9a-f]{24}\\.png")

internal fun libraryPath(name: String): String? {
    val root = "基金从业学习库/"
    if (!name.startsWith(root)) return null
    val path = name.removePrefix(root)
    return path.takeIf { it == "fund.sqlite" || imagePath.matches(it) }
}

internal fun safeData(root: File, path: String): File {
    require(path == libraryPath("基金从业学习库/$path"))
    return File(root, path).canonicalFile.also {
        require(it.path.startsWith(root.canonicalPath + File.separator))
    }
}

internal const val EXPECTED_LIBRARY_FILES=924
private const val MAX_FILE=32L*1024*1024
private const val MAX_LIBRARY=192L*1024*1024

// The input comes only from the signed APK. Do not open SQLite before verifying all bytes.
internal fun unpackLibrary(source: InputStream, expectedHash: String, stage: File, progress: (Int)->Unit) {
    require(expectedHash.matches(Regex("[0-9a-f]{64}")))
    val sha=MessageDigest.getInstance("SHA-256")
    val paths=hashSetOf<String>()
    var total=0L
    var last=-1
    val stream=DigestInputStream(source,sha)
    val buffer = ByteArray(64 * 1024)
    ZipInputStream(stream).use { zip ->
        while(true){
            val entry=zip.nextEntry?:break
            val name=entry.name
            val path=libraryPath("基金从业学习库/"+name)
            require(path!=null && path==name && !entry.isDirectory && paths.add(name))
            require(paths.size<=EXPECTED_LIBRARY_FILES)
            val f=safeData(stage,path)
            f.parentFile!!.mkdirs()
            val size = f.outputStream().use { copyLimited(zip, it, minOf(MAX_FILE, MAX_LIBRARY - total), buffer) }
            check(size>0 && size==entry.size)
            total+=size
            val pct=2+paths.size*95/EXPECTED_LIBRARY_FILES
            if(pct!=last){progress(pct);last=pct}
        }
        // ZipInputStream stops at the central directory. Hash the rest, including the end record.
        while (stream.read(buffer) != -1) Unit
    }
    require(paths.size==EXPECTED_LIBRARY_FILES && "fund.sqlite" in paths)
    check(sha.digest().hex()==expectedHash)
}

/** Call only after an existing library could not be opened. Empty and damaged installs need
 * different guidance. The updater must not write to a damaged installation. */
internal fun needsLibraryInstall(hasFiles: Boolean, bundled: Boolean): Boolean {
    if (hasFiles && !bundled) {
        throw UserError("检测到本机学习库，但未能完整读取。请不要卸载或清除数据。请检查存储空间，或用自己的同签名资料版修复。")
    }
    return bundled
}

internal class LibraryFiles(private val context: Context) {
    val root = File(context.noBackupFilesDir, "library-v1")
    private var db: SQLiteDatabase? = null
    val database get() = checkNotNull(db)

    private fun openFile(folder: File) = SQLiteDatabase.openDatabase(
        File(folder, "fund.sqlite").absolutePath, null,
        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
    ) {
        // Suppress Android's default deletion of a corrupt database. Only the signed
        // local edition may exchange library folders after verifying a replacement.
    }

    private fun checkDb(source: SQLiteDatabase) {
        val sql = "SELECT (SELECT count(*) FROM questions), (SELECT count(*) FROM topics), (SELECT count(*) FROM entries)"
        source.rawQuery(sql,null).use {
            check(it.moveToFirst() && it.getInt(0)==5251 && it.getInt(1)==784 && it.getInt(2)>0) {
                "资料版本不一致"
            }
        }
    }
    private fun intact(folder:File):Boolean =
        File(folder,"fund.sqlite").isFile &&
            File(folder,"body").list()?.size==420 &&
            File(folder,"figures").list()?.size==503

    private fun openExisting():Boolean {
        if(!intact(root))return false
        val c=openFile(root)
        try { checkDb(c) } catch (e:Exception){c.close();throw e}
        db=c
        return true
    }

    val bundled get() = BuildConfig.LIBRARY_SHA256.isNotEmpty()

    fun start(progress:(Int)->Unit):Boolean {
        if (db != null) return true
        val base=context.noBackupFilesDir
        val old=File(base,"old-v1")
        val stage=File(base,"staging-v1")
        if(!root.exists() && old.exists())check(old.renameTo(root))
        if(stage.exists())check(stage.deleteRecursively())
        val valid = try { openExisting() } catch (_: Exception) { false }
        if (valid) {
            if(old.exists())old.deleteRecursively()
            return true
        }
        if (!needsLibraryInstall(root.exists(), bundled)) return false
        progress(1)
        val storage=context.getSystemService(android.os.storage.StorageManager::class.java)
        if(storage.getAllocatableBytes(storage.getUuidForPath(base))<192L*1024*1024)
            throw UserError("手机空间不足，请至少腾出 192 MiB 后重试。")
        check(stage.mkdirs())
        try {
            context.assets.open("study.bundle",android.content.res.AssetManager.ACCESS_STREAMING).use {
                unpackLibrary(it, BuildConfig.LIBRARY_SHA256, stage, progress)
            }
            openFile(stage).use { checkDb(it) }
            check(intact(stage))
            progress(98)
            if(old.exists())check(old.deleteRecursively())
            if(root.exists())check(root.renameTo(old))
            try {
                check(stage.renameTo(root))
                check(openExisting())
            } catch(e:Exception) {
                if(root.exists())root.renameTo(stage)
                if(old.exists())old.renameTo(root)
                throw e
            }
            if(old.exists())old.deleteRecursively()
            progress(100)
            return true
        } finally {
            if(stage.exists())stage.deleteRecursively()
        }
    }

    fun <T> query(sql:String, vararg params: String, parse: (Cursor)->T): List<T> =
        checkNotNull(db).rawQuery(sql,params).use { c -> buildList { while (c.moveToNext()) add(parse(c)) } }

    fun close() {
        db?.close()
        db = null
    }
}

package app.lumos.fund

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

internal fun ByteArray.hex():String {
    val digits="0123456789abcdef"
    return buildString(size*2) {
        for(byte in this@hex){
            val value=byte.toInt() and 255
            append(digits[value ushr 4])
            append(digits[value and 15])
        }
    }
}
internal fun digest(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).hex()

internal fun copyChecked(
    input: InputStream, output: OutputStream, max: Long, progress: (Long) -> Unit = {}
): Pair<Long, String> {
    val hash = MessageDigest.getInstance("SHA-256")
    val count = copyLimited(input, output, max, ByteArray(64 * 1024), hash, progress)
    return count to hash.digest().hex()
}

/** A verified archive can reuse one buffer across all entries without rehashing each image. */
internal fun copyLimited(
    input: InputStream,
    output: OutputStream,
    max: Long,
    buffer: ByteArray,
    hash: MessageDigest? = null,
    progress: (Long) -> Unit = {}
): Long {
    require(buffer.isNotEmpty() && max >= 0)
    var count = 0L
    while (true) {
        if (Thread.currentThread().isInterrupted) throw InterruptedException()
        val n = input.read(buffer)
        if (n < 0) break
        require(n > 0 && n <= max - count) { "文件超过预期大小或无法继续读取" }
        count += n
        hash?.update(buffer, 0, n)
        output.write(buffer, 0, n)
        progress(count)
    }
    return count
}

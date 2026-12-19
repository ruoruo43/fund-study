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

internal fun copyChecked(input: InputStream, output: OutputStream, max: Long,
                         progress: (Long) -> Unit = {}): Pair<Long,String> {
    var count = 0L
    val hash = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    while (true) {
        if (Thread.currentThread().isInterrupted) throw InterruptedException()
        val n = input.read(buffer)
        if (n < 0) break
        count += n
        require(count <= max) { "文件超过预期大小" }
        hash.update(buffer,0,n)
        output.write(buffer,0,n)
        progress(count)
    }
    return count to hash.digest().hex()
}

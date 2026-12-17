package app.lumos.fund

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer

/** Only identifiers and personal self-recall fields cross the boundary. Never include the question
 * ledger, library, API preferences, cursor, source texts, analytics or generated explanations. */
internal data class AtlasEntry(val id: String, val mark: AtlasMark) {
    val course get() = id.substringBefore('/').toInt()
    val code get() = id.substringAfter('/')
}

internal fun AtlasSnapshot.entries(): List<AtlasEntry> =
    Course.names.keys.flatMap { course ->
        val marks = records[course].orEmpty()
        StudyAtlas.book(course).cards.mapNotNull { card ->
            marks[card.code]?.takeUnless { it == AtlasMark() }?.let { AtlasEntry(card.goal.key, it) }
        }
    }

internal fun AtlasSnapshot.newEntries(incoming: List<AtlasEntry>) = incoming.filter {
    (records[it.course]?.get(it.code) ?: AtlasMark()) == AtlasMark()
}

internal object AtlasTransfer {
    private const val SCHEMA = "app.lumos.fund.recall/v1"
    const val LIMIT = 1024 * 1024
    private val ids by lazy {
        Course.names.keys.flatMap { StudyAtlas.book(it).cards }.map { it.goal.key }.toSet()
    }
    private val fields = setOf("id", "level", "lastDay", "dueDay", "misses", "pinned", "note")

    fun encode(entries: List<AtlasEntry>): String {
        require(entries.isNotEmpty() && entries.size <= ids.size)
        val rows = JSONArray()
        entries.forEach { (id, mark) ->
            require(id in ids && validText(mark.note))
            rows.put(JSONObject().put("id", id).put("level", mark.level).put("lastDay", mark.lastDay)
                .put("dueDay", mark.dueDay).put("misses", mark.misses)
                .put("pinned", mark.pinned).put("note", mark.note))
        }
        return JSONObject().put("schema", SCHEMA).put("edition", ATLAS_EDITION).put("records", rows)
            .toString().also { require(it.toByteArray().size <= LIMIT) }
    }

    private fun validText(text: String): Boolean =
        text.length <= ATLAS_NOTE_LIMIT && Charsets.UTF_8.newEncoder().canEncode(text) &&
            text.none { it < ' ' && it !in "\r\n\t" }

    private fun JSONObject.int(name: String): Int {
        // Avoid coercion of strings or fractional values by JSONObject.getInt.
        return get(name) as? Int ?: error("Expected integer")
    }

    private fun checkedText(input: InputStream): String {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(n > 0 && bytes.size() + n <= LIMIT)
            bytes.write(buffer, 0, n)
        }
        val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
        // The deepest valid container is a record object. Bound nesting *before* JSONTokener,
        // which uses a recursive parser on older Android devices. Do not accept comments.
        var depth = 0
        var quoted = false
        var escaped = false
        for (ch in text) {
            if (escaped) { escaped = false; continue }
            if (quoted && ch == '\\') { escaped = true; continue }
            if (ch == '"') { quoted = !quoted; continue }
            if (quoted) {
                require(ch >= ' ')
            } else when (ch) {
                '{', '[' -> require(++depth <= 3)
                '}', ']' -> require(--depth >= 0)
                '/', '#', '\'', '\u0000' -> error("Unexpected token")
            }
        }
        require(!quoted && depth == 0)
        return text
    }

    fun read(input: InputStream, today: Long): List<AtlasEntry> {
        val tokens = JSONTokener(checkedText(input))
        val root = JSONObject(tokens)
        require(tokens.nextClean() == '\u0000')
        require(root.length() == 3 && root.get("schema") == SCHEMA && root.int("edition") == ATLAS_EDITION)
        val records = root.getJSONArray("records")
        require(records.length() in 1..ids.size)
        val seen = mutableSetOf<String>()
        return List(records.length()) { index ->
            val row = records.getJSONObject(index)
            require(row.keys().asSequence().toSet() == fields)
            val id = row.get("id") as String
            require(id in ids && seen.add(id))
            val mark = AtlasMark(row.int("level"), row.int("lastDay").toLong(), row.int("dueDay").toLong(),
                row.int("misses"), row.get("pinned") as Boolean, row.get("note") as String)
            require(mark != AtlasMark() && validText(mark.note))
            require(mark.level in 0..5 && mark.misses in 0..1_000_000)
            require(mark.lastDay in -1L..today + 1) // allow one day of timezone difference
            when {
                !mark.rated -> require(mark.level == 0 && mark.dueDay == -1L && mark.misses == 0)
                mark.level == 0 -> require(mark.dueDay == mark.lastDay && mark.misses > 0)
                else -> require(mark.dueDay - mark.lastDay in 1L..reviewDelay(mark.level).toLong())
            }
            AtlasEntry(id, mark)
        }
    }
}

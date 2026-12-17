package app.lumos.fund

import org.junit.Assert.*
import org.junit.Test

class AtlasTransferTest {
    private val first = AtlasEntry("1/1.1.a", AtlasMark(pinned = true, note = "先算分母\n<b>不是 HTML</b> 🏝️"))
    private val second = AtlasEntry("3/1.1.a", AtlasMark().rate(80, true))
    private val both = listOf(first, second)
    private fun read(text: String) = AtlasTransfer.read(text.byteInputStream(), 80)

    @Test fun exchangeContainsOnlyExplicitMarksAcrossBothCourses() {
        val text = AtlasTransfer.encode(both)
        assertEquals(both, read(text))
        val snapshot = AtlasSnapshot(preferences = mapOf("user-token" to "must-not-transfer"))
            .withMark(1, "1.1.a", first.mark)
            .withMark(1, "1.1.b", AtlasMark())
            .withMark(3, "1.1.a", second.mark)
        assertEquals(both, snapshot.entries())
        assertFalse(AtlasTransfer.encode(snapshot.entries()).contains("user-token"))
        assertEquals(0, snapshot.newEntries(both).size)
        assertEquals(listOf(second), AtlasSnapshot().withMark(1, "1.1.a",
            first.mark.copy(note = "本地保留")).newEntries(both))
    }

    @Test fun unknownIncompleteDuplicateOrOutOfRangeRowsAbortTheEntireImport() {
        val raw = """{"schema":"app.lumos.fund.recall/v1","edition":2026,"records":[{"id":"1/1.1.a","level":1,"lastDay":80,"dueDay":81,"misses":0,"pinned":true,"note":"浏览器"}]}"""
        val sample = read(raw).single()
        assertEquals(AtlasMark(1, 80, 81, 0, true, "浏览器"), sample.mark)
        val row = raw.substringAfter('[').substringBefore(']')
        for (invalid in listOf(
            raw.replace("2026", "2024"), raw.replace("recall/v1", "atlas/v1"),
            raw.replace("浏览器", "一".repeat(601)), raw.replace("1/1.1.a", "1/1.0.zz"),
            raw.replace("1/1.1.a", "2/1.1.a"), raw.replace(row, "$row,$row"),
            raw.replace(row, "$row,{}"), raw.replace(row, ""), raw.replace("true", "1"),
            raw.replace("true", "\"true\""), raw.replace("level\":1", "level\":6"),
            raw.replace("80", "\"80\""), raw.replace("80", "80.5"),
            raw.replace("81", "86"), raw.replace("80", "-1"),
            raw.replace("80", "95").replace("81", "96"), raw.replace("misses\":0", "misses\":-3"),
            raw.replace("true", """true,"other":{}"""), raw + " {}",
            "[".repeat(8000) + "]".repeat(8000), "x".repeat(AtlasTransfer.LIMIT + 1)
        )) assertTrue(invalid.take(100), runCatching { read(invalid) }.isFailure)
        val broken = raw.toByteArray().also { it[it.indexOf('p'.code.toByte())] = (-1).toByte() }
        assertTrue(runCatching { AtlasTransfer.read(broken.inputStream(), 80) }.isFailure)
    }

    @Test fun allCardsFitAndEarlyReviewRetainsTheOriginalDate() {
        val entries = listOf(1, 3).flatMap { course ->
            StudyAtlas.book(course).cards.map {
                AtlasEntry(it.goal.key, AtlasMark(level = 5, lastDay = 78, dueDay = 91, misses = 2,
                    note = "学习".repeat(300), pinned = true))
            }
        }
        val text = AtlasTransfer.encode(entries)
        assertTrue(text.toByteArray().size < AtlasTransfer.LIMIT)
        assertEquals(entries, read(text))
        assertEquals(91L, read(text).first().mark.rate(79, true).dueDay)
    }
}

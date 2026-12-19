package app.lumos.fund

import org.junit.Assert.*
import org.junit.Test

class PresentationTest {
    @Test fun topicTitlesSeparateOnlyUnambiguousSubtitles() {
        assertEquals("航海知识" to "航线中的注意事项", topicTitle("航海知识（航线中的注意事项）"))
        assertEquals("航海知识" to "航线中的注意事项", topicTitle("航海知识 (航线中的注意事项)"))
        for (s in listOf("无副题", "正文（1）", "航海知识（示例段落内容)", "指引（第一段）与（第二段）",
            "航海知识（前言（其一））", "航海知识（第一部分）结语")) {
            assertEquals(s to "", topicTitle(s))
        }
    }

    @Test fun statementsKeepOriginalContentAndIgnoreRomanLettersInsideWords() {
        val text = "题干\nⅠ.第一项\n Ⅱ、第二项\nIII正确\nIV 错误\nIRR 测试\nXIIIABCD\n前缀Ⅴ.段落"
        val parts = questionParagraphs(text)
        assertEquals(text, parts.joinToString("\n") { it.body })
        assertEquals(listOf("Ⅰ", "Ⅱ", "III", "IV"), parts.mapNotNull { part ->
            part.label?.let { part.body.substring(it) }
        })
        val plain = "NAV 和 IV 均非段首编号\n不分段"
        assertEquals(listOf(QuestionParagraph(plain, null)), questionParagraphs(plain))
    }

    @Test fun numberedParagraphsPreserveBlankLinesAndTrailingSeparators() {
        for (input in listOf("Ⅰ.甲\nⅡ.乙", "问\n\nⅢ、丙\n", "Ⅰ.第一条\r\nⅡ.第二条\r\n")) {
            val parts = questionParagraphs(input)
            assertEquals(input.count { it == '\n' } + 1, parts.size)
            assertEquals(input, parts.joinToString("\n") { it.body })
        }
    }
}

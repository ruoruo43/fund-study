package app.lumos.fund

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

class CatalogTest {
    @Test fun bankFlagsAndAliases(){
        assertTrue(repeatChoices("""["猫","狗","小 鹿","小鹿"]"""))
        assertFalse(repeatChoices("""["猫","狗","鹿","鱼"]"""))
        assertTrue(issueOf("已过时","题干",false).isNotBlank())
        assertEquals("first",tagTitle("sample>first\nsecond>other"))
        assertEquals("",inferredLabel("不可识别的词"))
    }
    @Test fun importRejectsBogusFonts(){
        for(n in 0..130)assertFalse(isNewRoman(ByteBuffer.wrap(ByteArray(n))))
        assertFalse(isNewRoman(ByteBuffer.wrap("Times New Roman".toByteArray())))
    }
    @Test fun catalogRoundTripAndInvalidation(){
        val groups=listOf(ExamPaper("p1","示例","章节练习",2,null),ExamPaper("p2","二","模拟",1,null))
        val sample=Catalog(listOf(Spot("p1",1,"id1","第一条","分组一"),Spot("p1",2,"id2","第二条")),
            mapOf("p1" to listOf("id1","id2"),"p2" to listOf("id1")),mapOf("id1" to "A","id2" to "B"),
            mapOf("id2" to "example"),setOf("id2"))
        val encoded=sample.encode("same")
        assertEquals(sample,Catalog.decode(encoded,"same",groups))
        assertThrows(IllegalArgumentException::class.java){Catalog.decode(encoded,"upgrade",groups)}
        assertThrows(IllegalArgumentException::class.java){Catalog.decode(encoded,"same",groups.take(1))}
        encoded[14]=(encoded[14].toInt() xor 83).toByte()
        assertThrows(IllegalArgumentException::class.java){Catalog.decode(encoded,"same",groups)}
    }
}

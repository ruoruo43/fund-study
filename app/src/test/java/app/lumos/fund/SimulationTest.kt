package app.lumos.fund

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import java.nio.ByteBuffer

class SimulationTest{
    private val example="一个合规的四边形应当有四条边，三角形有三条边，五边形有五条边。"
    private val marker=Objective(1,"1.1.a",2,"几何")
    private val guide=Reference(1,marker,ItemStyle.Basic,"doc","第一节",example)
    private val draft=DraftItem(1,"以下哪一个图形的边数是三条？",listOf("正方形","三角形","五边形","圆形"),"B",
        "按定义可知三角形的边数是三条。","三角形有三条边")
    private fun response(vararg data:DraftItem)=JSONObject().put("items",JSONArray(data.map{it.json()})).toString()
    private val checked="""{"items":[{"slot":1,"key":"B"}]}"""

    @Test fun revisionsAreNotSilentlyInterchanged(){
        assertEquals(103,Outline.all(1,2025).size)
        assertEquals(108,Outline.all(1,2026).size)
        assertEquals(152,Outline.all(3,2025).size)
        assertEquals(152,Outline.all(3,2026).size)
        assertEquals(5,Outline.all(1,2026).count{Outline.isNew(it)})
        assertTrue(Outline.all(1,2025).none{Outline.isNew(it)})
        assertTrue(Outline.notes(1,2025).isEmpty())
        assertNotEquals(Outline.all(1,2026).first{it.code=="7.3.e"}.label,Outline.all(1,2025).first{it.code=="7.3.e"}.label)
        assertThrows(IllegalArgumentException::class.java){Outline.all(3,2037)}
    }
    @Test fun fullPaperCoversEveryChapterWithoutRepeatingCodes(){
        for(s in listOf(1,3))for(y in Outline.years)for(seed in 0L..19L){
            val plan=blueprint(s,y,100,seed)
            assertEquals(100,plan.map{it.goal.code}.distinct().size)
            assertEquals(if(s==1)8 else 9,plan.map{it.goal.chapter}.distinct().size)
            assertTrue(plan.all{it.goal.course==s})
            assertTrue(plan.any{it.style==ItemStyle.Combination})
        }
        assertTrue(blueprint(1,2026,10,1L,setOf("7.3.e")).all{it.goal.code=="7.3.e"})
        assertThrows(IllegalArgumentException::class.java){blueprint(1,2025,5,2L,setOf("4.6.e"))}
    }
    @Test fun invalidStructureAndUnverifiedEvidenceAreRefused(){
        val list=listOf(guide)
        val ok=PaperProtocol.accept(response(draft),list,emptySet())
        assertEquals(draft,ok[1])
        val invalid=listOf(draft.copy(slot=2),draft.copy(key="E"),draft.copy(why="ok"),
            draft.copy(options=listOf("1","2","3")),draft.copy(options=listOf("a"," a","b","c")),
            draft.copy(evidence="引用了并不存在的事件"),draft.copy(stem="x"))
        for(q in invalid)assertTrue(PaperProtocol.accept(response(q),list,emptySet()).isEmpty())
        assertThrows(UserError::class.java){PaperProtocol.accept(response(draft,draft),list,emptySet())}
        assertTrue(PaperProtocol.accept(response(draft),list,setOf(PaperProtocol.compact(draft.stem))).isEmpty())
        assertTrue(PaperProtocol.accept(response(draft),listOf(guide.copy(style=ItemStyle.Combination)),emptySet()).isEmpty())
        assertTrue(PaperProtocol.accept(response(draft),listOf(guide.copy(style=ItemStyle.Calculation)),emptySet()).isEmpty())
    }
    @Test fun checkerNeverSeesTheKeyAndMustAgree(){
        val source=listOf(guide)
        val chosen=mapOf(1 to draft)
        val cfg=ApiConfig("https://test.example.org/v1/responses","demo")
        val request=JSONObject(PaperProtocol.payload(cfg,2026,source,chosen))
        assertFalse(request.getBoolean("store"))
        val review=JSONObject(request.getJSONArray("input").getJSONObject(0).getString("content")).getJSONArray("items").getJSONObject(0)
        assertFalse(review.has("key"));assertFalse(review.has("why"));assertFalse(review.has("evidence"))
        assertEquals(draft.stem,review.getString("stem"))
        assertEquals(1,PaperProtocol.verify(checked,source,chosen).size)
        assertTrue(PaperProtocol.verify(checked.replace("B","X"),source,chosen).isEmpty())
        assertTrue(PaperProtocol.verify(checked.replace("B","D"),source,chosen).isEmpty())
        assertTrue(PaperProtocol.verify("""{"items":[]}""",source,chosen).isEmpty())
    }
    @Test fun scoringExcludesSkippedAndDisputedFromMistakes(){
        val plan=PaperPlan(1,2026,List(5){Target(marker.code,ItemStyle.Basic,"s")},123)
        assertEquals(plan,PaperPlan.parse(plan.json()))
        val questions=(1..5).associateWith{i->AiItem(guide.copy(slot=i),draft.copy(slot=i),
            when(i){1,2->"B";3,4->"C";else->null},disputed=i==4)}
        val score=PaperRun(9,plan,MARKED,0,50,3,questions)
        assertTrue(score.missing.isEmpty());assertEquals(4,score.valid)
        assertEquals(3,score.answered);assertEquals(2,score.hits);assertEquals(50,score.score)
        assertNull(score.copy(items=questions.mapValues{it.value.copy(disputed=true)}).score)
        assertEquals(listOf(2,4),score.copy(items=questions-2-4).missing)
    }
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
    @Test fun generateAndVerifyOverLoopbackTls(){
        val cert=HeldCertificate.Builder().addSubjectAlternativeName("localhost").addSubjectAlternativeName("127.0.0.1").build()
        val serverKeys=HandshakeCertificates.Builder().heldCertificate(cert).build()
        val localKeys=HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate).build()
        val server=MockWebServer()
        server.useHttps(serverKeys.sslSocketFactory(),false);server.start()
        try{
            val cfg=ApiConfig("https://gen.example.org/v1/chat/completions","demo")
            val provider=Network{target->(server.url(target.path).toUrl().openConnection() as HttpsURLConnection).apply{
                sslSocketFactory=localKeys.sslSocketFactory()
            }}
            val token="fake-test-session"
            val packet=PaperProtocol.payload(cfg,2026,listOf(guide))
            val mocked=JSONObject().put("message",JSONObject().put("content",response(draft)))
            server.enqueue(MockResponse().setBody(JSONObject().put("choices",JSONArray().put(mocked)).toString()))
            val first=PaperProtocol.accept(provider.examRequest(cfg,token,packet),listOf(guide),emptySet())
            assertTrue(server.takeRequest(4,TimeUnit.SECONDS)!!.body.readUtf8().contains(example))
            val verify=PaperProtocol.payload(cfg,2026,listOf(guide),first)
            server.enqueue(MockResponse().setBody(JSONObject().put("output_text",checked).toString()))
            val final=PaperProtocol.verify(provider.examRequest(cfg,token,verify),listOf(guide),first)
            assertEquals(1,final.size)
            assertFalse(server.takeRequest(4,TimeUnit.SECONDS)!!.body.readUtf8().contains(draft.why))
        }finally{server.shutdown()}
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

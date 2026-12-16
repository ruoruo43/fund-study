package app.lumos.fund

import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection
import java.time.LocalDate
import java.time.ZoneId

class ClientTest {
    private val key="unit-test-value"
    private val api=ApiConfig("https://model.example.org/v1/chat/completions","test-model")
    private val before=Session("模拟题",listOf(Spot("source",1,"id","sample","hint","PreviousPrivate")),0,
        Question("id","source",1,"label","synthetic question",listOf("First","Second","Third","Fourth"),"B",
            "AnswerMaterial","knowledge reference",listOf(PagePart("qimg")),listOf(PagePart("answerImage"))))

    private fun denied(block:()->Any?) {
        try{block();fail("This input must be rejected")}catch(_:UserError){}catch(_:IllegalArgumentException){}
    }
    private fun service(raw:String)=Policy.endpoint(raw)

    @Test fun endpointUsesSafeDefaults(){
        assertEquals(api.url,service("https://model.example.org/v1/"))
        assertEquals(api.url,service("https://model.example.org"))
        assertEquals(api.url,service(api.url))
        assertEquals("https://model.example.org/custom/responses",service("https://model.example.org/custom/responses"))
        assertEquals("https://model.example.org/v1/chat/completions",service("https://MODEL.example.org:443/v1/"))
    }
    @Test fun insecureEndpointsAreRejected(){
        listOf("http://model.example.org/v1","file:///abc","https://a.example.org/x?token=x",
            "https://mail@model.example.org/","https://a.example.org/#a","https://localhost:8080",
            "https://127.0.0.1","https://example.org/v1/../secret","https://example.org/a%2Fpath",
            "https://api.github.com","https://x.local","https://example.org:8001/v1").forEach { denied{service(it)} }
        denied{Policy.credential("test\nvalue")}
        denied{Policy.model("abc\ntest")}
    }
    @Test fun materialBoundaries() {
        val c=before.clip()
        val after=before.copy(choice="C",revealed=true).clip()
        assertNotEquals(c.id,after.id)
        assertEquals(1,c.images.size)
        assertEquals(2,after.images.size)
        assertFalse(c.text.contains("AnswerMaterial"))
        assertFalse(c.text.contains("knowledge reference"))
        assertFalse(after.text.contains("PreviousPrivate"))
        assertTrue(after.text.contains("题库答案：B"))
        assertTrue(after.text.contains("本次选择：C"))
        assertTrue(after.text.contains("AnswerMaterial"))
    }
    @Test fun minimalLearningContext(){
        val lesson=Lesson(Topic("abc","title","short","ch","seg","metadata","11"),"one point",emptyList())
        val text=lesson.clip().text
        assertTrue(text.contains("one point"))
        assertFalse(text.contains("metadata"))
        assertFalse(text.contains("synthetic"))
    }
    @Test fun conversationBoundAndImages(){
        val req=TutorProtocol.request(api,before.clip(),(1..12).map{Message(it%2==1,"m-$it")},"explain",null)
        assertEquals(11,req.getJSONArray("messages").length())
        assertFalse(req.toString().contains("image_url"))
        assertFalse(req.toString().contains("\"m-2\""))
        val photo="data:image/jpeg;base64,AA=="
        val image=TutorProtocol.request(api,before.clip(),emptyList(),"explain",photo)
        assertTrue(image.toString().contains("image_url"))
        val responses=TutorProtocol.request(api.copy(url="https://model.example.org/v1/responses"),before.clip(),emptyList(),"explain",photo)
        assertFalse(responses.getBoolean("store"))
        assertTrue(responses.getJSONArray("input").toString().contains("input_image"))
        assertFalse(responses.has("messages"))
        denied { TutorProtocol.request(api,before.clip(),emptyList(),"explain","https://example.org/file") }
    }
    @Test fun successfulReplies(){
        assertEquals("讲解",TutorProtocol.reply("""{"choices":[{"message":{"content":"讲解"}}]}"""))
        assertEquals("a\nb",TutorProtocol.reply("""{"output":[{"content":[{"type":"output_text","text":"a"},{"type":"output_text","text":"b"}]}]}"""))
        denied { TutorProtocol.reply("{}") }
    }
    class Fake(val uri:URL, val status:Int=200, val payload:String="",val redirect:String=""):HttpsURLConnection(uri){
        val out=ByteArrayOutputStream()
        var closed=false
        override fun connect()=Unit
        override fun usingProxy()=false
        override fun disconnect(){closed=true}
        override fun getOutputStream()=out
        override fun getInputStream()=ByteArrayInputStream(payload.toByteArray())
        override fun getResponseCode()=status
        override fun getHeaderField(name:String)=if(name=="Location")redirect else ""
        override fun getCipherSuite()="TLS"
        override fun getLocalCertificates():Array<Certificate>?=null
        override fun getServerCertificates():Array<Certificate> = emptyArray()
    }
    @Test fun modelTransportAndMultiturn(){
        val f=Fake(URL(api.url),200,"""{"choices":[{"message":{"content":"reply"}}]}""")
        val net=Network{ u->assertEquals(api.url,u.toString()); f}
        val a=net.ask(api,key,before.clip(),listOf(Message(true,"first"),Message(false,"answer")),"next",null)
        assertEquals("reply",a)
        assertEquals("POST",f.requestMethod)
        assertEquals("Bearer "+key,f.getRequestProperty("Authorization"))
        assertFalse(f.instanceFollowRedirects)
        assertTrue(f.closed)
        val body=f.out.toString("UTF-8")
        assertTrue(body.contains("first")&&body.contains("next"))
        assertFalse(body.contains(key)||body.contains("AnswerMaterial"))
    }
    @Test fun noCredentialRedirectOrErrorEcho(){
        for(status in listOf(301,302,401,403,429,502)){
            var count=0
            val net=Network{ u->count++;Fake(u,status,"server echo of "+key,"https://other.example.org")}
            try{ net.ask(api,key,before.clip(),emptyList(),"help",null);fail() }
            catch(e:UserError){assertFalse(e.explanation.contains(key))}
            assertEquals(1,count)
        }
        denied{Network{error("not reached")}.ask(api,"github_pat_x",before.clip(),emptyList(),"test",null)}
    }
    private val releaseJson="""{"tag_name":"v1.0.1","draft":false,"prerelease":false,"assets":[{"name":"FundStudy.apk","state":"uploaded","size":1234,"id":55,"digest":"sha256:""".trimEnd()+"a".repeat(64)+"\"}]}"
    @Test fun releaseMetadata(){
        val item=parseRelease(releaseJson)
        assertEquals(10001,item.code)
        assertEquals(55L,item.id)
        assertEquals(1234L,item.size)
        denied {parseRelease(releaseJson.replace("v1.0.1","volatile"))}
        denied {parseRelease(releaseJson.replace("FundStudy.apk","other.apk"))}
        denied {parseRelease(releaseJson.replace("1234","999999999"))}
        denied {parseRelease(releaseJson.replace("a".repeat(64),"bad"))}
        denied {parseRelease(releaseJson.replace("false","true"))}
    }
    @Test fun githubRedirectHasNoBearer(){
        val requests=mutableListOf<Fake>()
        val net=Network { u->
            Fake(u,if(requests.isEmpty())302 else 200,"test","https://release-assets.githubusercontent.com/item?s=123")
                .also {requests.add(it)}
        }
        net.download(parseRelease(releaseJson)){assertEquals("test",String(it.readBytes()))}
        assertEquals(2,requests.size)
        assertNull(requests.first().getRequestProperty("Authorization"))
        assertNull(requests.last().getRequestProperty("Authorization"))
        denied {Policy.downloadRedirect("https://objects.githubusercontent.com.other.example.org/f")}
        denied {Policy.downloadRedirect("http://release-assets.githubusercontent.com/a")}
    }
    @Test fun importUsesAllowlistAndLimits(){
        for(x in listOf("../xx","figures/../../etc","app.js","fund.sqlite.bak","body/12-03.webp","notes/file.pdf","figures/a.png")){
            assertNull(libraryPath("基金从业学习库/"+x))
        }
        assertEquals("body/12-003.webp",libraryPath("基金从业学习库/body/12-003.webp"))
        val data="test".toByteArray()
        denied{copyChecked(data.inputStream(),ByteArrayOutputStream(),2)}
        assertEquals(digest(data),copyChecked(data.inputStream(),ByteArrayOutputStream(),4).second)
        assertNotEquals(digest("test!".toByteArray()),digest(data))
    }
    @Test fun scheduleAndWrongList(){
        val now=LocalDate.of(2026,12,16).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        var r=Record().answer("D","A",now)
        assertTrue(r.pending)
        assertEquals(dayOf(now),nextReview(r))
        for((index,delay) in listOf(1,3,7,14,30,30).withIndex()){
            r=r.answer("A","A",now)
            assertEquals(index<1,r.pending)
            assertEquals(dayOf(now)+delay,nextReview(r))
        }
        assertEquals(7,r.times);assertEquals(6,r.hits);assertEquals(1,r.wrong)
        assertTrue(r.answer("B","D",now).pending)
    }
    @Test fun timedSessionRoundtrip(){
        val e=Exam(listOf("a","b","c"),43210L,mapOf(1 to "B",0 to "D"),2,true,listOf("A","B","C"))
        assertEquals(1,e.hits)
        assertEquals(e,Exam.parse(e.json()))
    }
}

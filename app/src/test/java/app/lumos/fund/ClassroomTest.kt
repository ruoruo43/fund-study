package app.lumos.fund

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

class ClassroomTest{
    private val papers=listOf(ExamPaper("abc","【新版】第一章 基本知识","章节练习",6,null),
        ExamPaper("skip","模拟试题","模拟试卷",10,null),
        ExamPaper("xyz","第二章 进阶","章节练习",5,null))
    private val topics=(1..9).map{n->Topic("x-$n","要点$n","source",
        if(n<7)"第一章基本知识" else "第二章进阶",if(n<=4)"第一节甲" else "第二节乙","","第 $n 页")}
    private val course=syllabus(1,papers,topics)
    private val card=TeachingCard("图形可按边分类","例如六边形有六条边","哪一个有三条边？",
        listOf("正方形","三角形","六边形"),"B","有三条边的是三角形。",listOf("前者有四条边","正确","后者有六条边"))

    @Test fun materialOrderAndIsolation(){
        assertEquals(listOf(3,1),course.map{it.total})
        val all=course.flatMap{it.units}
        assertEquals(topics,all.flatMap{it.topics})
        assertEquals(all.size,all.map{it.id}.distinct().size)
        val text=GuidedProtocol.material(course.first(),all.first(),listOf("一段","二段","三段"))
        assertTrue(text.contains("要点3"))
        assertFalse(text.contains("要点4"))
        assertFalse(text.contains("进阶"))
        assertThrows(UserError::class.java){GuidedProtocol.material(course.first(),all.first(),listOf("a".repeat(11999),"b","c"))}
        assertThrows(IllegalArgumentException::class.java){GuidedProtocol.material(course.first(),all.first(),listOf("a","b"))}
    }
    @Test fun progressAndResumeStayWithinCourse(){
        val c=course.first()
        val first=c.units.first().id
        assertEquals(0,c.resume("missing",emptySet()))
        assertEquals(2,c.resume(c.units[2].id,emptySet()))
        assertEquals(1,c.resume(first,setOf(first)))
        assertEquals(1,c.completed(setOf(first,course.last().units.first().id)))
        assertNotEquals(first,syllabus(3,papers,topics).first().units.first().id)
    }
    @Test fun noAnswersBeforeChoosing(){
        assertNull(card.feedback("Z"));assertNull(card.feedback(null))
        assertFalse(card.visible(null).contains(card.rationale))
        assertFalse(card.visible(null).contains(card.hints[0]))
        assertTrue(card.feedback("B")!!.passed)
        assertFalse(card.feedback("A")!!.passed)
        assertTrue(card.visible("A").contains(card.hints[0]))
        assertFalse(card.visible("A").contains(card.hints[2]))
    }
    @Test fun onlyCurrentUnitCanAcceptReply(){
        val units=course.first().units
        val id=units.first().id
        assertTrue(isCurrentLesson(id,id,5,5,units))
        assertFalse(isCurrentLesson(id,id,4,5,units))
        assertFalse(isCurrentLesson(id,units[1].id,5,5,units))
        assertFalse(isCurrentLesson(id,id,5,5,emptyList()))
        assertFalse(isCurrentLesson(id,null,5,5,units))
    }
    @Test fun malformedCardsAreNotScored(){
        assertEquals(card,GuidedProtocol.parse("```json\n"+card.asJson()+"\n```","test"))
        assertFalse(GuidedProtocol.parse(card.copy(correct="Z").asJson(),"topic").interactive)
        assertFalse(GuidedProtocol.parse(card.copy(options=listOf("a","a","b")).asJson(),"topic").interactive)
        assertThrows(UserError::class.java){GuidedProtocol.parse("{broken","topic")}
        assertThrows(UserError::class.java){GuidedProtocol.parse("{}","topic")}
        assertThrows(UserError::class.java){GuidedProtocol.parse(card.copy(example="").asJson(),"topic")}
        assertFalse(GuidedProtocol.parse("普通文本讲解","test").interactive)
    }
    @Test fun guidedRequestsContainOnlyThisLessonAndLastFourTurns(){
        val config=ApiConfig("https://ai.example.org/v1/responses","class")
        val c=ContextClip("scope","test","COURSE_MATERIAL",emptyList(),false,true,card.visible(null))
        val history=(1..10).map{Message(it%2==1,"turn-$it-content")}
        val payload=TutorProtocol.request(config,c,history,"需要提示",null)
        val raw=payload.toString()
        assertTrue(raw.contains("COURSE_MATERIAL"))
        assertTrue(raw.contains("turn-3-content"))
        assertFalse(raw.contains("turn-2-content"))
        assertFalse(raw.contains(card.rationale))
        assertFalse(payload.getBoolean("store"))
        assertTrue(payload.getString("instructions").contains("不要直接公布"))
        assertFalse(raw.contains("input_image"))
    }

    @Test fun teacherAndStudentOverLocalHttps(){
        val cert=HeldCertificate.Builder().addSubjectAlternativeName("localhost").addSubjectAlternativeName("127.0.0.1").build()
        val host=HandshakeCertificates.Builder().heldCertificate(cert).build()
        val client=HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate).build()
        val server=MockWebServer()
        server.useHttps(host.sslSocketFactory(),false);server.start()
        try{
            val network=Network{url->(server.url(url.path).toUrl().openConnection() as HttpsURLConnection).apply{sslSocketFactory=client.sslSocketFactory()}}
            val source=ContextClip("local","demo","synthetic sample",emptyList(),false,true)
            val cfg=ApiConfig("https://chat.example.org/v1/chat/completions","demo")
            val secret="fake-test-session"
            val message=JSONObject().put("content",card.asJson())
            server.enqueue(MockResponse().setBody(JSONObject().put("choices",org.json.JSONArray().put(JSONObject().put("message",message))).toString()))
            val first=network.ask(cfg,secret,source,emptyList(),GuidedProtocol.opening,null)
            val lecture=GuidedProtocol.parse(first,"demo")
            assertEquals(card,lecture)
            val initial=server.takeRequest(4,TimeUnit.SECONDS)!!
            val body=initial.body.readUtf8()
            assertTrue(body.contains("synthetic sample"))
            assertFalse(body.contains(secret));assertFalse(body.contains(card.rationale))
            assertFalse(lecture.feedback("A")!!.passed)
            server.enqueue(MockResponse().setBody("""{"output_text":"先数一数每条边，再试一次。"}"""))
            val reply=network.ask(cfg.copy(url="https://chat.example.org/v1/responses"),secret,
                source.copy(lessonContext=lecture.visible("A"),answered=true),emptyList(),"请再讲一次",null)
            assertTrue(reply.contains("每条边"))
            val feedback=server.takeRequest(4,TimeUnit.SECONDS)!!
            val text=feedback.body.readUtf8()
            assertTrue(text.contains(lecture.hints.first()))
            assertFalse(text.contains(lecture.hints.last()))
            assertTrue(text.contains("请再讲一次"))
            assertEquals(2,server.requestCount)
        }finally{server.shutdown()}
    }
}

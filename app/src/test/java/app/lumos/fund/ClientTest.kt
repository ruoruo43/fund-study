package app.lumos.fund

import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection

class ClientTest {
    private fun denied(block:()->Any?) {
        try{block();fail("This input must be rejected")}catch(_:UserError){}catch(_:IllegalArgumentException){}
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
    @Test fun twoConsecutiveCorrectAnswersClearAMistake(){
        var record = Record(star = true).answer("D", "A", 1)
        assertTrue(record.pending)
        record = record.answer("A", "A", 2)
        assertTrue(record.pending)
        record = record.answer("A", "A", 3)
        assertFalse(record.pending)
        assertTrue(record.star)
        assertEquals(3, record.times)
        assertEquals(2, record.hits)
        assertEquals(1, record.wrong)
        assertTrue(record.answer("B", "D", 4).pending)
    }
}

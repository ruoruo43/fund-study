package app.lumos.fund

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

/** Loopback only. Server and client trust a fresh test certificate, never a phone trust store. */
class TlsIntegrationTest {
    @Test fun chatFollowUpAndUpdate() {
        val cert=HeldCertificate.Builder().addSubjectAlternativeName("localhost").addSubjectAlternativeName("127.0.0.1").build()
        val serverKeys=HandshakeCertificates.Builder().heldCertificate(cert).build()
        val clientKeys=HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate).build()
        val server=MockWebServer()
        server.useHttps(serverKeys.sslSocketFactory(),false)
        server.start()
        try{
            val fakeToken="fake-test-session"
            val network=Network{target->
                (server.url(target.path).toUrl().openConnection() as HttpsURLConnection).apply {
                    sslSocketFactory=clientKeys.sslSocketFactory()
                }
            }
            val api=ApiConfig("https://chat.example.org/v1/chat/completions","demo")
            val clip=ContextClip("local-test","title","synthetic unit test material",emptyList(),true)
            server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"first reply"}}]}"""))
            assertEquals("first reply",network.ask(api,fakeToken,clip,emptyList(),"practice",null))
            val first=server.takeRequest(5,TimeUnit.SECONDS)!!
            assertEquals("/v1/chat/completions",first.path)
            assertEquals("Bearer "+fakeToken,first.getHeader("Authorization"))
            assertTrue(first.body.readUtf8().contains("synthetic unit test material"))
            server.enqueue(MockResponse().setBody("""{"output":[{"content":[{"type":"output_text","text":"next reply"}]}]}"""))
            assertEquals("next reply",network.ask(api.copy(url="https://chat.example.org/v1/responses"),fakeToken,clip,
                listOf(Message(true,"practice"),Message(false,"first reply")),"again",null))
            val second=server.takeRequest(5,TimeUnit.SECONDS)!!
            val request=JSONObject(second.body.readUtf8())
            assertFalse(request.getBoolean("store"))
            assertEquals("first reply",request.getJSONArray("input").getJSONObject(2).getString("content"))
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location","https://other.example.org/redirect"))
            assertThrows(UserError::class.java){network.ask(api,fakeToken,clip,emptyList(),"again",null)}
            assertEquals(3,server.requestCount)
            server.takeRequest(5,TimeUnit.SECONDS)
            val bytes="fake release".toByteArray()
            val hash=digest(bytes)
            server.enqueue(MockResponse().setBody("""{"tag_name":"v1.0.1","assets":[{"id":44,"name":"FundStudy.apk","state":"uploaded","size":12,"digest":"sha256:$hash"}]}"""))
            val available=network.latest()
            assertEquals(10001,available.code)
            assertEquals(hash,available.sha)
            val check=server.takeRequest(5,TimeUnit.SECONDS)!!
            assertEquals("/repos/ruoruo43/fund-study/releases/latest",check.path)
            assertNull(check.getHeader("Authorization"))
            assertNull(check.getHeader("Cookie"))
            assertEquals(0L,check.bodySize)
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location","https://release-assets.githubusercontent.com/update.apk"))
            server.enqueue(MockResponse().setBody(String(bytes)))
            network.download(available){assertEquals(available.sha,digest(it.readBytes()))}
            assertNull(server.takeRequest(5,TimeUnit.SECONDS)!!.getHeader("Authorization"))
            assertNull(server.takeRequest(5,TimeUnit.SECONDS)!!.getHeader("Authorization"))
        } finally { server.shutdown() }
    }
}

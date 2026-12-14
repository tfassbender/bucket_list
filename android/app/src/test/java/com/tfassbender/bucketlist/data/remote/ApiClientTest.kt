package com.tfassbender.bucketlist.data.remote

import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApiClientTest {
    private val server = MockWebServer()
    private var token: String? = "secret-token"
    private var unauthorized = 0
    private lateinit var api: BucketListApi

    @Before
    fun setUp() {
        server.start()
        val base = server.url("/")
        val client = ApiClientFactory.okHttp(base, { token }, { unauthorized++ }, logRequests = false)
        api = ApiClientFactory.api(base.toString(), client)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun json(status: Int, body: String) = MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body)

    @Test
    fun `sends the bearer token and decodes the space list`() = runTest {
        server.enqueue(json(200, """[{"id":"s1","name":"","personal":true,"myRole":"OWNER","members":[{"userId":"u","displayName":"Tobias","role":"OWNER"}],"listCount":2,"itemCount":5,"doneCount":1,"extra":"ignored"}]"""))
        val result = apiCall { api.spaces() }
        val spaces = (result as ApiResult.Success).value
        assertEquals("s1", spaces.single().id)
        assertTrue(spaces.single().members.single().isOwner)
        assertEquals("Bearer secret-token", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `error bodies become codes`() = runTest {
        server.enqueue(json(400, """{"code":"INVALID_TITLE","message":"for logs"}"""))
        server.enqueue(MockResponse().setResponseCode(502).setBody("<html>proxy</html>"))
        assertEquals("INVALID_TITLE", apiCall { api.spaces() }.errorOrNull()?.code)
        assertEquals("INTERNAL_ERROR", apiCall { api.spaces() }.errorOrNull()?.code)
    }

    @Test
    fun `a 401 with the token logs out, a wrong password doesn't`() = runTest {
        server.enqueue(json(401, """{"code":"TOKEN_REVOKED","message":""}"""))
        server.enqueue(json(401, """{"code":"INVALID_CREDENTIALS","message":""}"""))
        apiCall { api.me() }
        assertEquals(1, unauthorized)
        apiCall { api.changePassword(ChangePasswordRequest("wrong", "newpassword")) }
        assertEquals(1, unauthorized)
    }

    @Test
    fun `no token, no logout on 401`() = runTest {
        token = null
        server.enqueue(json(401, """{"code":"INVALID_CREDENTIALS","message":""}"""))
        assertEquals("INVALID_CREDENTIALS", apiCall { api.login(LoginRequest("a@b.de", "x")) }.errorOrNull()?.code)
        assertNull(server.takeRequest().getHeader("Authorization"))
        assertEquals(0, unauthorized)
    }

    @Test
    fun `204 answers are successes`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(apiCallNoContent { api.deleteList("s", "l") } is ApiResult.Success)
    }

    @Test
    fun `a version conflict carries the current item`() = runTest {
        server.enqueue(json(409, """{"code":"VERSION_CONFLICT","message":"","current":{"id":"i","title":"Porto","version":4,"createdBy":"u","createdAt":"t","updatedBy":"eva","updatedAt":"t"}}"""))
        val error = apiCall { api.updateItem("s", "l", "i", UpdateItemRequest(3, "Lisbon", null, emptyList(), null, null, null)) }.errorOrNull()!!
        val current = error.conflictCurrent(Item.serializer())!!
        assertEquals("Porto", current.title)
        assertEquals(4L, current.version)
        assertNull(ApiError.Server(400, "INVALID_TITLE", "{}").conflictCurrent(Item.serializer()))
    }

    @Test
    fun `nulls are sent so a PATCH can clear a field`() = runTest {
        server.enqueue(json(200, """{"id":"i","title":"Lisbon","version":4,"createdBy":"u","createdAt":"t","updatedBy":"u","updatedAt":"t"}"""))
        apiCall { api.updateItem("s", "l", "i", UpdateItemRequest(3, "Lisbon", null, emptyList(), null, null, null)) }
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"notes\":null"))
        assertTrue(body, body.contains("\"baseVersion\":3"))
    }

    @Test
    fun `network errors are reported, not thrown`() = runTest {
        server.shutdown()
        assertEquals(ApiError.NETWORK_ERROR, apiCall { api.spaces() }.errorOrNull()?.code)
    }

    @Test
    fun `the token never goes to another host or over plain http to a remote host`() {
        val seen = mutableListOf<String?>()
        val capture = okhttp3.Interceptor { chain ->
            seen += chain.request().header("Authorization")
            okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
                .body(okhttp3.ResponseBody.create(null, "")).build()
        }
        fun client(host: String) = OkHttpClient.Builder().addInterceptor(AuthInterceptor(host, { "t" }, {})).addInterceptor(capture).build()

        client("api.example").newCall(Request.Builder().url("https://other.example/x").build()).execute()
        assertNull(seen.last())
        client("api.example").newCall(Request.Builder().url("https://api.example/x").build()).execute()
        assertEquals("Bearer t", seen.last())
        val insecure = runCatching { client("api.example").newCall(Request.Builder().url("http://api.example/x").build()).execute() }
        assertTrue(insecure.exceptionOrNull() is InsecureTokenTransportException)
        client("10.0.2.2").newCall(Request.Builder().url("http://10.0.2.2:4724/x").build()).execute()
        assertEquals("Bearer t", seen.last())
        assertEquals("api.example", "https://api.example/".toHttpUrl().host)
    }
}

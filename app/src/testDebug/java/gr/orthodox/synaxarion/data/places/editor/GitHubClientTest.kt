package gr.orthodox.synaxarion.data.places.editor

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64

class GitHubClientTest {

    private val server = MockWebServer()
    private lateinit var client: GitHubClient

    @Before
    fun setUp() {
        server.start()
        client = GitHubClient(OkHttpClient(), server.url("/"), "owner/repo", "secret")
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun bodyOf(request: mockwebserver3.RecordedRequest) =
        Json.parseToJsonElement(request.body!!.utf8()).jsonObject

    @Test
    fun `branch from main`() = runTest {
        server.enqueue(MockResponse(body = """{"object": {"sha": "abc"}}"""))
        server.enqueue(MockResponse(code = 201, body = "{}"))

        client.createBranch("places/1", client.branchSha("main"))

        val get = server.takeRequest()
        assertEquals("/repos/owner/repo/git/ref/heads/main", get.url.encodedPath)
        assertEquals("Bearer secret", get.headers["Authorization"])
        val post = server.takeRequest()
        assertEquals("POST", post.method)
        assertEquals("/repos/owner/repo/git/refs", post.url.encodedPath)
        assertEquals("refs/heads/places/1", bodyOf(post)["ref"]!!.jsonPrimitive.content)
        assertEquals("abc", bodyOf(post)["sha"]!!.jsonPrimitive.content)
    }

    @Test
    fun `missing file reads as null, existing file is decoded`() = runTest {
        server.enqueue(MockResponse(code = 404, body = """{"message": "Not Found"}"""))
        val text = "{\"saints\": []}\nΆγιος\n"
        // GitHub wraps base64 content in lines.
        val encoded = Base64.getMimeEncoder().encodeToString(text.toByteArray()).replace("\r\n", "\\n")
        server.enqueue(MockResponse(body = """{"sha": "s1", "content": "$encoded"}"""))

        assertNull(client.getFile("data/places.json", "places/1"))
        assertEquals(RemoteFile(text, "s1"), client.getFile("data/places.json", "places/1"))

        val first = server.takeRequest()
        assertEquals("/repos/owner/repo/contents/data/places.json", first.url.encodedPath)
        assertEquals("places/1", first.url.queryParameter("ref"))
    }

    @Test
    fun `put file sends base64 content, branch and sha`() = runTest {
        server.enqueue(MockResponse(code = 200, body = "{}"))
        client.putFile("data/places.json", "places/1", "Άγιος", sha = "s1", message = "Places: Α")

        val put = server.takeRequest()
        assertEquals("PUT", put.method)
        val body = bodyOf(put)
        assertEquals("Άγιος", String(Base64.getDecoder().decode(body["content"]!!.jsonPrimitive.content)))
        assertEquals("places/1", body["branch"]!!.jsonPrimitive.content)
        assertEquals("s1", body["sha"]!!.jsonPrimitive.content)
    }

    @Test
    fun `pull request creation and status`() = runTest {
        server.enqueue(MockResponse(code = 201, body = """{"number": 7, "html_url": "https://github.com/owner/repo/pull/7"}"""))
        server.enqueue(MockResponse(body = """{"state": "closed", "merged": true}"""))

        assertEquals(CreatedPullRequest(7, "https://github.com/owner/repo/pull/7"), client.createPullRequest("places/1", "main", "T", "B"))
        assertEquals(PullRequestStatus(open = false, merged = true), client.pullRequestStatus(7))
    }

    @Test
    fun `errors carry GitHub's message`() = runTest {
        server.enqueue(MockResponse(code = 401, body = """{"message": "Bad credentials"}"""))
        val error = runCatching { client.putFile("p", "b", "t", null, "m") }.exceptionOrNull()
        assertTrue(error is GitHubException)
        assertEquals(401, (error as GitHubException).code)
        assertTrue(error.message!!.contains("Bad credentials"))
    }
}

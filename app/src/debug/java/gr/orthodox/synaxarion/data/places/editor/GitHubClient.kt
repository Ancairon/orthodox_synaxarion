package gr.orthodox.synaxarion.data.places.editor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64

class GitHubException(val code: Int, message: String) : IOException(message)

data class RemoteFile(val text: String, val sha: String)
data class PullRequestStatus(val open: Boolean, val merged: Boolean)
data class CreatedPullRequest(val number: Int, val url: String)

/** The few GitHub REST calls the places editor needs. Plain JVM code, so it is unit-testable. */
class GitHubClient(
    private val httpClient: OkHttpClient,
    private val apiBase: HttpUrl,
    /** "owner/name". */
    private val repo: String,
    private val token: String,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun branchSha(branch: String): String =
        get("git/ref/heads/$branch")!!["object"]!!.jsonObject["sha"]!!.jsonPrimitive.content

    suspend fun createBranch(branch: String, sha: String) {
        send("POST", "git/refs", buildJsonObject {
            put("ref", "refs/heads/$branch")
            put("sha", sha)
        })
    }

    /** Null when the file does not exist on [ref]. */
    suspend fun getFile(path: String, ref: String): RemoteFile? {
        val body = get("contents/$path?ref=$ref") ?: return null
        val content = body["content"]!!.jsonPrimitive.content.replace("\n", "")
        return RemoteFile(String(Base64.getDecoder().decode(content), Charsets.UTF_8), body["sha"]!!.jsonPrimitive.content)
    }

    suspend fun putFile(path: String, branch: String, text: String, sha: String?, message: String) {
        send("PUT", "contents/$path", buildJsonObject {
            put("message", message)
            put("content", Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8)))
            put("branch", branch)
            sha?.let { put("sha", it) }
        })
    }

    suspend fun createPullRequest(head: String, base: String, title: String, body: String): CreatedPullRequest {
        val response = send("POST", "pulls", buildJsonObject {
            put("title", title)
            put("head", head)
            put("base", base)
            put("body", body)
        })
        return CreatedPullRequest(response["number"]!!.jsonPrimitive.int, response["html_url"]!!.jsonPrimitive.content)
    }

    suspend fun pullRequestStatus(number: Int): PullRequestStatus {
        val body = get("pulls/$number")!!
        return PullRequestStatus(
            open = body["state"]!!.jsonPrimitive.content == "open",
            merged = body["merged"]?.jsonPrimitive?.boolean == true,
        )
    }

    /** Null on 404. */
    private suspend fun get(path: String): JsonObject? = call(request(path).get().build(), allowNotFound = true)

    private suspend fun send(method: String, path: String, body: JsonObject): JsonObject =
        call(request(path).method(method, body.toString().toRequestBody(JSON)).build(), allowNotFound = false)!!

    private fun request(path: String): Request.Builder {
        val (pathPart, query) = path.split('?', limit = 2).let { it[0] to it.getOrNull(1) }
        val url = apiBase.newBuilder()
            .addPathSegments("repos/$repo/$pathPart")
            .apply { query?.let { encodedQuery(it) } }
            .build()
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
    }

    private suspend fun call(request: Request, allowNotFound: Boolean): JsonObject? = withContext(Dispatchers.IO) {
        httpClient.newCall(request).execute().use { response ->
            val text = response.body.string()
            when {
                response.code == 404 && allowNotFound -> null
                !response.isSuccessful -> throw GitHubException(response.code, "GitHub ${response.code}: ${message(text)}")
                else -> json.parseToJsonElement(text).jsonObject
            }
        }
    }

    private fun message(body: String): String = try {
        json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.content ?: body.take(200)
    } catch (e: Exception) {
        body.take(200)
    }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}

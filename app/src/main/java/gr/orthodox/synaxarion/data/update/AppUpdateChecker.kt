package gr.orthodox.synaxarion.data.update

import gr.orthodox.synaxarion.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** A published release newer than the installed app (decision 76). */
data class AppUpdate(val version: String, val pageUrl: String)

@Serializable
internal data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String,
)

/** Asks GitHub for the repo's latest release; drafts and pre-releases are never "latest". */
@Singleton
class AppUpdateChecker @Inject constructor(
    private val httpClient: OkHttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * The latest release if it is newer than [installed], else null. A repo without releases
     * counts as up to date.
     *
     * @throws IOException on network or HTTP errors.
     */
    suspend fun check(installed: String = BuildConfig.VERSION_NAME): AppUpdate? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "synaxarion-android")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (response.code == 404) return@withContext null
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} from GitHub releases")
            val release = json.decodeFromString(GitHubRelease.serializer(), response.body.string())
            val latest = release.tagName.removePrefix("v")
            if (isNewer(latest, installed)) AppUpdate(latest, release.htmlUrl) else null
        }
    }
}

/**
 * Whether [candidate] is a later X.Y.Z version than [installed]. Anything not shaped X.Y.Z is
 * never newer, so a stray tag cannot nag users.
 */
internal fun isNewer(candidate: String, installed: String): Boolean {
    val a = parseVersion(candidate) ?: return false
    val b = parseVersion(installed) ?: return true
    return a.zip(b).firstOrNull { (x, y) -> x != y }?.let { (x, y) -> x > y } ?: false
}

private fun parseVersion(text: String): List<Int>? =
    text.split('.').takeIf { it.size == 3 }?.map { it.toIntOrNull() ?: return null }

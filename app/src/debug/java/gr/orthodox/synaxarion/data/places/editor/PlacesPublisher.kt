package gr.orthodox.synaxarion.data.places.editor

import android.util.Log
import gr.orthodox.synaxarion.BuildConfig
import gr.orthodox.synaxarion.data.places.PlacesCodec
import gr.orthodox.synaxarion.data.places.PlacesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

sealed interface PublishResult {
    data object NoToken : PublishResult
    data object NothingToSend : PublishResult
    data class Sent(val pullRequestUrl: String?) : PublishResult
    data class Failed(val message: String) : PublishResult
}

/**
 * Sends drafts to GitHub (decision 37): every save adds a commit to the one open pull request;
 * once that pull request is merged or closed, the next save starts a new branch from main.
 */
@Singleton
class PlacesPublisher @Inject constructor(
    private val httpClient: OkHttpClient,
    private val tokenStore: GitHubTokenStore,
    private val drafts: PlacesDraftStore,
    private val places: PlacesRepository,
) {
    private val mutex = Mutex()

    suspend fun publish(): PublishResult = mutex.withLock {
        val token = tokenStore.get() ?: return PublishResult.NoToken
        val github = GitHubClient(httpClient, API.toHttpUrl(), BuildConfig.PLACES_REPO, token)
        try {
            publishWith(github)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Publishing places failed", e)
            PublishResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    private suspend fun publishWith(github: GitHubClient): PublishResult {
        drafts.current.value.pullRequest?.number?.let { number ->
            val status = github.pullRequestStatus(number)
            if (!status.open) {
                drafts.pullRequestFinished()
                // Merged edits are now in main; fetch them so the device does not fall back to old data.
                if (status.merged) runCatching { places.syncPublished() }
            }
        }

        val state = drafts.current.value
        val toSend = state.unpushed.mapNotNull { state.drafts[it] }
        if (toSend.isEmpty()) return state.pullRequest?.let { PublishResult.Sent(it.url) } ?: PublishResult.NothingToSend

        val branch = state.pullRequest?.branch ?: newBranchName().also { name ->
            github.createBranch(name, github.branchSha(BASE_BRANCH))
            // Saved before the PR exists, so an interrupted publish reuses this branch.
            drafts.setPullRequest(OpenPullRequest(branch = name))
        }

        val remote = github.getFile(PATH, branch)
        val saints = (remote?.text?.let(PlacesCodec::decode).orEmpty()).associateBy { it.id }.toMutableMap()
        toSend.forEach { saint -> if (saint.points.isEmpty()) saints.remove(saint.id) else saints[saint.id] = saint }
        github.putFile(
            path = PATH,
            branch = branch,
            text = PlacesCodec.encode(saints.values),
            sha = remote?.sha,
            message = "Places: " + toSend.joinToString(", ") { it.title },
        )

        var pr = drafts.current.value.pullRequest ?: OpenPullRequest(branch)
        if (pr.number == null) {
            val created = github.createPullRequest(
                head = branch,
                base = BASE_BRANCH,
                title = "Τοποθεσίες αγίων",
                body = "Τοποθεσίες αγίων από την εφαρμογή (επεξεργασία από κινητό).",
            )
            pr = pr.copy(number = created.number, url = created.url)
            drafts.setPullRequest(pr)
        }
        drafts.markPushed(toSend)
        return PublishResult.Sent(pr.url)
    }

    private fun newBranchName() = "places/" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))

    companion object {
        const val API = "https://api.github.com/"
        const val BASE_BRANCH = "main"
        const val PATH = "data/places.json"
        private const val TAG = "PlacesPublisher"
    }
}

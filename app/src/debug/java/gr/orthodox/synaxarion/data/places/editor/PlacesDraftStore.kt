package gr.orthodox.synaxarion.data.places.editor

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import gr.orthodox.synaxarion.data.places.PlacesDrafts
import gr.orthodox.synaxarion.data.places.SaintPlaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** The pull request that collects edits (decision 37). [number] is null between branch and PR creation. */
@Serializable
data class OpenPullRequest(val branch: String, val number: Int? = null, val url: String? = null)

/**
 * Local edits (decision 43). A draft stays visible on this device until the pull request that
 * carries it is merged or closed; [unpushed] lists drafts that the pull request does not hold yet.
 */
@Serializable
data class DraftState(
    val drafts: Map<String, SaintPlaces> = emptyMap(),
    val unpushed: Set<String> = emptySet(),
    val pullRequest: OpenPullRequest? = null,
)

@Singleton
class PlacesDraftStore @Inject constructor(@ApplicationContext context: Context) : PlacesDrafts {

    private val file = File(context.filesDir, "places_drafts.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val state = MutableStateFlow(load())

    val current: StateFlow<DraftState> = state.asStateFlow()

    override val drafts: Flow<Map<String, SaintPlaces>> = state.map { it.drafts }

    suspend fun save(saint: SaintPlaces) = update {
        it.copy(drafts = it.drafts + (saint.id to saint), unpushed = it.unpushed + saint.id)
    }

    suspend fun setPullRequest(pr: OpenPullRequest) = update { it.copy(pullRequest = pr) }

    /** Marks [pushed] as carried by the pull request, unless edited again since. */
    suspend fun markPushed(pushed: Collection<SaintPlaces>) = update { s ->
        s.copy(unpushed = s.unpushed - pushed.filter { s.drafts[it.id] == it }.map { it.id }.toSet())
    }

    /**
     * The pull request was merged or closed: its drafts are now published or rejected, so they
     * go (decision 37). Drafts it did not carry stay for the next pull request.
     */
    suspend fun pullRequestFinished() = update { s ->
        DraftState(drafts = s.drafts.filterKeys { it in s.unpushed }, unpushed = s.unpushed, pullRequest = null)
    }

    private suspend fun update(change: (DraftState) -> DraftState) = mutex.withLock {
        val next = change(state.value)
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(DraftState.serializer(), next))
            check(tmp.renameTo(file)) { "Could not replace $file" }
        }
        state.value = next
    }

    private fun load(): DraftState = try {
        if (file.exists()) json.decodeFromString(DraftState.serializer(), file.readText()) else DraftState()
    } catch (e: Exception) {
        Log.e("PlacesDraftStore", "Drafts unreadable", e)
        DraftState()
    }
}

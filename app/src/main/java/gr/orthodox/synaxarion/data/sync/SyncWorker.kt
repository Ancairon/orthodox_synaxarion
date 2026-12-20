package gr.orthodox.synaxarion.data.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import gr.orthodox.synaxarion.BuildConfig
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.places.PlacesRepository
import gr.orthodox.synaxarion.data.remote.RemoteContentSource
import java.io.IOException

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val syncRepository: SyncRepository,
    private val iconStore: IconStore,
    private val remoteContent: RemoteContentSource,
    private val places: PlacesRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val manual = inputData.getBoolean(KEY_MANUAL, false)
        return try {
            // Sample data batches are skipped when a remote content source provides the content.
            val newEntries = if (!remoteContent.usesSampleData) {
                0
            } else {
                when (val outcome = syncRepository.sync(BuildConfig.MANIFEST_URL)) {
                    SyncOutcome.UpToDate -> 0
                    is SyncOutcome.Updated -> outcome.inserted + outcome.updated
                }
            }
            // Also runs when up to date, to fetch icons that failed on an earlier run.
            iconStore.sync()
            syncPlaces()
            Result.success(workDataOf(KEY_NEW_ENTRIES to newEntries))
        } catch (e: IOException) {
            Log.w(TAG, "Sync failed", e)
            // Background runs retry with backoff; a manual check reports the failure right away.
            if (manual) Result.failure() else Result.retry()
        } catch (e: Exception) {
            // Malformed remote data: retrying will not help until the data is fixed.
            Log.e(TAG, "Sync data error", e)
            Result.failure()
        }
    }

    /**
     * Runs in every build, since places are keyed by saint.gr ids (decision 31). Failures only
     * log: the repo may not exist yet (decision 41), and the last good copy stays in use.
     */
    private suspend fun syncPlaces() {
        try {
            places.syncPublished()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Places sync failed", e)
        }
    }

    companion object {
        const val KEY_MANUAL = "manual"
        const val KEY_NEW_ENTRIES = "new_entries"
        private const val TAG = "SyncWorker"
    }
}

package gr.orthodox.synaxarion.data.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.places.PlacesRepository
import java.io.IOException

/**
 * Daily and manual refresh (decisions 82–83): downloads icons that failed before, then the
 * published places. Saint texts come from saint.gr on demand, not from here.
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val iconStore: IconStore,
    private val places: PlacesRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val manual = inputData.getBoolean(KEY_MANUAL, false)
        return try {
            // Icon failures are logged per icon inside IconStore and never fail the run.
            iconStore.sync()
            val changed = places.syncPublished()
            Result.success(workDataOf(KEY_CHANGED_PLACES to changed))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "Places sync failed", e)
            // Background runs retry with backoff; a manual check reports the failure right away.
            if (manual) Result.failure() else Result.retry()
        } catch (e: Exception) {
            // Malformed places file: retrying will not help until the file is fixed.
            Log.e(TAG, "Places data error", e)
            Result.failure()
        }
    }

    companion object {
        const val KEY_MANUAL = "manual"
        const val KEY_CHANGED_PLACES = "changed_places"
        private const val TAG = "SyncWorker"
    }
}

package gr.orthodox.synaxarion.data.update

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.notification.NotificationHelper
import java.io.IOException

/** Weekly or manual release check (decision 76). */
@HiltWorker
class AppUpdateWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val checker: AppUpdateChecker,
    private val settings: SettingsRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val manual = inputData.getBoolean(KEY_MANUAL, false)
        val update = try {
            checker.check()
        } catch (e: IOException) {
            Log.w(TAG, "Update check failed", e)
            return if (manual) Result.failure() else Result.retry()
        } catch (e: kotlinx.serialization.SerializationException) {
            Log.e(TAG, "Unexpected release data", e)
            return Result.failure()
        }
        // A manual check answers in Ρυθμίσεις; the weekly one notifies once per version.
        if (update != null && !manual && settings.lastNotifiedUpdate() != update.version) {
            NotificationHelper.showAppUpdate(applicationContext, update)
            settings.setLastNotifiedUpdate(update.version)
        }
        return Result.success(workDataOf(KEY_VERSION to update?.version, KEY_URL to update?.pageUrl))
    }

    companion object {
        const val KEY_MANUAL = "manual"
        const val KEY_VERSION = "version"
        const val KEY_URL = "url"
        private const val TAG = "AppUpdateWorker"
    }
}

package gr.orthodox.synaxarion.data.update

import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import gr.orthodox.synaxarion.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Schedules release checks; debug builds never check (decision 76). */
@Singleton
class AppUpdateScheduler @Inject constructor(
    private val workManager: WorkManager,
) {
    private val networkConstraint = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Turns the weekly check on or off; KEEP so app restarts do not reset the schedule. */
    fun setWeekly(enabled: Boolean) {
        if (!enabled || BuildConfig.DEBUG) {
            workManager.cancelUniqueWork(WEEKLY_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(7, TimeUnit.DAYS)
            .setConstraints(networkConstraint)
            .build()
        workManager.enqueueUniquePeriodicWork(WEEKLY_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun checkNow() {
        if (BuildConfig.DEBUG) return
        val request = OneTimeWorkRequestBuilder<AppUpdateWorker>()
            .setConstraints(networkConstraint)
            .setInputData(workDataOf(AppUpdateWorker.KEY_MANUAL to true))
            .build()
        workManager.enqueueUniqueWork(MANUAL_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /** State of the most recent manual check, or null if none has run. */
    fun observeManualCheck(): Flow<WorkInfo?> =
        workManager.getWorkInfosForUniqueWorkFlow(MANUAL_WORK).map { it.lastOrNull() }

    private companion object {
        const val WEEKLY_WORK = "app-update-weekly"
        const val MANUAL_WORK = "app-update-manual"
    }
}

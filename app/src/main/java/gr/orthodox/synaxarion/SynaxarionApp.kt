package gr.orthodox.synaxarion

import gr.orthodox.synaxarion.data.update.AppUpdateScheduler
import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.data.sync.SyncScheduler
import gr.orthodox.synaxarion.notification.DailyNotificationScheduler
import gr.orthodox.synaxarion.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SynaxarionApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var repository: SynaxarionRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var syncScheduler: SyncScheduler
    @Inject lateinit var notificationScheduler: DailyNotificationScheduler
    @Inject lateinit var appUpdateScheduler: AppUpdateScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
        syncScheduler.schedulePeriodic()
        appScope.launch {
            repository.removeOldSamples()
            // Re-arm the alarm: it is lost after force-stop and must exist after an update.
            val current = settings.currentSettings()
            appUpdateScheduler.setWeekly(current.appUpdateChecks)
            if (current.notificationsEnabled) {
                notificationScheduler.schedule(current.notificationHour, current.notificationMinute)
            }
        }
    }
}

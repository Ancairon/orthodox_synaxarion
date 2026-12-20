package gr.orthodox.synaxarion.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.namedays.NamedaysRepository
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.data.remote.RemoteContentSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject

/** Fires at the daily notification time: posts today's synaxaria and schedules tomorrow. */
@AndroidEntryPoint
class DailyNotificationReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: SynaxarionRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var scheduler: DailyNotificationScheduler
    @Inject lateinit var remoteContent: RemoteContentSource
    @Inject lateinit var namedays: NamedaysRepository

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val current = settings.currentSettings()
                if (!current.notificationsEnabled) return@launch
                // Schedule tomorrow first so a failure below cannot stop future notifications.
                scheduler.schedule(current.notificationHour, current.notificationMinute)
                repository.ensureSeeded()
                val today = LocalDate.now()
                // Best effort: without a connection the notification uses whatever is cached.
                try {
                    remoteContent.ensureDay(today)
                } catch (e: IOException) {
                    Log.w("DailyNotification", "Could not fetch today", e)
                }
                NotificationHelper.showDaily(context, today, repository.getDay(today))
                // Same time and switch as the daily notification (decision 69).
                NotificationHelper.showNamedays(context, namedays.forDate(today))
            } finally {
                pending.finish()
            }
        }
    }
}

package gr.orthodox.synaxarion.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import androidx.core.content.ContextCompat
import gr.orthodox.synaxarion.MainActivity
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.calendar.Fasting
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
import gr.orthodox.synaxarion.ui.reader.ReaderActivity
import gr.orthodox.synaxarion.ui.util.formatLongDate
import gr.orthodox.synaxarion.ui.util.labelRes
import java.time.LocalDate

object NotificationHelper {

    private const val CHANNEL_ID = "daily_synaxarion"
    private const val NOTIFICATION_ID = 1

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.notification_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /**
     * Shows today's synaxaria. The collapsed view lists the day's titles; expanding it
     * (BigTextStyle) shows the summary of the first entry. Tapping opens that entry.
     */
    fun showDaily(context: Context, date: LocalDate, entries: List<SynaxarionEntity>) {
        if (entries.isEmpty() || !canPost(context)) return

        val first = entries.first()
        val fasting = Fasting.level(date).labelRes()?.let(context::getString)
        val titles = entries.joinToString(" · ") { it.title }
        val bigText = buildString {
            fasting?.let { append(it).append("\n\n") }
            append(first.title)
            if (first.summary.isNotBlank()) append("\n").append(first.summary)
            if (entries.size > 1) {
                append("\n\n")
                append(context.getString(R.string.notification_also_today))
                append(" ")
                append(entries.drop(1).joinToString(" · ") { it.title })
            }
        }

        // Reader on top of the main screen, so back from the reader lands on today's list.
        val contentIntent = TaskStackBuilder.create(context)
            .addNextIntent(Intent(context, MainActivity::class.java))
            .addNextIntent(ReaderActivity.intent(context, first.entryId))
            .getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)!!

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_cross)
            .setContentTitle(context.getString(R.string.notification_title, formatLongDate(date)))
            .setContentText(listOfNotNull(fasting, titles).joinToString(" · "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    /** POST_NOTIFICATIONS is a runtime permission only from Android 13. */
    fun canPost(context: Context): Boolean {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}

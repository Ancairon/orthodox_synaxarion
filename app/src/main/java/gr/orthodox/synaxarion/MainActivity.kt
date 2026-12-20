package gr.orthodox.synaxarion

import gr.orthodox.synaxarion.notification.NotificationHelper
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.Manifest
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint
import gr.orthodox.synaxarion.data.icons.IconStore
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.ui.navigation.AppNavHost
import gr.orthodox.synaxarion.ui.setAppContent
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var iconStore: IconStore

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLocale())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setAppContent(settingsRepository, iconStore) {
            AskNotificationsOnce(settingsRepository)
            AppNavHost()
        }
    }
}

/**
 * Asks once, on first launch, to post notifications (decision 78): the daily synaxarion,
 * namedays and app updates all need it on Android 13+. A refusal is handled in Ρυθμίσεις.
 */
@Composable
private fun AskNotificationsOnce(settings: SettingsRepository) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (!NotificationHelper.canPost(context) && settings.claimNotificationPermissionPrompt()) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

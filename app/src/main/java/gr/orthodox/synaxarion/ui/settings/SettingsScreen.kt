package gr.orthodox.synaxarion.ui.settings

import androidx.core.app.ActivityCompat
import android.content.ContextWrapper
import android.content.Context
import android.app.Activity
import gr.orthodox.synaxarion.BuildConfig
import androidx.compose.material3.TopAppBarDefaults
import gr.orthodox.synaxarion.ui.components.frameColor
import gr.orthodox.synaxarion.ui.components.InnerScreen
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import gr.orthodox.synaxarion.APP_LOCALE
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.data.prefs.ThemeMode
import gr.orthodox.synaxarion.notification.NotificationHelper
import gr.orthodox.synaxarion.ui.theme.supportsDynamicColor
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    bottomInset: Dp,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    // Re-read on every lifecycle change, so returning from the system settings screen updates it.
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val exactAllowed = remember(lifecycleState) { viewModel.exactAlarmsAllowed() }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
        if (granted) viewModel.setNotificationsEnabled(true)
    }

    // Granting here only lets the update notice through; the daily notification keeps its own switch.
    val updatePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun onNotificationsToggled(enabled: Boolean) {
        if (!enabled) {
            viewModel.setNotificationsEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.canPost(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permissionDenied = false
            viewModel.setNotificationsEnabled(true)
        }
    }

    Scaffold(
        containerColor = frameColor(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = frameColor(), scrolledContainerColor = frameColor()),
            )
        },
    ) { padding ->
        // Settings scroll inside the rounded inner screen (decision 72).
        InnerScreen(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = bottomInset)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            SectionHeader(stringResource(R.string.settings_appearance))
            Text(
                stringResource(R.string.settings_theme),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ThemeSelector(
                selected = state.settings.themeMode,
                onSelect = viewModel::setThemeMode,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            val dynamicSupported = supportsDynamicColor()
            SwitchItem(
                title = stringResource(R.string.settings_dynamic_color),
                subtitle = stringResource(
                    if (dynamicSupported) R.string.settings_dynamic_color_desc else R.string.settings_dynamic_color_unsupported,
                ),
                checked = state.settings.dynamicColor && dynamicSupported,
                enabled = dynamicSupported,
                onCheckedChange = viewModel::setDynamicColor,
            )

            SectionHeader(stringResource(R.string.settings_notifications))
            SwitchItem(
                title = stringResource(R.string.settings_daily_notification),
                subtitle = stringResource(
                    if (permissionDenied) R.string.settings_notification_denied else R.string.settings_daily_notification_desc,
                ),
                checked = state.settings.notificationsEnabled,
                onCheckedChange = ::onNotificationsToggled,
            )
            if (permissionDenied) {
                TextButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    },
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) { Text(stringResource(R.string.settings_open_system_settings)) }
            }
            val time = LocalTime.of(state.settings.notificationHour, state.settings.notificationMinute)
            ListItem(
                onClick = { showTimePicker = true },
                enabled = state.settings.notificationsEnabled,
                colors = transparentListItem(),
                supportingContent = { Text(time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(APP_LOCALE))) },
            ) { Text(stringResource(R.string.settings_notification_time)) }
            if (state.settings.notificationsEnabled && !exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    },
                    colors = transparentListItem(),
                    supportingContent = { Text(stringResource(R.string.settings_exact_time_off)) },
                ) { Text(stringResource(R.string.settings_exact_time)) }
            }

            SectionHeader(stringResource(R.string.settings_data))
            DataStatus(state, onUpdatePlaces = viewModel::checkForUpdates)
            // Debug builds are signed differently and cannot update from GitHub (decision 76).
            if (!BuildConfig.DEBUG) {
                SectionHeader(stringResource(R.string.settings_app_updates))
                SwitchItem(
                    title = stringResource(R.string.settings_app_update_weekly),
                    subtitle = stringResource(R.string.settings_app_update_weekly_desc),
                    checked = state.settings.appUpdateChecks,
                    onCheckedChange = viewModel::setAppUpdateChecks,
                )
                // Without the permission the weekly check finds updates but cannot say so (decision 78).
                val canNotify = remember(lifecycleState) { NotificationHelper.canPost(context) }
                if (!canNotify) {
                    NotificationsOffRow(onEnable = {
                        val activity = context.findActivity()
                        // Android stops showing the prompt after repeated refusals; the system screen still works.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null &&
                            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
                        ) {
                            updatePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }
                    })
                }
                AppUpdateStatusRow(state.appUpdate, onCheck = viewModel::checkForAppUpdate)
            }
            viewModel.editorHooks.SettingsSection()
            SectionHeader(stringResource(R.string.settings_about))
            AboutSection()
            Spacer(Modifier.height(24.dp))
        }
        }
    }

    if (showTimePicker) {
        NotificationTimeDialog(
            hour = state.settings.notificationHour,
            minute = state.settings.notificationMinute,
            is24Hour = DateFormat.is24HourFormat(context),
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                viewModel.setNotificationTime(h, m)
                showTimePicker = false
            },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
    )
}

@Composable
// Plain rows: the switch shows the on/off state, so checked rows look the same as unchecked ones.
private fun transparentListItem() = ListItemDefaults.colors(
    containerColor = MaterialTheme.colorScheme.background,
    selectedContainerColor = MaterialTheme.colorScheme.background,
    selectedContentColor = MaterialTheme.colorScheme.onSurface,
    selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun SwitchItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    // Toggleable list item: the whole row flips the switch; the Switch itself is display-only.
    ListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = transparentListItem(),
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
    ) { Text(title) }
}

@Composable
private fun ThemeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(
        ThemeMode.SYSTEM to R.string.theme_system,
        ThemeMode.LIGHT to R.string.theme_light,
        ThemeMode.DARK to R.string.theme_dark,
        ThemeMode.OLED to R.string.theme_oled,
    )
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                // The filled segment already marks the selection; dropping the check icon leaves
                // room for the Greek labels, which also shrink to fit at large font sizes.
                icon = {},
                label = {
                    Text(
                        text = stringResource(label),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 10.sp,
                            maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun DataStatus(state: SettingsUiState, onUpdatePlaces: () -> Unit) {
    val placesUpdated = state.placesUpdatedAt?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(APP_LOCALE))
    } ?: stringResource(R.string.settings_never)

    ListItem(
        colors = transparentListItem(),
        supportingContent = { Text(stringResource(R.string.settings_saved_saints_offline)) },
    ) { Text(stringResource(R.string.settings_saved_saints, state.entryCount)) }
    ListItem(
        colors = transparentListItem(),
        supportingContent = { Text(stringResource(R.string.settings_places_updated, placesUpdated)) },
    ) { Text(pluralStringResource(R.plurals.settings_places_count, state.placesCount, state.placesCount)) }
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val running = state.manualSync == ManualSyncStatus.Running
        Button(onClick = onUpdatePlaces, enabled = !running) {
            if (running) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
            } else {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.settings_update_places))
        }
        val message = when (val s = state.manualSync) {
            is ManualSyncStatus.Done ->
                if (s.changedPlaces == 0) stringResource(R.string.sync_no_changes)
                else pluralStringResource(R.plurals.sync_places_changed, s.changedPlaces, s.changedPlaces)
            ManualSyncStatus.Failed -> stringResource(R.string.sync_failed)
            else -> null
        }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Who the app's content and maps come from (decision 80), and its source code. */
private class Credit(val title: Int, val description: Int, val url: String)

private val credits = listOf(
    Credit(R.string.credit_saintgr, R.string.credit_saintgr_desc, "https://www.saint.gr"),
    Credit(R.string.credit_osm, R.string.credit_osm_desc, "https://www.openstreetmap.org/copyright"),
    Credit(R.string.credit_openfreemap, R.string.credit_openfreemap_desc, "https://openfreemap.org"),
    Credit(R.string.credit_openmaptiles, R.string.credit_openmaptiles_desc, "https://openmaptiles.org"),
    Credit(R.string.credit_maplibre, R.string.credit_maplibre_desc, "https://maplibre.org"),
    Credit(R.string.credit_namedays, R.string.credit_namedays_desc, "https://github.com/alexstyl/Greek-namedays"),
    Credit(R.string.credit_source, R.string.credit_source_desc, "https://github.com/" + BuildConfig.UPDATE_REPO),
)

@Composable
private fun AboutSection() {
    val context = LocalContext.current
    ListItem(
        colors = transparentListItem(),
        supportingContent = { Text(stringResource(R.string.about_sources)) },
    ) { Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME)) }
    credits.forEach { credit ->
        ListItem(
            onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(credit.url))) },
            colors = transparentListItem(),
            supportingContent = { Text(stringResource(credit.description)) },
        ) { Text(stringResource(credit.title)) }
    }
}

@Composable
private fun NotificationsOffRow(onEnable: () -> Unit) {
    ListItem(
        colors = transparentListItem(),
        supportingContent = { Text(stringResource(R.string.app_update_notifications_off)) },
        trailingContent = { TextButton(onClick = onEnable) { Text(stringResource(R.string.app_update_notifications_enable)) } },
    ) { Text(stringResource(R.string.app_update_notifications)) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Installed version, a manual check, and its result; a newer release opens in the browser. */
@Composable
private fun AppUpdateStatusRow(status: AppUpdateStatus, onCheck: () -> Unit) {
    val context = LocalContext.current
    ListItem(
        colors = transparentListItem(),
        supportingContent = {
            Text(
                when (status) {
                    AppUpdateStatus.Idle, AppUpdateStatus.Running -> stringResource(R.string.app_update_installed, BuildConfig.VERSION_NAME)
                    AppUpdateStatus.UpToDate -> stringResource(R.string.app_update_latest, BuildConfig.VERSION_NAME)
                    is AppUpdateStatus.Available -> stringResource(R.string.app_update_available, status.update.version, BuildConfig.VERSION_NAME)
                    AppUpdateStatus.Failed -> stringResource(R.string.app_update_failed)
                },
            )
        },
    ) { Text(stringResource(R.string.settings_app_version)) }
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val running = status == AppUpdateStatus.Running
        Button(onClick = onCheck, enabled = !running) {
            if (running) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
            } else {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.settings_app_update_check))
        }
        if (status is AppUpdateStatus.Available) {
            TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(status.update.pageUrl))) }) {
                Text(stringResource(R.string.app_update_open))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationTimeDialog(
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = is24Hour)
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, tonalElevation = 6.dp) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.settings_notification_time),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                )
                TimePicker(state = pickerState)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
                    TextButton(onClick = { onConfirm(pickerState.hour, pickerState.minute) }) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            }
        }
    }
}

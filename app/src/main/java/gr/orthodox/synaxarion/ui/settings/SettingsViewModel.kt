package gr.orthodox.synaxarion.ui.settings

import gr.orthodox.synaxarion.data.update.AppUpdateWorker
import gr.orthodox.synaxarion.data.update.AppUpdateScheduler
import gr.orthodox.synaxarion.data.update.AppUpdate
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.places.PlacesRepository
import gr.orthodox.synaxarion.data.prefs.AppSettings
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.data.prefs.ThemeMode
import gr.orthodox.synaxarion.data.sync.SyncScheduler
import gr.orthodox.synaxarion.data.sync.SyncWorker
import gr.orthodox.synaxarion.notification.DailyNotificationScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import gr.orthodox.synaxarion.ui.places.PlacesEditorHooks
import javax.inject.Inject

sealed interface ManualSyncStatus {
    data object Idle : ManualSyncStatus
    data object Running : ManualSyncStatus
    data class Done(val changedPlaces: Int) : ManualSyncStatus
    data object Failed : ManualSyncStatus
}

/** Result of the last manual release check (decision 76). */
sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object Running : AppUpdateStatus
    data object UpToDate : AppUpdateStatus
    data class Available(val update: AppUpdate) : AppUpdateStatus
    data object Failed : AppUpdateStatus
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val entryCount: Int = 0,
    /** Saints with published places and when they were last downloaded (decision 82). */
    val placesCount: Int = 0,
    val placesUpdatedAt: Long? = null,
    val manualSync: ManualSyncStatus = ManualSyncStatus.Idle,
    val appUpdate: AppUpdateStatus = AppUpdateStatus.Idle,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val notificationScheduler: DailyNotificationScheduler,
    private val syncScheduler: SyncScheduler,
    private val appUpdateScheduler: AppUpdateScheduler,
    repository: SynaxarionRepository,
    places: PlacesRepository,
    /** Debug builds add the places editor's settings (decision 34). */
    val editorHooks: PlacesEditorHooks,
) : ViewModel() {

    private val placesInfo = combine(places.publishedCount, settingsRepository.placesUpdatedAt, ::Pair)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        repository.observeCount(),
        placesInfo,
        syncScheduler.observeManualSync(),
        appUpdateScheduler.observeManualCheck(),
    ) { settings, count, (placesCount, placesUpdatedAt), work, updateWork ->
        SettingsUiState(settings, count, placesCount, placesUpdatedAt, work.toStatus(), updateWork.toUpdateStatus())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }

    /** Call with true only after the notification permission is granted (Android 13+). */
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setNotificationsEnabled(enabled)
        val current = settingsRepository.currentSettings()
        if (enabled) {
            notificationScheduler.schedule(current.notificationHour, current.notificationMinute)
        } else {
            notificationScheduler.cancel()
        }
    }

    fun setNotificationTime(hour: Int, minute: Int) = viewModelScope.launch {
        settingsRepository.setNotificationTime(hour, minute)
        if (settingsRepository.currentSettings().notificationsEnabled) {
            notificationScheduler.schedule(hour, minute)
        }
    }

    fun checkForUpdates() = syncScheduler.syncNow()

    fun checkForAppUpdate() = appUpdateScheduler.checkNow()

    fun setAppUpdateChecks(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setAppUpdateChecks(enabled)
        appUpdateScheduler.setWeekly(enabled)
    }

    fun exactAlarmsAllowed(): Boolean = notificationScheduler.canScheduleExact()

    private fun WorkInfo?.toStatus(): ManualSyncStatus = when (this?.state) {
        null, WorkInfo.State.CANCELLED -> ManualSyncStatus.Idle
        WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> ManualSyncStatus.Running
        WorkInfo.State.SUCCEEDED -> ManualSyncStatus.Done(outputData.getInt(SyncWorker.KEY_CHANGED_PLACES, 0))
        WorkInfo.State.FAILED -> ManualSyncStatus.Failed
    }

    private fun WorkInfo?.toUpdateStatus(): AppUpdateStatus = when (this?.state) {
        null, WorkInfo.State.CANCELLED -> AppUpdateStatus.Idle
        WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> AppUpdateStatus.Running
        WorkInfo.State.SUCCEEDED -> {
            val version = outputData.getString(AppUpdateWorker.KEY_VERSION)
            val url = outputData.getString(AppUpdateWorker.KEY_URL)
            if (version != null && url != null) AppUpdateStatus.Available(AppUpdate(version, url)) else AppUpdateStatus.UpToDate
        }
        WorkInfo.State.FAILED -> AppUpdateStatus.Failed
    }
}

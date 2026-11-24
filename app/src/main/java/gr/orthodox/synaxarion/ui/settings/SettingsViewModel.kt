package gr.orthodox.synaxarion.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.prefs.AppSettings
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.data.prefs.SyncState
import gr.orthodox.synaxarion.data.prefs.ThemeMode
import gr.orthodox.synaxarion.data.sync.SyncScheduler
import gr.orthodox.synaxarion.data.sync.SyncWorker
import gr.orthodox.synaxarion.notification.DailyNotificationScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ManualSyncStatus {
    data object Idle : ManualSyncStatus
    data object Running : ManualSyncStatus
    data class Done(val newEntries: Int) : ManualSyncStatus
    data object Failed : ManualSyncStatus
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val sync: SyncState = SyncState(),
    val entryCount: Int = 0,
    val manualSync: ManualSyncStatus = ManualSyncStatus.Idle,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val notificationScheduler: DailyNotificationScheduler,
    private val syncScheduler: SyncScheduler,
    repository: SynaxarionRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        settingsRepository.syncState,
        repository.observeCount(),
        syncScheduler.observeManualSync(),
    ) { settings, sync, count, work ->
        SettingsUiState(settings, sync, count, work.toStatus())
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

    fun exactAlarmsAllowed(): Boolean = notificationScheduler.canScheduleExact()

    private fun WorkInfo?.toStatus(): ManualSyncStatus = when (this?.state) {
        null, WorkInfo.State.CANCELLED -> ManualSyncStatus.Idle
        WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> ManualSyncStatus.Running
        WorkInfo.State.SUCCEEDED -> ManualSyncStatus.Done(outputData.getInt(SyncWorker.KEY_NEW_ENTRIES, 0))
        WorkInfo.State.FAILED -> ManualSyncStatus.Failed
    }
}

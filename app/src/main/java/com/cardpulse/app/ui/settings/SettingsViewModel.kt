package com.cardpulse.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cardpulse.app.core.datastore.ThemeMode
import com.cardpulse.app.core.datastore.UserPreferences
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.core.security.BackupCrypto
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import com.cardpulse.app.data.local.entity.LocationCategory
import com.cardpulse.app.data.repository.BackupRepository
import com.cardpulse.app.data.repository.CardRepository
import com.cardpulse.app.reminder.AlarmScheduler
import com.cardpulse.app.reminder.SystemCalendarSyncManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SettingsUiState(
    val prefs: UserPreferences = UserPreferences(),
    val locations: List<CarrierLocationEntity> = emptyList(),
    val archivedCards: List<CardEntity> = emptyList()
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefsRepo: UserPreferencesRepository,
    private val cardRepository: CardRepository,
    private val backupRepository: BackupRepository,
    private val alarmScheduler: AlarmScheduler,
    private val calendarSyncManager: SystemCalendarSyncManager
) : ViewModel() {

    private val _toastEvents = MutableSharedFlow<String>()
    val toastEvents = _toastEvents.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        prefsRepo.preferencesFlow,
        cardRepository.observeLocations(),
        cardRepository.observeArchivedCards()
    ) { prefs, locations, archived ->
        SettingsUiState(prefs = prefs, locations = locations, archivedCards = archived)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateDynamicColor(enabled) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.updateThemeMode(mode) }
    fun setAmoledBlack(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateAmoledPureBlack(enabled) }
    fun setAppBiometricLock(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateAppBiometricLock(enabled) }
    fun setScreenshotProtection(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateScreenshotProtection(enabled) }
    fun setMaskIdentifiers(enabled: Boolean) = viewModelScope.launch { prefsRepo.updateMaskIdentifiers(enabled) }

    fun setReminderTime(hour: Int, minute: Int) = viewModelScope.launch {
        prefsRepo.updateReminderTime(hour, minute)
        alarmScheduler.scheduleDailyExactAlarm(hour, minute)
        _toastEvents.emit("已更新每日提醒时间为 %02d:%02d".format(hour, minute))
    }

    fun setCalendarSync(enabled: Boolean, maskTitles: Boolean = true) = viewModelScope.launch {
        prefsRepo.updateCalendarSync(enabled, maskTitles)
        if (enabled) syncCalendarNow(maskTitles)
    }

    fun syncCalendarNow(maskTitles: Boolean = uiState.value.prefs.maskCalendarTitles) = viewModelScope.launch {
        val res = calendarSyncManager.syncAllActiveCards(maskTitles)
        res.onSuccess { count ->
            val modeLabel = if (maskTitles) "脱敏模式" else "原名模式"
            _toastEvents.emit("已按「$modeLabel」同步 $count 张卡片红线至系统日历")
        }.onFailure { err ->
            _toastEvents.emit("同步失败：${err.message}")
        }
    }

    fun setNotificationSniff(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.updateNotificationSniff(enabled)
    }

    fun addLocation(name: String, requiresSwap: Boolean) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        cardRepository.saveLocation(
            CarrierLocationEntity(
                name = name.trim(),
                category = if (requiresSwap) LocationCategory.DRAWER_BINDER else LocationCategory.THIS_PHONE_SIM,
                requiresSwapAction = requiresSwap
            )
        )
    }

    fun deleteLocation(loc: CarrierLocationEntity) = viewModelScope.launch {
        cardRepository.deleteLocation(loc)
    }

    fun saveExchangeRates(rates: Map<String, Double>) = viewModelScope.launch {
        prefsRepo.updateExchangeRates(rates)
        _toastEvents.emit("已更新本地参考汇率")
    }

    fun restoreArchivedCard(cardId: Long) = viewModelScope.launch {
        cardRepository.setArchived(cardId, false)
        _toastEvents.emit("已从回收站恢复卡片")
    }

    fun exportBackup(uri: Uri, password: String) = viewModelScope.launch {
        runCatching {
            val bytes = backupRepository.exportEncrypted(password)
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("无法写入目标文件")
            }
        }.onSuccess {
            _toastEvents.emit("AES-256 加密备份导出成功 (.cpbak)")
        }.onFailure { err ->
            _toastEvents.emit("导出失败：${err.message}")
        }
    }

    fun importBackup(uri: Uri, password: String) = viewModelScope.launch {
        runCatching {
            val bytes = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BackupCrypto.readBoundedBytes(stream)
                } ?: error("无法读取备份文件")
            }
            backupRepository.importEncrypted(bytes, password)
        }.onSuccess { count ->
            _toastEvents.emit("加密备份恢复成功，共还原 $count 张卡片")
        }.onFailure { err ->
            _toastEvents.emit("恢复失败（请检查文件与口令）：${err.message}")
        }
    }
}

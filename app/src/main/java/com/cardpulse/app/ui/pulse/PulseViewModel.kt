package com.cardpulse.app.ui.pulse

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cardpulse.app.core.datastore.UserPreferences
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.core.security.KeystoreManager
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.SniffSuggestionEntity
import com.cardpulse.app.data.repository.CardRepository
import com.cardpulse.app.domain.model.BatchGroup
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.CheckInResult
import com.cardpulse.app.domain.model.PulseHealthStatus
import com.cardpulse.app.domain.model.VaultSecret
import com.cardpulse.app.domain.usecase.BatchAlignmentUseCase
import com.cardpulse.app.domain.usecase.CardStateMapper
import com.cardpulse.app.reminder.SystemCalendarSyncManager
import com.cardpulse.app.widget.PulseGlanceWidget
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SniffUiItem(
    val suggestion: SniffSuggestionEntity,
    val cardState: CardComputedState
)

data class PulseUiState(
    val allStates: List<CardComputedState> = emptyList(),
    val urgentCount: Int = 0,
    val batchableCount: Int = 0,
    val safeCount: Int = 0,
    val batchGroups: List<BatchGroup> = emptyList(),
    val pendingSniffs: List<SniffUiItem> = emptyList(),
    val prefs: UserPreferences = UserPreferences()
)

@HiltViewModel
class PulseViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: CardRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val calendarSyncManager: SystemCalendarSyncManager,
    private val keystoreManager: KeystoreManager
) : ViewModel() {

    private val _checkInEvents = MutableSharedFlow<CheckInResult>()
    val checkInEvents = _checkInEvents.asSharedFlow()

    val uiState: StateFlow<PulseUiState> = combine(
        repository.observeActiveCards(),
        repository.observeLocations(),
        repository.observePendingSniffs(),
        prefsRepo.preferencesFlow
    ) { cards, locations, sniffs, prefs ->
        val mapped = CardStateMapper.mapAll(cards, locations, prefs)
        val stateById = mapped.associateBy { it.card.id }
        val sniffItems = sniffs.mapNotNull { s ->
            stateById[s.cardId]?.let { SniffUiItem(s, it) }
        }
        val urgent = mapped.count {
            it.healthStatus == PulseHealthStatus.URGENT ||
                it.healthStatus == PulseHealthStatus.GRACE_RESCUE ||
                it.healthStatus == PulseHealthStatus.EXPIRED
        }
        val batchable = mapped.count { it.healthStatus == PulseHealthStatus.BATCHABLE }
        val safe = mapped.count { it.healthStatus == PulseHealthStatus.SAFE }

        PulseUiState(
            allStates = mapped,
            urgentCount = urgent,
            batchableCount = batchable,
            safeCount = safe,
            batchGroups = BatchAlignmentUseCase.findBatchGroups(mapped, batchWindowDays = prefs.batchWindowDays),
            pendingSniffs = sniffItems,
            prefs = prefs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PulseUiState())

    fun decryptVault(stored: String): VaultSecret = keystoreManager.decryptVaultSecret(stored)

    fun performCheckIn(
        cardId: Long,
        actionType: ActionType,
        customAmount: Double? = null,
        note: String = "",
        alsoBuddy: Boolean = false
    ) {
        viewModelScope.launch {
            val res = repository.performCheckIn(
                cardId = cardId,
                actionType = actionType,
                customAmount = customAmount,
                note = note,
                alsoCheckInBuddy = alsoBuddy
            )
            if (res != null) {
                _checkInEvents.emit(res)
                refreshSideEffects()
            }
        }
    }

    fun batchAlignCheckIn(cards: List<CardComputedState>) {
        viewModelScope.launch {
            var lastRes: CheckInResult? = null
            cards.forEach { st ->
                val action = if (st.card.cardType == CardType.SIM_CARD) ActionType.SMS_OUT else ActionType.TRANSFER_OUT
                lastRes = repository.performCheckIn(
                    cardId = st.card.id,
                    actionType = action,
                    note = "集中换卡凑单对齐打卡"
                )
            }
            lastRes?.let {
                _checkInEvents.emit(
                    it.copy(message = "已批量对齐 ${cards.size} 张卡片保活周期")
                )
                refreshSideEffects()
            }
        }
    }

    fun undoCheckIn(logId: Long) {
        viewModelScope.launch {
            repository.undoCheckIn(logId)
            refreshSideEffects()
        }
    }

    fun acceptSniff(item: SniffUiItem) {
        viewModelScope.launch {
            val action = if (item.cardState.card.cardType == CardType.SIM_CARD) ActionType.SMS_OUT else ActionType.TRANSFER_OUT
            val res = repository.performCheckIn(
                cardId = item.cardState.card.id,
                actionType = action,
                note = "本地通知嗅探命中「${item.suggestion.matchedKeyword}」"
            )
            repository.markSniffHandled(item.suggestion.id)
            if (res != null) {
                _checkInEvents.emit(res)
                refreshSideEffects()
            }
        }
    }

    fun dismissSniff(suggestionId: Long) {
        viewModelScope.launch {
            repository.markSniffHandled(suggestionId)
        }
    }

    private suspend fun refreshSideEffects() {
        runCatching { PulseGlanceWidget().updateAll(context) }
        if (uiState.value.prefs.calendarSyncEnabled && calendarSyncManager.hasCalendarPermission()) {
            calendarSyncManager.syncAllActiveCards(uiState.value.prefs.maskCalendarTitles)
        }
    }
}

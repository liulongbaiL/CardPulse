package com.cardpulse.app.ui.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cardpulse.app.core.datastore.UserPreferences
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.core.security.KeystoreManager
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import com.cardpulse.app.data.local.entity.KeepAliveLogEntity
import com.cardpulse.app.data.repository.CardRepository
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.CheckInResult
import com.cardpulse.app.domain.model.VaultSecret
import com.cardpulse.app.domain.usecase.CardStateMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WalletUiState(
    val cards: List<CardComputedState> = emptyList(),
    val locations: List<CarrierLocationEntity> = emptyList(),
    val prefs: UserPreferences = UserPreferences()
)

@HiltViewModel
class WalletViewModel @Inject constructor(
    private val repository: CardRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val keystoreManager: KeystoreManager
) : ViewModel() {

    private val _checkInEvents = MutableSharedFlow<CheckInResult>()
    val checkInEvents = _checkInEvents.asSharedFlow()

    val uiState: StateFlow<WalletUiState> = combine(
        repository.observeActiveCards(),
        repository.observeLocations(),
        prefsRepo.preferencesFlow
    ) { cards, locations, prefs ->
        WalletUiState(
            cards = CardStateMapper.mapAll(cards, locations, prefs),
            locations = locations,
            prefs = prefs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WalletUiState())

    fun observeLogsForCard(cardId: Long): Flow<List<KeepAliveLogEntity>> =
        repository.observeLogsForCard(cardId)

    suspend fun getCardById(cardId: Long): CardEntity? = repository.getCardById(cardId)

    fun encryptVault(secret: VaultSecret): String = keystoreManager.encryptVaultSecret(secret)
    fun ensureVaultEncrypted(rawOrEncrypted: String): String = keystoreManager.encryptVaultRawJson(rawOrEncrypted)
    fun decryptVault(stored: String): VaultSecret = keystoreManager.decryptVaultSecret(stored)

    fun saveCard(card: CardEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveCard(card)
            onSaved(id)
        }
    }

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
            }
        }
    }

    fun undoCheckIn(logId: Long) {
        viewModelScope.launch {
            repository.undoCheckIn(logId)
        }
    }

    fun archiveCard(cardId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.setArchived(cardId, true)
            onDone()
        }
    }

    fun deleteCard(card: CardEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCard(card)
            onDone()
        }
    }
}

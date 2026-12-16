package com.cardpulse.app.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.data.repository.CardRepository
import com.cardpulse.app.domain.model.SimDependencyNode
import com.cardpulse.app.domain.model.TcoSummary
import com.cardpulse.app.domain.usecase.CardStateMapper
import com.cardpulse.app.domain.usecase.DependencyAnalyzer
import com.cardpulse.app.domain.usecase.TcoCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class InsightsUiState(
    val tco: TcoSummary = TcoSummary(0.0, 0.0, emptyMap(), emptyList(), emptyList()),
    val dependencyTree: List<SimDependencyNode> = emptyList()
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    repository: CardRepository,
    prefsRepo: UserPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<InsightsUiState> = combine(
        repository.observeActiveCards(),
        repository.observeLocations(),
        prefsRepo.preferencesFlow
    ) { cards, locations, prefs ->
        val mapped = CardStateMapper.mapAll(cards, locations, prefs)
        InsightsUiState(
            tco = TcoCalculator.calculate(mapped, prefs.exchangeRatesToCny),
            dependencyTree = DependencyAnalyzer.buildDependencyTree(mapped, cards)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightsUiState())
}

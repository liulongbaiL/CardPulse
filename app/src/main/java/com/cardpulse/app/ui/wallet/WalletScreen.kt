package com.cardpulse.app.ui.wallet

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cardpulse.app.core.util.IntentLauncher
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.ui.components.CheckInBottomSheet
import com.cardpulse.app.ui.components.SmsGuardBottomSheet
import com.cardpulse.app.ui.components.WalletPassCard

private enum class WalletViewFilter(val label: String) {
    ALL("全部卡片"),
    BANK("银行卡"),
    SIM("电话卡"),
    BY_LOCATION("按物理位置分组")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    onOpenCardDetail: (Long) -> Unit,
    onCreateFromTemplate: (String) -> Unit,
    onCreateBlank: (CardType) -> Unit,
    viewModel: WalletViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(WalletViewFilter.ALL) }
    var showTemplatePicker by remember { mutableStateOf(false) }
    var checkInTarget by remember { mutableStateOf<CardComputedState?>(null) }
    var smsGuardTarget by remember { mutableStateOf<CardComputedState?>(null) }

    LaunchedEffect(Unit) {
        viewModel.checkInEvents.collect { res ->
            val action = snackbarHostState.showSnackbar(
                message = "${res.primaryCardTitle}：${res.message}",
                actionLabel = "撤销",
                duration = SnackbarDuration.Long
            )
            if (action == SnackbarResult.ActionPerformed) {
                viewModel.undoCheckIn(res.primaryLogId)
            }
        }
    }

    val filteredCards = remember(uiState.cards, searchQuery, filter) {
        uiState.cards.filter { st ->
            val matchType = when (filter) {
                WalletViewFilter.BANK -> st.card.cardType == CardType.BANK_CARD
                WalletViewFilter.SIM -> st.card.cardType == CardType.SIM_CARD
                else -> true
            }
            val matchQuery = searchQuery.isBlank() ||
                st.card.title.contains(searchQuery, ignoreCase = true) ||
                st.card.institutionOrCarrier.contains(searchQuery, ignoreCase = true) ||
                st.card.identifier.contains(searchQuery, ignoreCase = true) ||
                (st.location?.name?.contains(searchQuery, ignoreCase = true) == true)
            matchType && matchQuery
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("卡包 (${uiState.cards.size})") },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showTemplatePicker = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("添加卡片") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text("搜索卡名、尾号、号码或存放位置") },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    WalletViewFilter.entries.forEach { tab ->
                        FilterChip(
                            selected = filter == tab,
                            onClick = { filter = tab },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            if (filteredCards.isEmpty()) {
                item {
                    Column(modifier = Modifier.padding(vertical = 40.dp)) {
                        Text(
                            "还没有录入卡片",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "点击右下角「添加卡片」，从 26 套跨境银行与 PAYG 电话卡模板一键创建。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (filter == WalletViewFilter.BY_LOCATION) {
                val grouped = filteredCards.groupBy { it.location?.name ?: "未指定物理位置" }
                grouped.forEach { (locName, cardsInLoc) ->
                    item(key = "loc_header_$locName") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Icon(Icons.Outlined.Inventory2, null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "$locName (${cardsInLoc.size} 张)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    items(cardsInLoc, key = { it.card.id }) { state ->
                        WalletPassCard(
                            state = state,
                            maskIdentifier = uiState.prefs.maskIdentifiersInList,
                            onCardClick = { onOpenCardDetail(state.card.id) },
                            onQuickActionClick = {
                                if (state.card.cardType == CardType.BANK_CARD) {
                                    IntentLauncher.launchBankAppWithOptionalFpsCopy(
                                        context = context,
                                        card = state.card,
                                        buddyCard = state.buddyCard,
                                        decryptVault = viewModel::decryptVault
                                    )
                                } else {
                                    smsGuardTarget = state
                                }
                            },
                            onCheckInClick = { checkInTarget = state },
                            onUssdClick = { IntentLauncher.launchUssdDialer(context, state.card.ussdCode) }
                        )
                    }
                }
            } else {
                items(filteredCards, key = { it.card.id }) { state ->
                    WalletPassCard(
                        state = state,
                        maskIdentifier = uiState.prefs.maskIdentifiersInList,
                        onCardClick = { onOpenCardDetail(state.card.id) },
                        onQuickActionClick = {
                            if (state.card.cardType == CardType.BANK_CARD) {
                                IntentLauncher.launchBankAppWithOptionalFpsCopy(
                                    context = context,
                                    card = state.card,
                                    buddyCard = state.buddyCard,
                                    decryptVault = viewModel::decryptVault
                                )
                            } else {
                                smsGuardTarget = state
                            }
                        },
                        onCheckInClick = { checkInTarget = state },
                        onUssdClick = { IntentLauncher.launchUssdDialer(context, state.card.ussdCode) }
                    )
                }
            }
        }
    }

    if (showTemplatePicker) {
        TemplatePickerBottomSheet(
            onDismiss = { showTemplatePicker = false },
            onSelectTemplate = { tpl ->
                showTemplatePicker = false
                onCreateFromTemplate(tpl.id)
            },
            onCreateBlank = { type ->
                showTemplatePicker = false
                onCreateBlank(type)
            }
        )
    }

    checkInTarget?.let { target ->
        CheckInBottomSheet(
            state = target,
            onDismiss = { checkInTarget = null },
            onConfirm = { actionType, amount, note, alsoBuddy ->
                viewModel.performCheckIn(
                    cardId = target.card.id,
                    actionType = actionType,
                    customAmount = amount,
                    note = note,
                    alsoBuddy = alsoBuddy
                )
                checkInTarget = null
            }
        )
    }

    smsGuardTarget?.let { target ->
        SmsGuardBottomSheet(
            state = target,
            decryptVault = viewModel::decryptVault,
            onDismiss = { smsGuardTarget = null },
            onDirectSmsSentAndCheckIn = {
                viewModel.performCheckIn(
                    cardId = target.card.id,
                    actionType = ActionType.SMS_OUT,
                    note = "本机指定卡槽直发保号短信"
                )
            },
            onOpenTopUpCheckIn = { checkInTarget = target }
        )
    }
}

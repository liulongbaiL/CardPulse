package com.cardpulse.app.ui.pulse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cardpulse.app.core.util.IntentLauncher
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.domain.model.BatchGroup
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.PulseHealthStatus
import com.cardpulse.app.ui.components.CheckInBottomSheet
import com.cardpulse.app.ui.components.SmsGuardBottomSheet
import com.cardpulse.app.ui.components.WalletPassCard
import com.cardpulse.app.ui.theme.LocalPulseSemanticColors
import com.cardpulse.app.ui.wallet.TemplatePickerBottomSheet

private enum class PulseStatusFilter { ALL, URGENT, BATCHABLE, SAFE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseScreen(
    onOpenCardDetail: (Long) -> Unit,
    onCreateFromTemplate: (String) -> Unit,
    onCreateBlank: (CardType) -> Unit,
    viewModel: PulseViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalPulseSemanticColors.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var statusFilter by remember { mutableStateOf(PulseStatusFilter.ALL) }
    var showTemplatePicker by remember { mutableStateOf(false) }
    var checkInTarget by remember { mutableStateOf<CardComputedState?>(null) }
    var smsGuardTarget by remember { mutableStateOf<CardComputedState?>(null) }
    var activeBatchDialog by remember { mutableStateOf<BatchGroup?>(null) }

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

    val visibleCards = remember(uiState.allStates, statusFilter) {
        when (statusFilter) {
            PulseStatusFilter.ALL -> uiState.allStates
            PulseStatusFilter.URGENT -> uiState.allStates.filter {
                it.healthStatus in listOf(PulseHealthStatus.URGENT, PulseHealthStatus.GRACE_RESCUE, PulseHealthStatus.EXPIRED)
            }
            PulseStatusFilter.BATCHABLE -> uiState.allStates.filter { it.healthStatus == PulseHealthStatus.BATCHABLE }
            PulseStatusFilter.SAFE -> uiState.allStates.filter { it.healthStatus == PulseHealthStatus.SAFE }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("卡脉") },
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
            // Summary traffic-light capsules
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SummaryCapsule(
                        title = "紧急红线",
                        count = uiState.urgentCount,
                        container = semantic.urgentContainer,
                        content = semantic.onUrgentContainer,
                        selected = statusFilter == PulseStatusFilter.URGENT,
                        onClick = {
                            statusFilter = if (statusFilter == PulseStatusFilter.URGENT) PulseStatusFilter.ALL else PulseStatusFilter.URGENT
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SummaryCapsule(
                        title = "30天凑单",
                        count = uiState.batchableCount,
                        container = semantic.warningContainer,
                        content = semantic.onWarningContainer,
                        selected = statusFilter == PulseStatusFilter.BATCHABLE,
                        onClick = {
                            statusFilter = if (statusFilter == PulseStatusFilter.BATCHABLE) PulseStatusFilter.ALL else PulseStatusFilter.BATCHABLE
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SummaryCapsule(
                        title = "健康运行",
                        count = uiState.safeCount,
                        container = semantic.safeContainer,
                        content = semantic.onSafeContainer,
                        selected = statusFilter == PulseStatusFilter.SAFE,
                        onClick = {
                            statusFilter = if (statusFilter == PulseStatusFilter.SAFE) PulseStatusFilter.ALL else PulseStatusFilter.SAFE
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Local notification sniff suggestions
            items(uiState.pendingSniffs, key = { "sniff_${it.suggestion.id}" }) { sniff ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.NotificationsActive, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "本地嗅探到【${sniff.cardState.card.title}】动账/扣费",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "命中关键词「${sniff.suggestion.matchedKeyword}」，是否一键顺延保活周期？",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { viewModel.dismissSniff(sniff.suggestion.id) }) {
                                Text("忽略")
                            }
                            Button(onClick = { viewModel.acceptSniff(sniff) }) {
                                Text("一键顺延")
                            }
                        }
                    }
                }
            }

            // Batch Day Alignment suggestion cards
            items(uiState.batchGroups, key = { "batch_${it.location.id}" }) { group ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = semantic.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AutoAwesome, null, tint = semantic.onWarningContainer)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "集中换卡凑单建议 · ${group.location.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.onWarningContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        val names = group.allCards.joinToString("、") { "${it.card.title}(剩${it.remainingDays}天)" }
                        Text(
                            text = "既然要拿出卡针/切换写卡器保活【${group.triggerCard.card.title}】，建议顺手将同位置的 $names 一次性保活对齐！",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onWarningContainer
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(onClick = { activeBatchDialog = group }) {
                            Text("批量保活对齐 (${group.allCards.size} 张)")
                        }
                    }
                }
            }

            // Timeline cards
            if (visibleCards.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text(
                                text = if (uiState.allStates.isEmpty()) "欢迎使用卡脉" else "该筛选状态下暂无卡片",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (uiState.allStates.isEmpty()) {
                                    "纯离线零联网加密管理你的港美银行卡与 PAYG 电话卡。点击右下角「添加卡片」从 26 套模板开始。"
                                } else {
                                    "点击上方状态胶囊可切换回全部卡片。"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(visibleCards, key = { it.card.id }) { state ->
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
                viewModel.performCheckIn(target.card.id, actionType, amount, note, alsoBuddy)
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
                viewModel.performCheckIn(target.card.id, ActionType.SMS_OUT, note = "本机指定卡槽直发保号短信")
            },
            onOpenTopUpCheckIn = { checkInTarget = target }
        )
    }

    activeBatchDialog?.let { group ->
        val checkedIds = remember(group) {
            mutableStateListOf<Long>().apply { addAll(group.allCards.map { it.card.id }) }
        }
        AlertDialog(
            onDismissRequest = { activeBatchDialog = null },
            title = { Text("批量对齐 · ${group.location.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("勾选今日已完成换卡/发信的卡片，一键统一顺延周期：", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    group.allCards.forEach { st ->
                        val isChecked = checkedIds.contains(st.card.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isChecked) checkedIds.remove(st.card.id) else checkedIds.add(st.card.id)
                                }
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = {
                                    if (it) checkedIds.add(st.card.id) else checkedIds.remove(st.card.id)
                                }
                            )
                            Text("${st.card.title}（原剩 ${st.remainingDays} 天）")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = checkedIds.isNotEmpty(),
                    onClick = {
                        val selected = group.allCards.filter { checkedIds.contains(it.card.id) }
                        viewModel.batchAlignCheckIn(selected)
                        activeBatchDialog = null
                    }
                ) {
                    Text("确认批量打卡")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeBatchDialog = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SummaryCapsule(
    title: String,
    count: Int,
    container: Color,
    content: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) content else container)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        val textColor = if (selected) container else content
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineMedium,
            color = textColor,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = textColor
        )
    }
}

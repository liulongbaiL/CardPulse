package com.cardpulse.app.ui.wallet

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cardpulse.app.core.security.BiometricHelper
import com.cardpulse.app.core.util.IntentLauncher
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.domain.model.VaultSecret
import com.cardpulse.app.ui.components.CheckInBottomSheet
import com.cardpulse.app.ui.components.PixelGroupedSection
import com.cardpulse.app.ui.components.SmsGuardBottomSheet
import com.cardpulse.app.ui.components.WalletPassCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(
    cardId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenOtherCard: (Long) -> Unit,
    viewModel: WalletViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val logs by viewModel.observeLogsForCard(cardId).collectAsStateWithLifecycle(initialValue = emptyList())
    val state = uiState.cards.find { it.card.id == cardId }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var vaultUnlocked by remember { mutableStateOf(false) }
    var showCheckIn by remember { mutableStateOf(false) }
    var showSmsGuard by remember { mutableStateOf(false) }
    var pendingDangerAction by remember { mutableStateOf<String?>(null) } // "ARCHIVE" or "DELETE"

    LaunchedEffect(Unit) {
        viewModel.checkInEvents.collect { res ->
            val action = snackbarHostState.showSnackbar(
                message = res.message,
                actionLabel = "撤销",
                duration = SnackbarDuration.Long
            )
            if (action == SnackbarResult.ActionPerformed) {
                viewModel.undoCheckIn(res.primaryLogId)
            }
        }
    }

    if (state == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("卡片详情") },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") } }
                )
            }
        ) { pad ->
            Text("卡片不存在或已归档", modifier = Modifier.padding(pad).padding(20.dp))
        }
        return
    }

    val card = state.card
    // Cryptographic & memory isolation: only decrypt vault into RAM after biometric authentication succeeds
    val vault = remember(card.vaultSecretJson, vaultUnlocked) {
        if (vaultUnlocked) viewModel.decryptVault(card.vaultSecretJson) else VaultSecret()
    }
    val boundBanks = remember(uiState.cards, card.id) {
        uiState.cards.filter { it.card.cardType == CardType.BANK_CARD && it.card.boundSimCardId == card.id }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(card.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回") }
                },
                actions = {
                    IconButton(onClick = { onEdit(card.id) }) { Icon(Icons.Outlined.Edit, "编辑") }
                    IconButton(onClick = { pendingDangerAction = "ARCHIVE" }) { Icon(Icons.Outlined.Archive, "归档") }
                    IconButton(onClick = { pendingDangerAction = "DELETE" }) { Icon(Icons.Outlined.DeleteOutline, "删除") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 32.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                WalletPassCard(
                    state = state,
                    maskIdentifier = false,
                    onCardClick = {},
                    onQuickActionClick = {
                        if (card.cardType == CardType.BANK_CARD) {
                            IntentLauncher.launchBankAppWithOptionalFpsCopy(
                                context = context,
                                card = card,
                                buddyCard = state.buddyCard,
                                alreadyUnlockedVault = vaultUnlocked,
                                decryptVault = viewModel::decryptVault
                            )
                        } else {
                            showSmsGuard = true
                        }
                    },
                    onCheckInClick = { showCheckIn = true },
                    onUssdClick = { IntentLauncher.launchUssdDialer(context, card.ussdCode) }
                )
            }

            // Rule & Tips group
            item {
                val infoItems = buildList<@Composable () -> Unit> {
                    add {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            headlineContent = { Text("保活规则与周期") },
                            supportingContent = {
                                Text(
                                    "${card.ruleModel.name} · 周期 ${card.cycleDays} 天 · 宽限抢救 ${card.graceDays} 天\n" +
                                        "上次有效动作：${LocalDate.ofEpochDay(card.lastActionEpochDay)}"
                                )
                            }
                        )
                    }
                    if (card.recommendedActionText.isNotBlank()) {
                        add {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("推荐保活姿势与避坑提醒") },
                                supportingContent = { Text(card.recommendedActionText) }
                            )
                        }
                    }
                    if (card.topUpGuide.isNotBlank()) {
                        add {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("充值渠道备忘") },
                                supportingContent = { Text(card.topUpGuide) }
                            )
                        }
                    }
                }
                PixelGroupedSection(title = "规则与锦囊", items = infoItems)
            }

            // Dependency links
            item {
                val depItems = buildList<@Composable () -> Unit> {
                    if (state.buddyCard != null) {
                        add {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text(if (card.cardType == CardType.BANK_CARD) "预设互转搭子银行" else "预设收信搭子号码") },
                                supportingContent = { Text(state.buddyCard.title) },
                                modifier = Modifier.clickable { onOpenOtherCard(state.buddyCard.id) }
                            )
                        }
                    }
                    if (card.cardType == CardType.BANK_CARD && state.boundSimCard != null) {
                        add {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("预留 OTP 验证码手机号") },
                                supportingContent = { Text("${state.boundSimCard.title} (${state.boundSimCard.identifier})") },
                                modifier = Modifier.clickable { onOpenOtherCard(state.boundSimCard.id) }
                            )
                        }
                    }
                    if (card.cardType == CardType.SIM_CARD) {
                        if (boundBanks.isNotEmpty()) {
                            boundBanks.forEach { bank ->
                                add {
                                    ListItem(
                                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        headlineContent = { Text("守护银行：${bank.card.title}") },
                                        supportingContent = { Text("尾号 ${bank.card.identifier.ifBlank { "未填" }} · 依赖本号码接收验证码") },
                                        modifier = Modifier.clickable { onOpenOtherCard(bank.card.id) }
                                    )
                                }
                            }
                        }
                        if (state.boundServices.isNotEmpty()) {
                            add {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    headlineContent = { Text("绑定的互联网服务") },
                                    supportingContent = { Text(state.boundServices.joinToString(" · ")) }
                                )
                            }
                        }
                    }
                }
                if (depItems.isNotEmpty()) {
                    PixelGroupedSection(title = "绑定与联动关系", items = depItems)
                }
            }

            // Biometric Vault
            item {
                val vaultItems = if (!vaultUnlocked) {
                    listOf<@Composable () -> Unit> {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            leadingContent = { Icon(Icons.Outlined.Fingerprint, null, tint = MaterialTheme.colorScheme.primary) },
                            headlineContent = { Text("点击指纹/面容解锁查看加密信息") },
                            supportingContent = { Text("包含 SIM PIN/PUK、ICCID、FPS 识别码与安全备忘") },
                            modifier = Modifier.clickable {
                                val act = context as? FragmentActivity
                                if (act != null) {
                                    BiometricHelper.authenticate(act, onSuccess = { vaultUnlocked = true })
                                }
                            }
                        )
                    }
                } else {
                    val entries = buildList {
                        if (vault.pin1.isNotBlank()) add("SIM PIN1" to vault.pin1)
                        if (vault.puk1.isNotBlank()) add("SIM PUK1" to vault.puk1)
                        if (vault.iccid.isNotBlank()) add("ICCID / EID" to vault.iccid)
                        if (vault.fpsId.isNotBlank()) add("FPS / 收款识别码" to vault.fpsId)
                        if (vault.secretNote.isNotBlank()) add("加密备忘" to vault.secretNote)
                    }
                    if (entries.isEmpty()) {
                        listOf<@Composable () -> Unit> {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("保险箱暂无记录") },
                                supportingContent = { Text("可点击右上角编辑补充 PIN/PUK 或 FPS 识别码") }
                            )
                        }
                    } else {
                        entries.map { (k, v) ->
                            @Composable {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    headlineContent = { Text(k) },
                                    supportingContent = { Text(v) },
                                    trailingContent = {
                                        IconButton(onClick = {
                                            IntentLauncher.copySensitiveToClipboard(context, k, v)
                                        }) {
                                            Icon(Icons.Outlined.ContentCopy, "复制")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                PixelGroupedSection(title = "硬件加密保险箱", items = vaultItems)
            }

            // Logs
            item {
                Text(
                    text = "保活与余额流水 (${logs.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp)
                )
            }
            if (logs.isEmpty()) {
                item {
                    Text(
                        "暂无打卡记录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    val timeText = remember(log.actionEpochMillis) {
                        Instant.ofEpochMilli(log.actionEpochMillis)
                            .atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                    }
                    PixelGroupedSection(
                        items = listOf {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = {
                                    val delta = if (log.amountDelta != 0.0) " (${if (log.amountDelta > 0) "+" else ""}${log.amountDelta} ${card.currency})" else ""
                                    Text("${log.actionType.name}$delta")
                                },
                                supportingContent = {
                                    Text("$timeText${if (log.note.isNotBlank()) " · ${log.note}" else ""}")
                                },
                                trailingContent = {
                                    IconButton(onClick = { viewModel.undoCheckIn(log.id) }) {
                                        Icon(Icons.AutoMirrored.Outlined.Undo, "撤销此条打卡")
                                    }
                                }
                            )
                        }
                    )
                }
            }
        }
    }

    if (showCheckIn) {
        CheckInBottomSheet(
            state = state,
            onDismiss = { showCheckIn = false },
            onConfirm = { actionType, amount, note, alsoBuddy ->
                viewModel.performCheckIn(card.id, actionType, amount, note, alsoBuddy)
                showCheckIn = false
            }
        )
    }

    if (showSmsGuard) {
        SmsGuardBottomSheet(
            state = state,
            decryptVault = viewModel::decryptVault,
            onDismiss = { showSmsGuard = false },
            onDirectSmsSentAndCheckIn = {
                viewModel.performCheckIn(card.id, ActionType.SMS_OUT, note = "本机卡槽直发短信")
            },
            onOpenTopUpCheckIn = { showCheckIn = true }
        )
    }

    // Abandonment Guard Dialog
    pendingDangerAction?.let { action ->
        val isDelete = action == "DELETE"
        val hasDependencies = card.cardType == CardType.SIM_CARD && (boundBanks.isNotEmpty() || state.boundServices.isNotEmpty())
        AlertDialog(
            onDismissRequest = { pendingDangerAction = null },
            title = {
                Text(
                    if (hasDependencies) "⚠️ 弃号高危警告！"
                    else if (isDelete) "确认永久删除卡片？" else "确认归档停用卡片？"
                )
            },
            text = {
                if (hasDependencies) {
                    val banksStr = boundBanks.joinToString("、") { it.card.title }
                    val svcStr = state.boundServices.joinToString("、")
                    Text(
                        buildString {
                            append("该手机号目前仍守护以下重要资产，弃号将导致无法接收 OTP 验证码！\n\n")
                            if (banksStr.isNotBlank()) append("• 绑定银行卡：$banksStr\n")
                            if (svcStr.isNotBlank()) append("• 绑定服务：$svcStr\n")
                            append("\n请确认您已在对应银行和平台变更预留手机号后再操作。")
                        }
                    )
                } else {
                    Text(if (isDelete) "删除后该卡及其历史流水将无法恢复。" else "归档后将不再发出保活提醒，可随时在设置页回收站恢复。")
                }
            },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        pendingDangerAction = null
                        if (isDelete) viewModel.deleteCard(card, onBack)
                        else viewModel.archiveCard(card.id, onBack)
                    }
                ) {
                    Text(if (hasDependencies) "我已更换预留号，继续" else if (isDelete) "确认删除" else "确认归档")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDangerAction = null }) { Text("取消") }
            }
        )
    }
}

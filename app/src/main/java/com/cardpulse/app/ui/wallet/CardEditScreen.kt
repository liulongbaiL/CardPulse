package com.cardpulse.app.ui.wallet

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cardpulse.app.core.security.BiometricHelper
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.data.local.entity.SmsSendMode
import com.cardpulse.app.data.local.entity.TopUpExtendMode
import com.cardpulse.app.data.preset.PresetTemplates
import com.cardpulse.app.domain.model.VaultSecret
import com.cardpulse.app.domain.usecase.CardRuleCalculator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditScreen(
    cardId: Long?,
    templateId: String?,
    blankType: CardType?,
    onBack: () -> Unit,
    viewModel: WalletViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val json = remember { Json { ignoreUnknownKeys = true } }
    val isEditingExisting = cardId != null && cardId > 0L

    var loaded by remember { mutableStateOf(false) }
    var editingEntity by remember { mutableStateOf<CardEntity?>(null) }
    // Security gate: editing an existing card keeps vault fields locked & un-decrypted until biometric auth
    var vaultEditUnlocked by remember(isEditingExisting) { mutableStateOf(!isEditingExisting) }

    var cardType by remember { mutableStateOf(blankType ?: CardType.BANK_CARD) }
    var title by remember { mutableStateOf("") }
    var institution by remember { mutableStateOf("") }
    var regionCode by remember { mutableStateOf("HK") }
    var currency by remember { mutableStateOf("HKD") }
    var identifier by remember { mutableStateOf("") }
    var subCategory by remember { mutableStateOf("") }
    var locationId by remember { mutableStateOf<Long?>(null) }
    var slotDetail by remember { mutableStateOf("") }

    var ruleModel by remember { mutableStateOf(RuleModel.ROLLING_WINDOW) }
    var cycleDaysText by remember { mutableStateOf("180") }
    var graceDaysText by remember { mutableStateOf("30") }
    var topUpExtendMode by remember { mutableStateOf(TopUpExtendMode.FROM_ACTION_DATE) }
    var quotaTargetText by remember { mutableStateOf("6") }
    var nextDueText by remember { mutableStateOf(today.plusDays(180).toString()) }
    var cardExpYm by remember { mutableStateOf("") }

    var balanceText by remember { mutableStateOf("0") }
    var singleCostText by remember { mutableStateOf("0") }
    var monthlyFeeText by remember { mutableStateOf("0") }
    var annualFeeText by remember { mutableStateOf("0") }
    var minTopUpText by remember { mutableStateOf("0") }
    var topUpGuide by remember { mutableStateOf("") }
    var actionGuide by remember { mutableStateOf("") }

    var buddyCardId by remember { mutableStateOf<Long?>(null) }
    var boundSimCardId by remember { mutableStateOf<Long?>(null) }
    var inboundCountsAsActive by remember { mutableStateOf(true) }
    var chargesOnIncomingSms by remember { mutableStateOf(false) }
    var smsSendMode by remember { mutableStateOf(SmsSendMode.SYSTEM_INTENT) }
    var smsRecipientOverride by remember { mutableStateOf("") }
    var smsTemplate by remember { mutableStateOf("KeepAlive {date}") }
    var ussdCode by remember { mutableStateOf("") }
    var targetAppPackage by remember { mutableStateOf("") }
    var sniffKeywords by remember { mutableStateOf("") }
    var boundServicesText by remember { mutableStateOf("") }

    // Vault fields
    var pin1 by remember { mutableStateOf("") }
    var puk1 by remember { mutableStateOf("") }
    var iccid by remember { mutableStateOf("") }
    var fpsId by remember { mutableStateOf("") }
    var secretNote by remember { mutableStateOf("") }

    LaunchedEffect(cardId, templateId, blankType) {
        if (loaded) return@LaunchedEffect
        val seed = when {
            cardId != null && cardId > 0L -> viewModel.getCardById(cardId)
            !templateId.isNullOrBlank() -> PresetTemplates.allTemplates.find { it.id == templateId }
                ?.toNewCardEntity(today.toEpochDay())
            else -> null
        }
        if (seed != null) {
            editingEntity = if (cardId != null && cardId > 0L) seed else null
            cardType = seed.cardType
            title = seed.title
            institution = seed.institutionOrCarrier
            regionCode = seed.regionCode
            currency = seed.currency
            identifier = seed.identifier
            subCategory = seed.subCategory
            locationId = seed.locationId
            slotDetail = seed.slotDetail
            ruleModel = seed.ruleModel
            cycleDaysText = seed.cycleDays.toString()
            graceDaysText = seed.graceDays.toString()
            topUpExtendMode = seed.topUpExtendMode
            quotaTargetText = seed.quotaTarget.toString()
            nextDueText = LocalDate.ofEpochDay(seed.nextDueEpochDay).toString()
            cardExpYm = seed.cardExpiryYearMonth.orEmpty()
            balanceText = seed.balanceOrThreshold.toString()
            singleCostText = seed.singleActionCost.toString()
            monthlyFeeText = seed.monthlyFixedFee.toString()
            annualFeeText = seed.annualFixedFee.toString()
            minTopUpText = seed.minTopUpAmount.toString()
            topUpGuide = seed.topUpGuide
            actionGuide = seed.recommendedActionText
            buddyCardId = seed.buddyCardId
            boundSimCardId = seed.boundSimCardId
            inboundCountsAsActive = seed.inboundCountsAsActive
            chargesOnIncomingSms = seed.chargesOnIncomingSms
            smsSendMode = seed.smsSendMode
            smsRecipientOverride = seed.smsRecipientOverride
            smsTemplate = seed.smsTemplate
            ussdCode = seed.ussdCode
            targetAppPackage = seed.targetAppPackage
            sniffKeywords = seed.sniffKeywords
            boundServicesText = CardRuleCalculator.parseBoundServices(seed.boundServicesJson).joinToString(", ")
            // Never auto-decrypt existing card's vaultSecretJson before biometric verification!
            if (!isEditingExisting) {
                val vault = viewModel.decryptVault(seed.vaultSecretJson)
                pin1 = vault.pin1
                puk1 = vault.puk1
                iccid = vault.iccid
                fpsId = vault.fpsId
                secretNote = vault.secretNote
            }
        }
        loaded = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editingEntity != null) "编辑卡片" else "新建卡片") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (title.isBlank()) return@IconButton
                            val cycle = cycleDaysText.toIntOrNull()?.coerceAtLeast(1) ?: 180
                            val parsedNextDue = runCatching { LocalDate.parse(nextDueText.trim()).toEpochDay() }
                                .getOrDefault(today.plusDays(cycle.toLong()).toEpochDay())
                            val encryptedVaultPayload = if (vaultEditUnlocked) {
                                viewModel.encryptVault(
                                    VaultSecret(
                                        pin1 = pin1.trim(),
                                        puk1 = puk1.trim(),
                                        iccid = iccid.trim(),
                                        fpsId = fpsId.trim(),
                                        secretNote = secretNote.trim()
                                    )
                                )
                            } else {
                                viewModel.ensureVaultEncrypted(editingEntity?.vaultSecretJson.orEmpty())
                            }
                            val servicesList = boundServicesText
                                .split(",", "，")
                                .map { it.trim() }
                                .filter { it.isNotBlank() }

                            val base = editingEntity
                            val entity = (base ?: CardEntity(
                                cardType = cardType,
                                title = title.trim(),
                                institutionOrCarrier = institution.trim().ifBlank { title.trim() },
                                lastActionEpochDay = today.toEpochDay(),
                                nextDueEpochDay = parsedNextDue
                            )).copy(
                                cardType = cardType,
                                title = title.trim(),
                                institutionOrCarrier = institution.trim().ifBlank { title.trim() },
                                regionCode = regionCode.trim().uppercase().ifBlank { "HK" },
                                currency = currency.trim().uppercase().ifBlank { "HKD" },
                                identifier = identifier.trim(),
                                subCategory = subCategory.trim(),
                                locationId = locationId,
                                slotDetail = slotDetail.trim(),
                                ruleModel = ruleModel,
                                cycleDays = cycle,
                                topUpExtendMode = topUpExtendMode,
                                quotaTarget = quotaTargetText.toIntOrNull()?.coerceAtLeast(1) ?: 6,
                                graceDays = graceDaysText.toIntOrNull()?.coerceAtLeast(0) ?: 30,
                                nextDueEpochDay = parsedNextDue,
                                cardExpiryYearMonth = cardExpYm.trim().ifBlank { null },
                                balanceOrThreshold = balanceText.toDoubleOrNull() ?: 0.0,
                                singleActionCost = singleCostText.toDoubleOrNull() ?: 0.0,
                                monthlyFixedFee = monthlyFeeText.toDoubleOrNull() ?: 0.0,
                                annualFixedFee = annualFeeText.toDoubleOrNull() ?: 0.0,
                                minTopUpAmount = minTopUpText.toDoubleOrNull() ?: 0.0,
                                topUpGuide = topUpGuide.trim(),
                                recommendedActionText = actionGuide.trim(),
                                buddyCardId = buddyCardId,
                                boundSimCardId = if (cardType == CardType.BANK_CARD) boundSimCardId else null,
                                inboundCountsAsActive = inboundCountsAsActive,
                                chargesOnIncomingSms = chargesOnIncomingSms,
                                smsSendMode = smsSendMode,
                                smsRecipientOverride = smsRecipientOverride.trim(),
                                smsTemplate = smsTemplate.ifBlank { "KeepAlive {date}" },
                                ussdCode = ussdCode.trim(),
                                targetAppPackage = targetAppPackage.trim(),
                                sniffKeywords = sniffKeywords.trim(),
                                boundServicesJson = json.encodeToString(servicesList),
                                vaultSecretJson = encryptedVaultPayload
                            )
                            viewModel.saveCard(entity) { onBack() }
                        }
                    ) {
                        Icon(Icons.Outlined.Check, "保存")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Card type chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cardType == CardType.BANK_CARD,
                    onClick = { cardType = CardType.BANK_CARD },
                    label = { Text("银行卡 / 券商") }
                )
                FilterChip(
                    selected = cardType == CardType.SIM_CARD,
                    onClick = { cardType = CardType.SIM_CARD },
                    label = { Text("PAYG 电话卡 / eSIM") }
                )
            }

            SectionHeader("基本信息（脱敏记录）")
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("卡片名称 *（如 汇丰香港 One / giffgaff）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = regionCode,
                    onValueChange = { regionCode = it },
                    label = { Text("地区 (HK/UK/US)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text("币种 (HKD/GBP)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                label = { Text(if (cardType == CardType.BANK_CARD) "银行卡尾号（仅填后 4 位）" else "手机号（带国际区号如 +44...）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Physical location dropdown
            SectionHeader("物理载体与存放位置")
            var locExpanded by remember { mutableStateOf(false) }
            val currentLocName = uiState.locations.find { it.id == locationId }?.name ?: "未指定位置"
            ExposedDropdownMenuBox(expanded = locExpanded, onExpandedChange = { locExpanded = it }) {
                OutlinedTextField(
                    value = currentLocName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("存放载体 / 卡槽") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = locExpanded, onDismissRequest = { locExpanded = false }) {
                    DropdownMenuItem(text = { Text("未指定位置") }, onClick = { locationId = null; locExpanded = false })
                    uiState.locations.forEach { loc ->
                        DropdownMenuItem(
                            text = { Text(if (loc.requiresSwapAction) "${loc.name}（需换卡/切Profile）" else loc.name) },
                            onClick = { locationId = loc.id; locExpanded = false }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = slotDetail,
                onValueChange = { slotDetail = it },
                label = { Text("具体槽位/卡册格位（如 ESTK Profile #3、卡册第2页）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Rule model section
            SectionHeader("保活规则引擎")
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                listOf(
                    RuleModel.ROLLING_WINDOW to "滚动窗口",
                    RuleModel.TOPUP_EXPIRY to "充值硬有效期",
                    RuleModel.PERIOD_QUOTA to "周期达标次数",
                    RuleModel.STATIC_MILESTONE to "静态到期日"
                ).forEach { (model, label) ->
                    FilterChip(
                        selected = ruleModel == model,
                        onClick = { ruleModel = model },
                        label = { Text(label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cycleDaysText,
                    onValueChange = { cycleDaysText = it },
                    label = { Text("周期天数") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = graceDaysText,
                    onValueChange = { graceDaysText = it },
                    label = { Text("宽限抢救天数") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = nextDueText,
                onValueChange = { nextDueText = it },
                label = { Text("下次到期红线 (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (ruleModel == RuleModel.PERIOD_QUOTA) {
                OutlinedTextField(
                    value = quotaTargetText,
                    onValueChange = { quotaTargetText = it },
                    label = { Text("周期达标次数（如年刷 6 次）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Type-specific section
            if (cardType == CardType.SIM_CARD) {
                SectionHeader("PAYG 余额、资费与短信配置")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it },
                        label = { Text("估算余额 ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = singleCostText,
                        onValueChange = { singleCostText = it },
                        label = { Text("单次保活成本") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthlyFeeText,
                        onValueChange = { monthlyFeeText = it },
                        label = { Text("固定月租") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minTopUpText,
                        onValueChange = { minTopUpText = it },
                        label = { Text("最低充值额") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = ussdCode,
                    onValueChange = { ussdCode = it },
                    label = { Text("USSD 查余额代码（如 *100#）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = topUpGuide,
                    onValueChange = { topUpGuide = it },
                    label = { Text("充值渠道备忘") },
                    modifier = Modifier.fillMaxWidth()
                )

                // SMS send mode
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = smsSendMode == SmsSendMode.SYSTEM_INTENT,
                        onClick = { smsSendMode = SmsSendMode.SYSTEM_INTENT },
                        label = { Text("跳转系统短信（零权限推荐）") }
                    )
                    FilterChip(
                        selected = smsSendMode == SmsSendMode.DIRECT_SUBSCRIPTION,
                        onClick = { smsSendMode = SmsSendMode.DIRECT_SUBSCRIPTION },
                        label = { Text("本机卡槽直发") }
                    )
                }

                // SMS buddy picker
                val otherSims = uiState.cards.filter { it.card.cardType == CardType.SIM_CARD && it.card.id != editingEntity?.id }
                CardSelectorDropdown(
                    label = "收信搭子卡（免收信费保活搭子）",
                    selectedId = buddyCardId,
                    options = otherSims.map { it.card.id to "${it.card.title} (${it.card.identifier})" },
                    onSelect = { buddyCardId = it }
                )
                OutlinedTextField(
                    value = smsRecipientOverride,
                    onValueChange = { smsRecipientOverride = it },
                    label = { Text("或手动填写收信号码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = smsTemplate,
                    onValueChange = { smsTemplate = it },
                    label = { Text("短信模板（支持 {date}）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("该卡接收国际短信也扣费（防误选作搭子）", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = chargesOnIncomingSms, onCheckedChange = { chargesOnIncomingSms = it })
                }
                OutlinedTextField(
                    value = boundServicesText,
                    onValueChange = { boundServicesText = it },
                    label = { Text("额外绑定的服务标签（逗号分隔，如 Wise, WhatsApp, Apple ID）") },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                SectionHeader("银行卡互转搭子与预留手机号")
                val otherBanks = uiState.cards.filter { it.card.cardType == CardType.BANK_CARD && it.card.id != editingEntity?.id }
                CardSelectorDropdown(
                    label = "预设互转收款搭子银行卡（双向续命）",
                    selectedId = buddyCardId,
                    options = otherBanks.map { it.card.id to "${it.card.title} (${it.card.identifier})" },
                    onSelect = { buddyCardId = it }
                )
                val allSims = uiState.cards.filter { it.card.cardType == CardType.SIM_CARD }
                CardSelectorDropdown(
                    label = "该银行预留接收 OTP 验证码的手机号",
                    selectedId = boundSimCardId,
                    options = allSims.map { it.card.id to "${it.card.title} (${it.card.identifier})" },
                    onSelect = { boundSimCardId = it }
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("作为收款方被动转入也算有效保活", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = inboundCountsAsActive, onCheckedChange = { inboundCountsAsActive = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cardExpYm,
                        onValueChange = { cardExpYm = it },
                        label = { Text("实体卡有效期 (YYYY-MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = annualFeeText,
                        onValueChange = { annualFeeText = it },
                        label = { Text("年费/管理费 ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SectionHeader("保活锦囊、App 包名与本地嗅探")
            OutlinedTextField(
                value = actionGuide,
                onValueChange = { actionGuide = it },
                label = { Text("推荐保活姿势与避坑提示") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = targetAppPackage,
                onValueChange = { targetAppPackage = it },
                label = { Text("一键拉起的目标 App 包名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sniffKeywords,
                onValueChange = { sniffKeywords = it },
                label = { Text("本地动账/扣费通知匹配关键词（逗号分隔）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SectionHeader("指纹保险箱（二次硬件密钥加密，查看/修改需生物识别）")
            if (!vaultEditUnlocked) {
                OutlinedButton(
                    onClick = {
                        val act = context as? FragmentActivity
                        if (act != null) {
                            BiometricHelper.authenticate(
                                activity = act,
                                title = "验证身份以编辑保险箱字段",
                                subtitle = "解锁后可查看或修改 PIN / PUK / FPS 识别码",
                                onSuccess = {
                                    val vault = viewModel.decryptVault(editingEntity?.vaultSecretJson.orEmpty())
                                    pin1 = vault.pin1
                                    puk1 = vault.puk1
                                    iccid = vault.iccid
                                    fpsId = vault.fpsId
                                    secretNote = vault.secretNote
                                    vaultEditUnlocked = true
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Fingerprint, contentDescription = null)
                    Text(" 指纹/面容解锁以查看或修改 PIN / PUK / 识别码")
                }
            } else {
                if (cardType == CardType.SIM_CARD) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = pin1, onValueChange = { pin1 = it }, label = { Text("SIM PIN1") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = puk1, onValueChange = { puk1 = it }, label = { Text("SIM PUK1") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = iccid, onValueChange = { iccid = it }, label = { Text("ICCID / EID 备忘") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(value = fpsId, onValueChange = { fpsId = it }, label = { Text("FPS 转数快识别码 / 同名收款备注") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = secretNote, onValueChange = { secretNote = it }, label = { Text("其他加密备忘（安全问题提示等）") }, modifier = Modifier.fillMaxWidth())
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardSelectorDropdown(
    label: String,
    selectedId: Long?,
    options: List<Pair<Long, String>>,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = options.find { it.first == selectedId }?.second ?: "未关联"
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("未关联") }, onClick = { onSelect(null); expanded = false })
            options.forEach { (id, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(id); expanded = false })
            }
        }
    }
}

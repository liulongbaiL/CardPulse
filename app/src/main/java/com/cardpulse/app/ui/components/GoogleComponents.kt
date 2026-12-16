package com.cardpulse.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.ImportanceTier
import com.cardpulse.app.domain.model.PulseHealthStatus
import com.cardpulse.app.ui.theme.LocalPulseSemanticColors
import java.time.LocalDate
import java.util.Locale

@Composable
fun PixelGroupedSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    items: List<@Composable () -> Unit>
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
            )
        }
        items.forEachIndexed { index, itemContent ->
            val shape = when {
                items.size == 1 -> RoundedCornerShape(24.dp)
                index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                index == items.lastIndex -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                else -> RoundedCornerShape(4.dp)
            }
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                itemContent()
            }
            if (index < items.lastIndex) {
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun WalletPassCard(
    state: CardComputedState,
    maskIdentifier: Boolean,
    onCardClick: () -> Unit,
    onQuickActionClick: () -> Unit,
    onCheckInClick: () -> Unit,
    onUssdClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val semantic = LocalPulseSemanticColors.current
    val (statusContainer, statusOnContainer, statusLabel) = when (state.healthStatus) {
        PulseHealthStatus.SAFE -> Triple(semantic.safeContainer, semantic.onSafeContainer, "健康")
        PulseHealthStatus.BATCHABLE -> Triple(semantic.warningContainer, semantic.onWarningContainer, "临期可凑单")
        PulseHealthStatus.URGENT -> Triple(semantic.urgentContainer, semantic.onUrgentContainer, "紧急红线")
        PulseHealthStatus.GRACE_RESCUE -> Triple(
            semantic.graceContainer,
            semantic.onGraceContainer,
            "宽限抢救剩 ${state.graceRemainingDays} 天"
        )
        PulseHealthStatus.EXPIRED -> Triple(semantic.expiredContainer, semantic.onExpiredContainer, "已逾期")
    }

    val card = state.card
    val formattedId = formatIdentifier(card.identifier, card.cardType, maskIdentifier)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onCardClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(statusContainer)
                ) {
                    Icon(
                        imageVector = if (card.cardType == CardType.BANK_CARD) {
                            Icons.Outlined.AccountBalance
                        } else {
                            Icons.Outlined.SimCard
                        },
                        contentDescription = null,
                        tint = statusOnContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(
                            text = card.regionCode,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val subtitleParts = buildList {
                        if (formattedId.isNotBlank()) add(formattedId)
                        if (state.location != null) {
                            val loc = if (card.slotDetail.isNotBlank()) "${state.location.name} · ${card.slotDetail}" else state.location.name
                            add(loc)
                        }
                    }
                    if (subtitleParts.isNotEmpty()) {
                        Text(
                            text = subtitleParts.joinToString(" | "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    val countdownText = when {
                        state.healthStatus == PulseHealthStatus.GRACE_RESCUE -> "抢救 ${state.graceRemainingDays}天"
                        state.remainingDays < 0 -> "逾 ${-state.remainingDays}天"
                        else -> "${state.remainingDays} 天"
                    }
                    Text(
                        text = countdownText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = statusOnContainer
                    )
                    Text(
                        text = LocalDate.ofEpochDay(card.nextDueEpochDay).toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Badges row
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusPill(
                    text = statusLabel,
                    containerColor = statusContainer,
                    contentColor = statusOnContainer
                )
                if (card.cardType == CardType.SIM_CARD) {
                    StatusPill(
                        text = String.format(Locale.US, "余额 %.2f %s", card.balanceOrThreshold, card.currency),
                        containerColor = if (state.needsTopUpFirst) semantic.urgentContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (state.needsTopUpFirst) semantic.onUrgentContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (card.ruleModel == RuleModel.PERIOD_QUOTA) {
                    StatusPill(
                        text = "进度 ${card.quotaCurrent}/${card.quotaTarget}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (state.importanceTier == ImportanceTier.TIER_S_CORE) {
                    StatusPill(
                        text = "核心保命卡",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else if (state.boundBanksCount > 0) {
                    StatusPill(
                        text = "绑 ${state.boundBanksCount} 银行",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (state.needsTopUpFirst || state.cardExpWarningDays != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(semantic.urgentContainer)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = semantic.onUrgentContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val warnText = buildString {
                        if (state.needsTopUpFirst) append("余额不足单次保活成本，请先充值！")
                        if (state.cardExpWarningDays != null) {
                            if (isNotEmpty()) append(" ")
                            append("实体卡将于 ${state.cardExpWarningDays} 天内到期，请核对寄卡地址")
                        }
                    }
                    Text(
                        text = warnText,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onUrgentContainer,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { state.progressFraction },
                color = statusOnContainer,
                trackColor = statusContainer,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onQuickActionClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (card.cardType == CardType.BANK_CARD) Icons.Outlined.SyncAlt else Icons.Outlined.Sms,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (card.cardType == CardType.BANK_CARD) "去转账" else "发短信")
                }

                if (card.cardType == CardType.SIM_CARD && card.ussdCode.isNotBlank() && onUssdClick != null) {
                    FilledTonalButton(onClick = onUssdClick) {
                        Icon(
                            imageVector = Icons.Outlined.Phone,
                            contentDescription = "USSD 查余额",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Button(
                    onClick = onCheckInClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("打卡")
                }
            }
        }
    }
}

fun formatIdentifier(raw: String, type: CardType, mask: Boolean): String {
    val clean = raw.trim()
    if (clean.isBlank()) return ""
    if (!mask) return if (type == CardType.BANK_CARD && clean.length <= 4) "尾号 $clean" else clean
    return if (type == CardType.BANK_CARD) {
        val tail = clean.takeLast(4)
        "•••• $tail"
    } else {
        if (clean.length > 7) "${clean.take(4)}••••${clean.takeLast(3)}" else clean
    }
}

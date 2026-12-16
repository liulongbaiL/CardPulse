package com.cardpulse.app.ui.components

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.SimCardAlert
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.cardpulse.app.core.security.BiometricHelper
import com.cardpulse.app.core.util.IntentLauncher
import com.cardpulse.app.data.local.entity.SmsSendMode
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.VaultSecret
import com.cardpulse.app.ui.theme.LocalPulseSemanticColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsGuardBottomSheet(
    state: CardComputedState,
    decryptVault: (String) -> VaultSecret,
    onDismiss: () -> Unit,
    onDirectSmsSentAndCheckIn: () -> Unit,
    onOpenTopUpCheckIn: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalPulseSemanticColors.current
    val card = state.card
    val defaultRecipient = state.buddyCard?.identifier?.takeIf { it.isNotBlank() }
        ?: card.smsRecipientOverride
    val renderedBody = remember(card.smsTemplate, card.title) {
        IntentLauncher.renderSmsBody(card.smsTemplate, card.title)
    }

    var recipient by remember { mutableStateOf(defaultRecipient) }
    var smsBody by remember { mutableStateOf(renderedBody) }
    var unlockedPin by remember { mutableStateOf<String?>(null) }
    var hasDirectPerm by remember { mutableStateOf(IntentLauncher.hasDirectSmsPermissions(context)) }
    val subscriptions = remember(hasDirectPerm) {
        if (hasDirectPerm) IntentLauncher.getActiveSubscriptions(context) else emptyList()
    }
    var selectedSubId by remember(subscriptions) {
        mutableStateOf(subscriptions.firstOrNull()?.subscriptionId)
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasDirectPerm = result.values.all { it }
        if (!hasDirectPerm) {
            Toast.makeText(context, "未授予发短信权限，可继续使用零权限系统短信跳转模式", Toast.LENGTH_SHORT).show()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "发短信保号 · ${card.title}",
                style = MaterialTheme.typography.titleLarge
            )

            // 1. Low balance warning
            if (state.needsTopUpFirst) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(semantic.urgentContainer)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = semantic.onUrgentContainer, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "估算余额 %.2f %s 低于单次成本 %.2f，建议先充值！",
                                card.balanceOrThreshold, card.currency, card.singleActionCost
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onUrgentContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (card.topUpGuide.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(card.topUpGuide, style = MaterialTheme.typography.bodySmall, color = semantic.onUrgentContainer)
                    }
                    TextButton(onClick = {
                        onDismiss()
                        onOpenTopUpCheckIn()
                    }) {
                        Text("先记一笔充值", color = semantic.onUrgentContainer)
                    }
                }
            }

            // 2. Physical swap guard
            if (state.location?.requiresSwapAction == true) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(semantic.warningContainer)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.SimCardAlert, null, tint = semantic.onWarningContainer, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        val locDesc = if (card.slotDetail.isNotBlank()) "${state.location.name} (${card.slotDetail})" else state.location.name
                        Text(
                            text = "切卡防呆：该卡位于【$locDesc】，请先换卡或切换写卡器 Profile，切勿误用主卡发送国际短信！",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onWarningContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (unlockedPin != null) {
                        Text(
                            text = unlockedPin!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.onWarningContainer,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        OutlinedButton(
                            onClick = {
                                val act = context as? FragmentActivity
                                if (act != null) {
                                    BiometricHelper.authenticate(
                                        activity = act,
                                        onSuccess = {
                                            val vault = decryptVault(card.vaultSecretJson)
                                            unlockedPin = buildString {
                                                append("PIN1: ${vault.pin1.ifBlank { "未记录" }}")
                                                if (vault.puk1.isNotBlank()) append("  |  PUK1: ${vault.puk1}")
                                            }
                                        }
                                    )
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Fingerprint, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("指纹查看 SIM PIN / PUK")
                        }
                    }
                }
            }

            // 3. Incoming SMS fee warning on buddy SIM
            if (state.buddyCard?.chargesOnIncomingSms == true) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(semantic.urgentContainer)
                        .padding(10.dp)
                ) {
                    Icon(Icons.Outlined.WarningAmber, null, tint = semantic.onUrgentContainer, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "注意：收信搭子【${state.buddyCard.title}】已标记“收短信扣费”，建议更换免收信费的搭子号！",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onUrgentContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = recipient,
                onValueChange = { recipient = it },
                label = { Text("收信号码（建议填自己的免收信费搭子号）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = smsBody,
                onValueChange = { smsBody = it },
                label = { Text("短信内容") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 4. Direct SIM slot mode picker if enabled on this card
            if (card.smsSendMode == SmsSendMode.DIRECT_SUBSCRIPTION) {
                Spacer(modifier = Modifier.height(12.dp))
                if (!hasDirectPerm) {
                    FilledTonalButton(
                        onClick = {
                            permLauncher.launch(
                                arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.SEND_SMS)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("授权读取本机卡槽并直发短信")
                    }
                } else if (subscriptions.isEmpty()) {
                    Text(
                        "未检测到本机激活的 SIM 卡槽，将使用系统短信跳转。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text("确认发出卡槽（二次核对防误扣主卡）", style = MaterialTheme.typography.labelLarge)
                    subscriptions.forEach { sub ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSubId = sub.subscriptionId }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = selectedSubId == sub.subscriptionId,
                                onClick = { selectedSubId = sub.subscriptionId }
                            )
                            Text(
                                text = "卡槽 ${sub.simSlotIndex + 1} · ${sub.carrierName} (${sub.displayName})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = {
                        IntentLauncher.launchSystemSmsIntent(context, recipient, smsBody)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Sms, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("跳转系统短信")
                }

                if (card.smsSendMode == SmsSendMode.DIRECT_SUBSCRIPTION && hasDirectPerm && selectedSubId != null) {
                    Button(
                        onClick = {
                            val res = IntentLauncher.sendDirectSmsViaSubscription(
                                context, selectedSubId!!, recipient, smsBody
                            )
                            res.onSuccess {
                                Toast.makeText(context, "已通过指定卡槽发出并自动打卡", Toast.LENGTH_SHORT).show()
                                onDismiss()
                                onDirectSmsSentAndCheckIn()
                            }.onFailure { err ->
                                Toast.makeText(context, "发送失败：${err.message}", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("确认直发并打卡")
                    }
                }
            }
        }
    }
}

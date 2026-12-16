package com.cardpulse.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.domain.model.CardComputedState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInBottomSheet(
    state: CardComputedState,
    onDismiss: () -> Unit,
    onConfirm: (actionType: ActionType, amount: Double?, note: String, alsoBuddy: Boolean) -> Unit
) {
    val card = state.card
    val defaultAction = when {
        card.cardType == CardType.SIM_CARD && card.ruleModel == RuleModel.TOPUP_EXPIRY -> ActionType.TOP_UP
        card.cardType == CardType.SIM_CARD -> ActionType.SMS_OUT
        card.ruleModel == RuleModel.PERIOD_QUOTA -> ActionType.CARD_SWIPE
        else -> ActionType.TRANSFER_OUT
    }

    var selectedAction by remember { mutableStateOf(defaultAction) }
    var amountText by remember {
        mutableStateOf(
            when (defaultAction) {
                ActionType.TOP_UP -> if (card.minTopUpAmount > 0) card.minTopUpAmount.toString() else ""
                ActionType.SMS_OUT -> if (card.singleActionCost > 0) card.singleActionCost.toString() else ""
                else -> ""
            }
        )
    }
    var note by remember { mutableStateOf("") }
    var alsoBuddy by remember {
        mutableStateOf(
            card.cardType == CardType.BANK_CARD &&
                state.buddyCard != null &&
                state.buddyCard.inboundCountsAsActive
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "打卡保活 · ${card.title}",
                style = MaterialTheme.typography.titleLarge
            )
            if (card.recommendedActionText.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = card.recommendedActionText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("选择本次保活动作", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(8.dp))

            val actions = if (card.cardType == CardType.SIM_CARD) {
                listOf(
                    ActionType.SMS_OUT to "发短信",
                    ActionType.TOP_UP to "充值续期",
                    ActionType.CALL_OUT to "拨号",
                    ActionType.DATA_USE to "流量"
                )
            } else {
                listOf(
                    ActionType.TRANSFER_OUT to "主动转出",
                    ActionType.TRANSFER_IN to "转入动账",
                    ActionType.CARD_SWIPE to "刷卡消费",
                    ActionType.MANUAL_CHECK to "其他有效动作"
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                actions.forEach { (type, label) ->
                    FilterChip(
                        selected = selectedAction == type,
                        onClick = {
                            selectedAction = type
                            amountText = when (type) {
                                ActionType.TOP_UP -> if (card.minTopUpAmount > 0) card.minTopUpAmount.toString() else ""
                                ActionType.SMS_OUT, ActionType.CALL_OUT, ActionType.DATA_USE ->
                                    if (card.singleActionCost > 0) card.singleActionCost.toString() else ""
                                else -> ""
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            if (card.cardType == CardType.SIM_CARD && selectedAction in listOf(ActionType.TOP_UP, ActionType.SMS_OUT, ActionType.CALL_OUT, ActionType.DATA_USE)) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = {
                        Text(
                            if (selectedAction == ActionType.TOP_UP) "本次充值金额 (${card.currency})"
                            else "本次扣费成本 (${card.currency})"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (card.cardType == CardType.BANK_CARD && state.buddyCard != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "同步打卡收款搭子：${state.buddyCard.title}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (state.buddyCard.inboundCountsAsActive) "一笔互转，双向刷新两张银行卡周期"
                            else "注意：对方卡已标记被动转入不算有效动账",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = alsoBuddy, onCheckedChange = { alsoBuddy = it })
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（可选，例如 FPS 转 10 HKD）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) { Text("取消") }
                Button(
                    onClick = {
                        onConfirm(selectedAction, amountText.toDoubleOrNull(), note.trim(), alsoBuddy)
                    }
                ) {
                    Text("确认打卡")
                }
            }
        }
    }
}

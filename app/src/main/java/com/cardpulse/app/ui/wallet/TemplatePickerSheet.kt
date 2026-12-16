package com.cardpulse.app.ui.wallet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.preset.CardTemplate
import com.cardpulse.app.data.preset.PresetTemplates

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatePickerBottomSheet(
    onDismiss: () -> Unit,
    onSelectTemplate: (CardTemplate) -> Unit,
    onCreateBlank: (CardType) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("ALL") }
    var selectedType by remember { mutableStateOf<CardType?>(null) }

    val regions = listOf("ALL" to "全部", "HK" to "香港", "UK" to "英国", "US" to "美国", "CN" to "内地", "SG" to "新加坡", "OTHER" to "其他")

    val filtered = remember(query, selectedRegion, selectedType) {
        PresetTemplates.allTemplates.filter { tpl ->
            val matchType = selectedType == null || tpl.cardType == selectedType
            val matchRegion = when (selectedRegion) {
                "ALL" -> true
                "OTHER" -> tpl.regionCode !in listOf("HK", "UK", "US", "CN", "SG")
                else -> tpl.regionCode == selectedRegion
            }
            val matchQuery = query.isBlank() ||
                tpl.title.contains(query, ignoreCase = true) ||
                tpl.institutionOrCarrier.contains(query, ignoreCase = true) ||
                tpl.recommendedActionText.contains(query, ignoreCase = true)
            matchType && matchRegion && matchQuery
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text("选择热门保活模板", style = MaterialTheme.typography.titleLarge)
            Text(
                "规则仅供参考，创建后可随时按最新政策微调",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(
                    onClick = { onCreateBlank(CardType.BANK_CARD) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Add, null)
                    Text(" 空白银行卡")
                }
                FilledTonalButton(
                    onClick = { onCreateBlank(CardType.SIM_CARD) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Add, null)
                    Text(" 空白电话卡")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                placeholder = { Text("搜索汇丰、giffgaff、SoSIM、OCBC…") },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedType == CardType.BANK_CARD,
                    onClick = { selectedType = if (selectedType == CardType.BANK_CARD) null else CardType.BANK_CARD },
                    label = { Text("仅银行卡") }
                )
                FilterChip(
                    selected = selectedType == CardType.SIM_CARD,
                    onClick = { selectedType = if (selectedType == CardType.SIM_CARD) null else CardType.SIM_CARD },
                    label = { Text("仅电话卡") }
                )
                regions.forEach { (code, label) ->
                    FilterChip(
                        selected = selectedRegion == code,
                        onClick = { selectedRegion = code },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
            ) {
                items(filtered, key = { it.id }) { tpl ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTemplate(tpl) }
                    ) {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            leadingContent = {
                                Icon(
                                    imageVector = if (tpl.cardType == CardType.BANK_CARD) Icons.Outlined.AccountBalance else Icons.Outlined.SimCard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            headlineContent = { Text("${tpl.title} (${tpl.regionCode})") },
                            supportingContent = {
                                Text("周期 ${tpl.cycleDays} 天 · ${tpl.recommendedActionText}", maxLines = 2)
                            }
                        )
                    }
                }
            }
        }
    }
}

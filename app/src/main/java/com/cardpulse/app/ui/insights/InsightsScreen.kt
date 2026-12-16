package com.cardpulse.app.ui.insights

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cardpulse.app.domain.model.ImportanceTier
import com.cardpulse.app.ui.components.PixelGroupedSection
import com.cardpulse.app.ui.components.StatusPill
import com.cardpulse.app.ui.theme.LocalPulseSemanticColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    onOpenCardDetail: (Long) -> Unit,
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalPulseSemanticColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("洞察与账本") },
                scrollBehavior = scrollBehavior
            )
        }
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
            // 1. TCO Hero Dashboard
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "年度养卡总持有成本 (TCO 折合人民币)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = String.format(Locale.US, "¥ %.2f / 年", uiState.tco.totalAnnualCny),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(Locale.US, "月均摊销 ¥ %.2f", uiState.tco.monthlyAverageCny),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (uiState.tco.byCurrency.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val breakdown = uiState.tco.byCurrency.entries.joinToString("  ·  ") { (cur, amt) ->
                                String.format(Locale.US, "%s %.2f", cur, amt)
                            }
                            Text(
                                text = "原币种明细：$breakdown",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // 2. Declutter Candidates
            if (uiState.tco.declutterCandidates.isNotEmpty()) {
                item {
                    PixelGroupedSection(
                        title = "断舍离评估（高成本且零绑定吃灰卡）",
                        items = uiState.tco.declutterCandidates.map { item ->
                            @Composable {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    leadingContent = {
                                        Icon(Icons.Outlined.WarningAmber, null, tint = semantic.onWarningContainer)
                                    },
                                    headlineContent = { Text(item.card.title) },
                                    supportingContent = { Text("未绑定任何银行卡或服务，注销可省约 ¥${String.format(Locale.US, "%.0f", item.annualCnyCost)}/年") },
                                    trailingContent = {
                                        StatusPill(
                                            text = String.format(Locale.US, "¥%.0f/年", item.annualCnyCost),
                                            containerColor = semantic.warningContainer,
                                            contentColor = semantic.onWarningContainer
                                        )
                                    },
                                    modifier = Modifier.clickable { onOpenCardDetail(item.card.id) }
                                )
                            }
                        }
                    )
                }
            }

            // 3. SIM -> Bank Dependency Topology
            item {
                if (uiState.dependencyTree.isEmpty()) {
                    PixelGroupedSection(
                        title = "核心手机号依赖拓扑",
                        items = listOf {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("暂无电话卡绑定记录") },
                                supportingContent = { Text("在编辑银行卡时关联“预留 OTP 验证码手机号”，即可在此清晰查看每张保号卡守护着哪些银行资产。") }
                            )
                        }
                    )
                } else {
                    PixelGroupedSection(
                        title = "核心手机号依赖拓扑（防误弃号地图）",
                        items = uiState.dependencyTree.map { node ->
                            @Composable {
                                val sim = node.simState.card
                                val tierText = when (node.simState.importanceTier) {
                                    ImportanceTier.TIER_S_CORE -> "核心保命卡"
                                    ImportanceTier.TIER_A_BOUND -> "已绑定业务"
                                    ImportanceTier.TIER_C_STANDALONE -> "独立/闲置"
                                }
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    leadingContent = { Icon(Icons.Outlined.SimCard, null, tint = MaterialTheme.colorScheme.primary) },
                                    headlineContent = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(sim.title)
                                            StatusPill(
                                                text = tierText,
                                                containerColor = if (node.simState.importanceTier == ImportanceTier.TIER_S_CORE) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                contentColor = if (node.simState.importanceTier == ImportanceTier.TIER_S_CORE) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    },
                                    supportingContent = {
                                        val banks = node.boundBankCards.joinToString("、") { it.title }
                                        val svcs = node.boundServices.joinToString("、")
                                        val desc = buildString {
                                            if (banks.isNotBlank()) append("银行 OTP：$banks")
                                            if (svcs.isNotBlank()) {
                                                if (isNotEmpty()) append("\n")
                                                append("互联网服务：$svcs")
                                            }
                                            if (isEmpty()) append("当前未绑定银行卡或服务")
                                        }
                                        Text(desc)
                                    },
                                    modifier = Modifier.clickable { onOpenCardDetail(sim.id) }
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

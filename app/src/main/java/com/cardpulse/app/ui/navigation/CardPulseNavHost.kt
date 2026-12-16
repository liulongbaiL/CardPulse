package com.cardpulse.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.ui.insights.InsightsScreen
import com.cardpulse.app.ui.pulse.PulseScreen
import com.cardpulse.app.ui.settings.SettingsScreen
import com.cardpulse.app.ui.wallet.CardDetailScreen
import com.cardpulse.app.ui.wallet.CardEditScreen
import com.cardpulse.app.ui.wallet.WalletScreen

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topLevelTabs = listOf(
    TopLevelTab("pulse", "脉冲", Icons.Filled.NotificationsActive, Icons.Outlined.NotificationsActive),
    TopLevelTab("wallet", "卡包", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    TopLevelTab("insights", "洞察", Icons.Filled.Hub, Icons.Outlined.Hub),
    TopLevelTab("settings", "设置", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun CardPulseNavHost(initialDeepLinkCardId: Long? = null) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    LaunchedEffect(initialDeepLinkCardId) {
        if (initialDeepLinkCardId != null && initialDeepLinkCardId > 0L) {
            navController.navigate("card_detail/$initialDeepLinkCardId")
        }
    }

    val showBottomBar = topLevelTabs.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevelTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "pulse",
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable("pulse") {
                PulseScreen(
                    onOpenCardDetail = { id -> navController.navigate("card_detail/$id") },
                    onCreateFromTemplate = { tplId -> navController.navigate("card_edit?templateId=$tplId") },
                    onCreateBlank = { type -> navController.navigate("card_edit?blankType=${type.name}") }
                )
            }
            composable("wallet") {
                WalletScreen(
                    onOpenCardDetail = { id -> navController.navigate("card_detail/$id") },
                    onCreateFromTemplate = { tplId -> navController.navigate("card_edit?templateId=$tplId") },
                    onCreateBlank = { type -> navController.navigate("card_edit?blankType=${type.name}") }
                )
            }
            composable("insights") {
                InsightsScreen(
                    onOpenCardDetail = { id -> navController.navigate("card_detail/$id") }
                )
            }
            composable("settings") {
                SettingsScreen()
            }
            composable(
                route = "card_detail/{cardId}",
                arguments = listOf(navArgument("cardId") { type = NavType.LongType })
            ) { entry ->
                val cardId = entry.arguments?.getLong("cardId") ?: -1L
                CardDetailScreen(
                    cardId = cardId,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate("card_edit?cardId=$id") },
                    onOpenOtherCard = { otherId -> navController.navigate("card_detail/$otherId") }
                )
            }
            composable(
                route = "card_edit?cardId={cardId}&templateId={templateId}&blankType={blankType}",
                arguments = listOf(
                    navArgument("cardId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("templateId") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("blankType") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { entry ->
                val cardId = entry.arguments?.getLong("cardId")?.takeIf { it > 0L }
                val templateId = entry.arguments?.getString("templateId")
                val blankType = entry.arguments?.getString("blankType")?.let { runCatching { CardType.valueOf(it) }.getOrNull() }
                CardEditScreen(
                    cardId = cardId,
                    templateId = templateId,
                    blankType = blankType,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

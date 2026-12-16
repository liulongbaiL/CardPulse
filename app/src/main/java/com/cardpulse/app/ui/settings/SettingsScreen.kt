package com.cardpulse.app.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cardpulse.app.core.datastore.ThemeMode
import com.cardpulse.app.core.security.BackupCrypto
import com.cardpulse.app.core.security.BiometricHelper
import com.cardpulse.app.ui.components.PixelGroupedSection
import com.cardpulse.app.ui.theme.LocalPulseSemanticColors
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.prefs
    val context = LocalContext.current
    val semantic = LocalPulseSemanticColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showLocationDialog by remember { mutableStateOf(false) }
    var showRatesDialog by remember { mutableStateOf(false) }
    var showArchivedDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showCalendarPrivacyDialog by remember { mutableStateOf(false) }
    var pendingCalendarMaskedChoice by remember { mutableStateOf(true) }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        if (res.values.all { it }) {
            viewModel.setCalendarSync(true, pendingCalendarMaskedChoice)
        } else {
            Toast.makeText(context, "未授予日历权限，无法写入系统本地保活日历", Toast.LENGTH_SHORT).show()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> if (uri != null) pendingExportUri = uri }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) pendingImportUri = uri }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("设置与保险箱") },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 36.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Zero-Network Privacy Banner
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = semantic.safeContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(Icons.Outlined.VerifiedUser, null, tint = semantic.onSafeContainer)
                        Column {
                            Text(
                                "零联网权限 · SQLCipher + 双重硬件密钥加密",
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.onSafeContainer
                            )
                            Text(
                                "本应用未申请任何网络权限，数据库与 PIN/PUK 保险箱分别由独立硬件密钥加密存储于本机。",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onSafeContainer
                            )
                        }
                    }
                }
            }

            // Group 1: Appearance & Privacy
            item {
                PixelGroupedSection(
                    title = "Google 外观与安全防护",
                    items = listOf(
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("Material You 动态取色") },
                                supportingContent = { Text("关闭后使用经典 Google Blue 谷歌蓝主题") },
                                trailingContent = {
                                    Switch(checked = prefs.useDynamicColor, onCheckedChange = viewModel::setDynamicColor)
                                }
                            )
                        },
                        {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text("深浅色主题", style = MaterialTheme.typography.bodyLarge)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        ThemeMode.SYSTEM to "跟随系统",
                                        ThemeMode.LIGHT to "浅色",
                                        ThemeMode.DARK to "深色"
                                    ).forEach { (mode, label) ->
                                        FilterChip(
                                            selected = prefs.themeMode == mode,
                                            onClick = { viewModel.setThemeMode(mode) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("AMOLED 纯黑深色背景") },
                                trailingContent = {
                                    Switch(checked = prefs.amoledPureBlack, onCheckedChange = viewModel::setAmoledBlack)
                                }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("启动应用生物识别锁") },
                                supportingContent = { Text("冷启动及切后台返回时强制验证指纹/面容") },
                                trailingContent = {
                                    Switch(
                                        checked = prefs.requireAppBiometricLock,
                                        onCheckedChange = { enable ->
                                            val act = context as? FragmentActivity
                                            if (act == null || !BiometricHelper.canAuthenticate(act)) {
                                                Toast.makeText(
                                                    context,
                                                    "请先在系统设置中设置锁屏密码或录入指纹后再启用应用锁",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            } else {
                                                BiometricHelper.authenticate(
                                                    activity = act,
                                                    title = if (enable) "验证身份以开启应用锁" else "验证身份以关闭应用锁",
                                                    onSuccess = { viewModel.setAppBiometricLock(enable) }
                                                )
                                            }
                                        }
                                    )
                                }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("防截屏与多任务隐私遮罩") },
                                supportingContent = { Text("阻止系统最近任务缩略图缓存及恶意录屏 (应用锁开启时强制生效)") },
                                trailingContent = {
                                    Switch(
                                        checked = prefs.enableScreenshotProtection || prefs.requireAppBiometricLock,
                                        enabled = !prefs.requireAppBiometricLock,
                                        onCheckedChange = viewModel::setScreenshotProtection
                                    )
                                }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("列表脱敏显示手机号与卡号") },
                                trailingContent = {
                                    Switch(checked = prefs.maskIdentifiersInList, onCheckedChange = viewModel::setMaskIdentifiers)
                                }
                            )
                        }
                    )
                )
            }

            // Group 2: Triple Anti-Kill Reminder System
            item {
                PixelGroupedSection(
                    title = "三重防杀后台提醒双保险",
                    items = listOf(
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                leadingContent = { Icon(Icons.Outlined.Schedule, null) },
                                headlineContent = { Text("每日提醒时间") },
                                supportingContent = { Text("%02d:%02d（锁屏通知默认隐藏具体银行名称）".format(prefs.reminderHour, prefs.reminderMinute)) },
                                modifier = Modifier.clickable { showReminderDialog = true }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                leadingContent = { Icon(Icons.Outlined.CalendarMonth, null) },
                                headlineContent = { Text("写入系统本地日历双保险") },
                                supportingContent = {
                                    val mode = if (prefs.maskCalendarTitles) "当前为隐私脱敏日程" else "当前为原名日程"
                                    Text("即使被杀后台自带日历也准时响铃（$mode）")
                                },
                                trailingContent = {
                                    Switch(
                                        checked = prefs.calendarSyncEnabled,
                                        onCheckedChange = { enable ->
                                            if (enable) {
                                                showCalendarPrivacyDialog = true
                                            } else {
                                                viewModel.setCalendarSync(false)
                                            }
                                        }
                                    )
                                }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                leadingContent = { Icon(Icons.Outlined.NotificationsActive, null) },
                                headlineContent = { Text("本地动账/扣费通知辅助嗅探") },
                                supportingContent = { Text("纯本地匹配银行推送，点击此项可跳转授予通知使用权") },
                                trailingContent = {
                                    Switch(checked = prefs.notificationSniffEnabled, onCheckedChange = viewModel::setNotificationSniff)
                                },
                                modifier = Modifier.clickable {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                    }
                                }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                leadingContent = { Icon(Icons.Outlined.BatterySaver, null) },
                                headlineContent = { Text("电池无限制与精确闹钟设置") },
                                supportingContent = { Text("前往系统应用详情，防止国产 ROM 冻结后台定时") },
                                modifier = Modifier.clickable {
                                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    } else {
                                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    }
                                    runCatching { context.startActivity(intent) }
                                }
                            )
                        }
                    )
                )
            }

            // Group 3: Carriers & Exchange Rates
            item {
                PixelGroupedSection(
                    title = "载体地图与本地汇率",
                    items = listOf(
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                leadingContent = { Icon(Icons.Outlined.Inventory2, null) },
                                headlineContent = { Text("管理物理存放载体 (${uiState.locations.size})") },
                                supportingContent = { Text("增删写卡器、备用机、抽屉卡册等位置") },
                                modifier = Modifier.clickable { showLocationDialog = true }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                leadingContent = { Icon(Icons.Outlined.CurrencyExchange, null) },
                                headlineContent = { Text("本地静态参考汇率表") },
                                supportingContent = { Text("用于无联网环境下折算 TCO 人民币年度成本") },
                                modifier = Modifier.clickable { showRatesDialog = true }
                            )
                        }
                    )
                )
            }

            // Group 4: Offline Encrypted Backup & Recycle Bin
            item {
                PixelGroupedSection(
                    title = "离线加密备份与回收站",
                    items = listOf(
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                leadingContent = { Icon(Icons.Outlined.Backup, null) },
                                headlineContent = { Text("导出 AES-256 加密备份 (.cpbak)") },
                                supportingContent = { Text("需验证身份并设置至少 8 位高强度口令") },
                                modifier = Modifier.clickable {
                                    val act = context as? FragmentActivity
                                    if (act != null && BiometricHelper.canAuthenticate(act)) {
                                        BiometricHelper.authenticate(
                                            activity = act,
                                            title = "验证身份以导出加密备份",
                                            subtitle = "备份包含全部卡片与保险箱数据，导出过程受 AES-256 保护",
                                            onSuccess = {
                                                exportLauncher.launch("CardPulse_Backup_${LocalDate.now()}.cpbak")
                                            }
                                        )
                                    } else {
                                        exportLauncher.launch("CardPulse_Backup_${LocalDate.now()}.cpbak")
                                    }
                                }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                leadingContent = { Icon(Icons.Outlined.Restore, null) },
                                headlineContent = { Text("从加密备份恢复 (.cpbak)") },
                                supportingContent = { Text("输入备份口令解密还原（单文件限制 20 MB 内）") },
                                modifier = Modifier.clickable {
                                    importLauncher.launch(arrayOf("*/*"))
                                }
                            )
                        },
                        {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                headlineContent = { Text("已归档卡片回收站 (${uiState.archivedCards.size})") },
                                supportingContent = { Text("查看或恢复已停用归档的卡片") },
                                modifier = Modifier.clickable { showArchivedDialog = true }
                            )
                        }
                    )
                )
            }
        }
    }

    // Calendar Privacy Informed Consent Dialog
    if (showCalendarPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showCalendarPrivacyDialog = false },
            title = { Text("系统日历隐私保护提示") },
            text = {
                Text(
                    "Android 系统日历属于全局共享数据库，手机上其他拥有「读取日历」权限的第三方联网应用也可读取日程标题。\n\n" +
                        "建议选择「脱敏模式同步」（日程仅显示“卡片 #ID (HK)”，不暴露具体银行或运营商名称）。"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showCalendarPrivacyDialog = false
                    pendingCalendarMaskedChoice = true
                    calendarPermLauncher.launch(
                        arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                    )
                }) { Text("脱敏同步（推荐）") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showCalendarPrivacyDialog = false
                        pendingCalendarMaskedChoice = false
                        calendarPermLauncher.launch(
                            arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                        )
                    }) { Text("原名同步") }
                    TextButton(onClick = { showCalendarPrivacyDialog = false }) { Text("取消") }
                }
            }
        )
    }

    // Reminder time dialog
    if (showReminderDialog) {
        var hourStr by remember { mutableStateOf(prefs.reminderHour.toString()) }
        var minStr by remember { mutableStateOf(prefs.reminderMinute.toString()) }
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            title = { Text("设置每日提醒时间") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourStr,
                        onValueChange = { hourStr = it },
                        label = { Text("小时 (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minStr,
                        onValueChange = { minStr = it },
                        label = { Text("分钟 (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val h = (hourStr.toIntOrNull() ?: 20).coerceIn(0, 23)
                    val m = (minStr.toIntOrNull() ?: 30).coerceIn(0, 59)
                    viewModel.setReminderTime(h, m)
                    showReminderDialog = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showReminderDialog = false }) { Text("取消") } }
        )
    }

    // Location management dialog
    if (showLocationDialog) {
        var newName by remember { mutableStateOf("") }
        var requiresSwap by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showLocationDialog = false },
            title = { Text("物理载体管理") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.locations.forEach { loc ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (loc.requiresSwapAction) "${loc.name}（需换卡）" else loc.name,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.deleteLocation(loc) }) {
                                Icon(Icons.Outlined.DeleteOutline, "删除")
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("新增载体（如 9eSIM 写卡器）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("需要换卡针/切 Profile（触发凑单提醒）", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = requiresSwap, onCheckedChange = { requiresSwap = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addLocation(newName, requiresSwap)
                    newName = ""
                }) { Text("添加") }
            },
            dismissButton = { TextButton(onClick = { showLocationDialog = false }) { Text("关闭") } }
        )
    }

    // Exchange rates dialog
    if (showRatesDialog) {
        val editable = remember(prefs.exchangeRatesToCny) {
            mutableStateMapOf<String, String>().apply {
                prefs.exchangeRatesToCny.forEach { (k, v) -> put(k, v.toString()) }
            }
        }
        AlertDialog(
            onDismissRequest = { showRatesDialog = false },
            title = { Text("本地参考汇率（折合 CNY）") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    editable.keys.sorted().forEach { cur ->
                        OutlinedTextField(
                            value = editable[cur].orEmpty(),
                            onValueChange = { editable[cur] = it },
                            label = { Text("1 $cur = ? CNY") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = editable.mapValues { (_, v) -> v.toDoubleOrNull() ?: 1.0 }
                    viewModel.saveExchangeRates(updated)
                    showRatesDialog = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showRatesDialog = false }) { Text("取消") } }
        )
    }

    // Archived recycle bin dialog
    if (showArchivedDialog) {
        AlertDialog(
            onDismissRequest = { showArchivedDialog = false },
            title = { Text("已归档卡片回收站") },
            text = {
                if (uiState.archivedCards.isEmpty()) {
                    Text("回收站为空")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiState.archivedCards.forEach { c ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(c.title, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.restoreArchivedCard(c.id) }) { Text("恢复") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showArchivedDialog = false }) { Text("关闭") } }
        )
    }

    // Export password dialog
    pendingExportUri?.let { uri ->
        BackupPasswordDialog(
            title = "设置备份加密密码",
            confirmLabel = "加密导出",
            requireMinLength = true,
            onDismiss = { pendingExportUri = null },
            onConfirm = { pwd ->
                viewModel.exportBackup(uri, pwd)
                pendingExportUri = null
            }
        )
    }

    // Import password dialog
    pendingImportUri?.let { uri ->
        BackupPasswordDialog(
            title = "输入备份解密密码",
            confirmLabel = "解密恢复",
            requireMinLength = false,
            onDismiss = { pendingImportUri = null },
            onConfirm = { pwd ->
                viewModel.importBackup(uri, pwd)
                pendingImportUri = null
            }
        )
    }
}

@Composable
private fun BackupPasswordDialog(
    title: String,
    confirmLabel: String,
    requireMinLength: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    val minLen = if (requireMinLength) BackupCrypto.MIN_PASSWORD_LENGTH else 1
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = {
                        Text(
                            if (requireMinLength) "备份口令（至少 $minLen 位，AES-256-GCM）"
                            else "输入备份口令"
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (requireMinLength && pwd.isNotEmpty() && pwd.length < minLen) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "口令长度不足 $minLen 位，建议使用字母与数字组合防离线爆破",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(enabled = pwd.length >= minLen, onClick = { onConfirm(pwd) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

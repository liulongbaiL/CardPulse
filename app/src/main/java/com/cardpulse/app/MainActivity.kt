package com.cardpulse.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.core.security.BiometricHelper
import com.cardpulse.app.reminder.AlarmScheduler
import com.cardpulse.app.ui.navigation.CardPulseNavHost
import com.cardpulse.app.ui.theme.CardPulseTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var prefsRepo: UserPreferencesRepository
    @Inject lateinit var alarmScheduler: AlarmScheduler

    private var deepLinkCardId by mutableStateOf<Long?>(null)
    private var appUnlocked by mutableStateOf(false)

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Best-effort notification permission */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Default secure window before preferences finish loading (Fail-Closed)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        enableEdgeToEdge()
        appUnlocked = savedInstanceState?.getBoolean(KEY_APP_UNLOCKED, false) ?: false
        deepLinkCardId = intent?.getLongExtra(AlarmScheduler.EXTRA_CARD_ID, -1L)?.takeIf { it > 0L }

        alarmScheduler.ensureNotificationChannels()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            // Fail-Closed: null initialValue prevents rendering NavHost before lock preference is known
            val prefsState by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
            val prefs = prefsState

            if (prefs == null) {
                CardPulseTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.fillMaxSize())
                    }
                }
                return@setContent
            }

            LaunchedEffect(prefs.enableScreenshotProtection, prefs.requireAppBiometricLock) {
                if (prefs.enableScreenshotProtection || prefs.requireAppBiometricLock) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(prefs.reminderHour, prefs.reminderMinute) {
                alarmScheduler.scheduleDailyExactAlarm(prefs.reminderHour, prefs.reminderMinute)
            }

            CardPulseTheme(
                themeMode = prefs.themeMode,
                useDynamicColor = prefs.useDynamicColor,
                amoledPureBlack = prefs.amoledPureBlack
            ) {
                if (prefs.requireAppBiometricLock && !appUnlocked) {
                    LaunchedEffect(Unit) {
                        BiometricHelper.authenticate(
                            activity = this@MainActivity,
                            title = "解锁卡脉",
                            subtitle = "验证生物识别以查看您的卡片资产",
                            onSuccess = { appUnlocked = true }
                        )
                    }
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("卡脉已锁定", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = {
                                BiometricHelper.authenticate(
                                    activity = this@MainActivity,
                                    onSuccess = { appUnlocked = true }
                                )
                            }) {
                                Text("指纹 / 面容解锁")
                            }
                        }
                    }
                } else {
                    CardPulseNavHost(initialDeepLinkCardId = deepLinkCardId)
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (isChangingConfigurations) {
            outState.putBoolean(KEY_APP_UNLOCKED, appUnlocked)
        }
    }

    override fun onStop() {
        super.onStop()
        // Auto-relock immediately when leaving the app to background or turning screen off
        if (!isChangingConfigurations && !BiometricHelper.isPromptShowing) {
            appUnlocked = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLinkCardId = intent.getLongExtra(AlarmScheduler.EXTRA_CARD_ID, -1L).takeIf { it > 0L }
    }

    companion object {
        private const val KEY_APP_UNLOCKED = "key_app_unlocked"
    }
}

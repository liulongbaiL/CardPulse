package com.cardpulse.app.core.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.telephony.SmsManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.cardpulse.app.core.security.BiometricHelper
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.domain.model.VaultSecret
import java.time.LocalDate

object IntentLauncher {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingClearRunnable: Runnable? = null

    fun copySensitiveToClipboard(context: Context, label: String, secretText: String) {
        val appCtx = context.applicationContext
        val cm = appCtx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, secretText)
        clip.description.extras = PersistableBundle().apply {
            // Marks clipboard content sensitive so Android 13+ masks the SystemUI preview popup
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
        cm.setPrimaryClip(clip)
        Toast.makeText(context, "已安全复制 $label（45秒后自动清空剪贴板）", Toast.LENGTH_SHORT).show()

        pendingClearRunnable?.let { mainHandler.removeCallbacks(it) }
        val clearTask = Runnable {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    cm.clearPrimaryClip()
                } else {
                    cm.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        }
        pendingClearRunnable = clearTask
        mainHandler.postDelayed(clearTask, 45_000L)
    }

    fun renderSmsBody(template: String, cardTitle: String): String {
        val today = LocalDate.now().toString()
        val raw = template.ifBlank { "KeepAlive {date}" }
        return raw.replace("{date}", today).replace("{card}", cardTitle)
    }

    fun launchSystemSmsIntent(context: Context, recipient: String, body: String): Boolean {
        val uri = Uri.parse("smsto:${Uri.encode(recipient.trim())}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            Toast.makeText(context, "未找到系统短信应用", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun hasDirectSmsPermissions(context: Context): Boolean {
        val phoneGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val smsGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        return phoneGranted && smsGranted
    }

    @SuppressLint("MissingPermission")
    fun getActiveSubscriptions(context: Context): List<SubscriptionInfo> {
        if (!hasDirectSmsPermissions(context)) return emptyList()
        val manager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            ?: return emptyList()
        return runCatching { manager.activeSubscriptionInfoList.orEmpty() }.getOrDefault(emptyList())
    }

    fun sendDirectSmsViaSubscription(
        context: Context,
        subscriptionId: Int,
        recipient: String,
        body: String
    ): Result<Unit> {
        if (!hasDirectSmsPermissions(context)) {
            return Result.failure(SecurityException("缺少发短信或读取 SIM 卡槽权限"))
        }
        if (recipient.isBlank()) {
            return Result.failure(IllegalArgumentException("收信号码不能为空"))
        }
        return runCatching {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java).createForSubscriptionId(subscriptionId)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            }
            smsManager.sendTextMessage(recipient.trim(), null, body, null, null)
        }
    }

    fun launchUssdDialer(context: Context, ussdCode: String) {
        val clean = ussdCode.trim()
        if (clean.isBlank()) return
        val encoded = Uri.encode(clean)
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "无法打开拨号盘", Toast.LENGTH_SHORT).show() }
    }

    fun launchBankAppWithOptionalFpsCopy(
        context: Context,
        card: CardEntity,
        buddyCard: CardEntity?,
        alreadyUnlockedVault: Boolean = false,
        decryptVault: (String) -> VaultSecret
    ) {
        val hasCandidateVault = (!buddyCard?.vaultSecretJson.isNullOrBlank() && buddyCard?.vaultSecretJson != "{}") ||
            (card.vaultSecretJson.isNotBlank() && card.vaultSecretJson != "{}")

        if (!hasCandidateVault) {
            openBankPackage(context, card.targetAppPackage)
            return
        }

        val copyAndLaunch = {
            val buddyVault = buddyCard?.vaultSecretJson?.let(decryptVault)
            val selfVault = decryptVault(card.vaultSecretJson)
            val fpsToCopy = buddyVault?.fpsId?.takeIf { it.isNotBlank() }
                ?: selfVault.fpsId.takeIf { it.isNotBlank() }
            if (!fpsToCopy.isNullOrBlank()) {
                copySensitiveToClipboard(context, "FPS 收款识别码", fpsToCopy)
            }
            openBankPackage(context, card.targetAppPackage)
        }

        if (alreadyUnlockedVault) {
            copyAndLaunch()
        } else {
            val act = context as? FragmentActivity
            if (act != null && BiometricHelper.canAuthenticate(act)) {
                BiometricHelper.authenticate(
                    activity = act,
                    title = "验证身份以复制收款识别码",
                    subtitle = "取消验证将仅打开目标银行应用而不导出保险箱数据",
                    onSuccess = { copyAndLaunch() },
                    onError = { openBankPackage(context, card.targetAppPackage) }
                )
            } else {
                openBankPackage(context, card.targetAppPackage)
            }
        }
    }

    private fun openBankPackage(context: Context, rawPkg: String) {
        val pkg = rawPkg.trim()
        if (pkg.isBlank()) {
            Toast.makeText(context, "未配置目标银行 App 包名，请手动打开银行 App 操作后回来打卡", Toast.LENGTH_LONG).show()
            return
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            Toast.makeText(context, "本机未安装 $pkg，请手动在网银或备用机操作后打卡", Toast.LENGTH_LONG).show()
        }
    }
}

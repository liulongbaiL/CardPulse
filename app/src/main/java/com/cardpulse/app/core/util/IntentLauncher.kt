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
import android.telephony.SmsManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.domain.model.VaultSecret
import kotlinx.serialization.json.Json
import java.time.LocalDate

object IntentLauncher {
    private val json = Json { ignoreUnknownKeys = true }

    fun copyToClipboard(context: Context, label: String, text: String, toastMessage: String? = null) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        if (!toastMessage.isNullOrBlank()) {
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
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

    fun launchBankAppWithOptionalFpsCopy(context: Context, card: CardEntity, buddyCard: CardEntity?) {
        val buddyVault = buddyCard?.vaultSecretJson?.let { parseVault(it) }
        val selfVault = parseVault(card.vaultSecretJson)
        val fpsToCopy = buddyVault?.fpsId?.takeIf { it.isNotBlank() }
            ?: selfVault.fpsId.takeIf { it.isNotBlank() }

        if (!fpsToCopy.isNullOrBlank()) {
            copyToClipboard(context, "FPS ID", fpsToCopy, "已复制收款识别码：$fpsToCopy")
        }

        val pkg = card.targetAppPackage.trim()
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

    fun parseVault(rawJson: String): VaultSecret {
        if (rawJson.isBlank()) return VaultSecret()
        return runCatching { json.decodeFromString<VaultSecret>(rawJson) }.getOrDefault(VaultSecret())
    }
}

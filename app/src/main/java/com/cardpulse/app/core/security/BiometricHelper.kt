package com.cardpulse.app.core.security

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.util.concurrent.atomic.AtomicBoolean

object BiometricHelper {
    private const val AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private val promptShowing = AtomicBoolean(false)

    val isPromptShowing: Boolean
        get() = promptShowing.get()

    fun canAuthenticate(activity: FragmentActivity): Boolean {
        val manager = BiometricManager.from(activity)
        return manager.canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "验证身份以解锁卡脉保险箱",
        subtitle: String = "仅用于本机解密查看 PIN / PUK / FPS 识别码",
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val manager = BiometricManager.from(activity)
        val status = manager.canAuthenticate(AUTHENTICATORS)
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            // Fail-Closed: NEVER silently unlock when device has no lock screen or hardware is unavailable
            val reason = when (status) {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    "未检测到系统锁屏密码或生物识别，请先在系统设置中启用锁屏保护"
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                    "生物识别硬件暂时不可用，请稍后重试"
                else ->
                    "当前设备环境无法完成安全身份验证 (错误码 $status)"
            }
            Toast.makeText(activity, reason, Toast.LENGTH_LONG).show()
            onError(reason)
            return
        }

        promptShowing.set(true)
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    promptShowing.set(false)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    promptShowing.set(false)
                    onError(errString.toString())
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        runCatching { prompt.authenticate(info) }
            .onFailure {
                promptShowing.set(false)
                onError(it.message ?: "认证启动失败")
            }
    }
}

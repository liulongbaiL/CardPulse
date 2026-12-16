package com.cardpulse.app.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cardpulse.app.MainActivity
import com.cardpulse.app.R
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.PulseHealthStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun ensureNotificationChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val urgentChannel = NotificationChannel(
            CHANNEL_URGENT,
            "保活紧急红线与抢救提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "银行卡防睡眠或电话卡即将到期（7天内与宽限期）强提醒"
        }
        val summaryChannel = NotificationChannel(
            CHANNEL_SUMMARY,
            "临期凑单与本地嗅探提示",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "30 天内可凑单保活卡片摘要与本地动账辅助确认"
        }
        manager.createNotificationChannel(urgentChannel)
        manager.createNotificationChannel(summaryChannel)
    }

    fun scheduleDailyExactAlarm(hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ExactReminderReceiver::class.java).apply {
            action = ACTION_DAILY_ALARM
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQ_DAILY_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val now = LocalDateTime.now()
        var target = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        val triggerMillis = target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
        }
    }

    fun postReminderNotifications(states: List<CardComputedState>) {
        ensureNotificationChannels()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = NotificationManagerCompat.from(context)

        val urgentCards = states.filter {
            it.healthStatus == PulseHealthStatus.URGENT ||
                it.healthStatus == PulseHealthStatus.GRACE_RESCUE ||
                it.healthStatus == PulseHealthStatus.EXPIRED
        }

        urgentCards.take(5).forEach { st ->
            val card = st.card
            val openIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_CARD_ID, card.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                card.id.toInt(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val checkInIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = ACTION_QUICK_CHECKIN
                putExtra(EXTRA_CARD_ID, card.id)
                putExtra(EXTRA_NOTIF_ID, NOTIF_BASE_URGENT + card.id.toInt())
            }
            val checkInPending = PendingIntent.getBroadcast(
                context,
                10_000 + card.id.toInt(),
                checkInIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = when (st.healthStatus) {
                PulseHealthStatus.GRACE_RESCUE -> "【抢救期】${card.title} 剩 ${st.graceRemainingDays} 天可复活"
                PulseHealthStatus.EXPIRED -> "【已逾期】${card.title} 请立即检查状态"
                else -> "【紧急红线】${card.title} 仅剩 ${st.remainingDays} 天"
            }

            val publicRedacted = NotificationCompat.Builder(context, CHANNEL_URGENT)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("卡脉保活紧急提醒")
                .setContentText("您有即将到期的卡片待处理，解锁手机查看详情")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            val notif = NotificationCompat.Builder(context, CHANNEL_URGENT)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(card.recommendedActionText.ifBlank { "点击打开卡脉完成保活操作" })
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicRedacted)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .addAction(0, "已完成打卡", checkInPending)
                .build()

            nm.notify(NOTIF_BASE_URGENT + card.id.toInt(), notif)
        }

        val batchable = states.filter { it.healthStatus == PulseHealthStatus.BATCHABLE }
        if (batchable.isNotEmpty() && urgentCards.isEmpty()) {
            val openIntent = Intent(context, MainActivity::class.java)
            val openPending = PendingIntent.getActivity(
                context,
                REQ_SUMMARY,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val names = batchable.take(3).joinToString("、") { it.card.title }
            val publicSummary = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("卡脉临期凑单提醒")
                .setContentText("您有 ${batchable.size} 张卡片进入临期窗口")
                .build()
            val notif = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("有 ${batchable.size} 张卡片进入 30 天临期凑单窗口")
                .setContentText("$names 等卡片可顺手一并保活")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicSummary)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .build()
            nm.notify(NOTIF_SUMMARY_ID, notif)
        }
    }

    fun postSniffSuggestionNotification(card: CardEntity, keyword: String) {
        ensureNotificationChannels()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val checkInIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_QUICK_CHECKIN
            putExtra(EXTRA_CARD_ID, card.id)
            putExtra(EXTRA_NOTIF_ID, NOTIF_BASE_SNIFF + card.id.toInt())
        }
        val checkInPending = PendingIntent.getBroadcast(
            context,
            20_000 + card.id.toInt(),
            checkInIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicSniff = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("卡脉保活确认")
            .setContentText("解锁手机确认是否顺延卡片保活周期")
            .build()

        val notif = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("检测到【${card.title}】动账/扣费通知")
            .setContentText("命中关键词「$keyword」，是否一键顺延保活周期？")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicSniff)
            .setAutoCancel(true)
            .addAction(0, "一键顺延", checkInPending)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_BASE_SNIFF + card.id.toInt(), notif)
    }

    companion object {
        const val CHANNEL_URGENT = "cardpulse_urgent"
        const val CHANNEL_SUMMARY = "cardpulse_summary"
        const val EXTRA_CARD_ID = "extra_card_id"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val ACTION_DAILY_ALARM = "com.cardpulse.app.ACTION_DAILY_ALARM"
        const val ACTION_QUICK_CHECKIN = "com.cardpulse.app.ACTION_QUICK_CHECKIN"
        private const val REQ_DAILY_ALARM = 1001
        private const val REQ_SUMMARY = 1002
        private const val NOTIF_SUMMARY_ID = 2001
        private const val NOTIF_BASE_URGENT = 3000
        private const val NOTIF_BASE_SNIFF = 5000
    }
}

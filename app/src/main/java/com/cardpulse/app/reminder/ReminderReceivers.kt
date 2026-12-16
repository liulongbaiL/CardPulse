package com.cardpulse.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.glance.appwidget.updateAll
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.data.local.dao.CarrierLocationDao
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.repository.CardRepository
import com.cardpulse.app.domain.usecase.CardStateMapper
import com.cardpulse.app.widget.PulseGlanceWidget
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ExactReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var cardRepository: CardRepository
    @Inject lateinit var locationDao: CarrierLocationDao
    @Inject lateinit var prefsRepo: UserPreferencesRepository
    @Inject lateinit var alarmScheduler: AlarmScheduler

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AlarmScheduler.ACTION_DAILY_ALARM) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = prefsRepo.preferencesFlow.first()
                val cards = cardRepository.getActiveCards()
                val locations = locationDao.getAll()
                val states = CardStateMapper.mapAll(cards, locations, prefs)
                alarmScheduler.postReminderNotifications(states)
                alarmScheduler.scheduleDailyExactAlarm(prefs.reminderHour, prefs.reminderMinute)
                runCatching { PulseGlanceWidget().updateAll(context) }
            } finally {
                pending.finish()
            }
        }
    }
}

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {
    @Inject lateinit var prefsRepo: UserPreferencesRepository
    @Inject lateinit var alarmScheduler: AlarmScheduler

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = prefsRepo.preferencesFlow.first()
                alarmScheduler.scheduleDailyExactAlarm(prefs.reminderHour, prefs.reminderMinute)
                DailyPulseWorker.enqueuePeriodic(context)
            } finally {
                pending.finish()
            }
        }
    }
}

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {
    @Inject lateinit var cardRepository: CardRepository

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AlarmScheduler.ACTION_QUICK_CHECKIN) return
        val cardId = intent.getLongExtra(AlarmScheduler.EXTRA_CARD_ID, -1L)
        val notifId = intent.getIntExtra(AlarmScheduler.EXTRA_NOTIF_ID, -1)
        if (cardId <= 0L) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val card = cardRepository.getCardById(cardId)
                if (card != null) {
                    val action = if (card.cardType == CardType.SIM_CARD) ActionType.SMS_OUT else ActionType.TRANSFER_OUT
                    cardRepository.performCheckIn(cardId = cardId, actionType = action, note = "通知栏快捷打卡")
                    runCatching { PulseGlanceWidget().updateAll(context) }
                }
                if (notifId > 0) {
                    NotificationManagerCompat.from(context).cancel(notifId)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

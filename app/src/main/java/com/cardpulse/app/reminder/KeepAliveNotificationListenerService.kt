package com.cardpulse.app.reminder

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.data.repository.CardRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class KeepAliveNotificationListenerService : NotificationListenerService() {

    @Inject lateinit var cardRepository: CardRepository
    @Inject lateinit var prefsRepo: UserPreferencesRepository
    @Inject lateinit var alarmScheduler: AlarmScheduler

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val combined = "$title $text"
        if (combined.isBlank()) return

        serviceScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            if (!prefs.notificationSniffEnabled) return@launch

            val activeCards = cardRepository.getActiveCards()
            for (card in activeCards) {
                val pkgMatch = card.targetAppPackage.isNotBlank() && sbn.packageName == card.targetAppPackage
                val keywords = card.sniffKeywords
                    .split(",", "，")
                    .map { it.trim() }
                    .filter { it.length >= 2 }

                val matchedKeyword = keywords.firstOrNull { kw ->
                    combined.contains(kw, ignoreCase = true)
                }

                if (matchedKeyword != null && (pkgMatch || keywords.size >= 2)) {
                    val recorded = cardRepository.recordSniffIfNotRecent(card.id, matchedKeyword)
                    if (recorded) {
                        alarmScheduler.postSniffSuggestionNotification(card, matchedKeyword)
                    }
                    break
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}

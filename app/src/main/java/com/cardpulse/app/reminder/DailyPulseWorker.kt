package com.cardpulse.app.reminder

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.data.local.dao.CarrierLocationDao
import com.cardpulse.app.data.repository.CardRepository
import com.cardpulse.app.domain.usecase.CardStateMapper
import com.cardpulse.app.widget.PulseGlanceWidget
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

@HiltWorker
class DailyPulseWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val cardRepository: CardRepository,
    private val locationDao: CarrierLocationDao,
    private val prefsRepo: UserPreferencesRepository,
    private val alarmScheduler: AlarmScheduler
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = prefsRepo.preferencesFlow.first()
        val cards = cardRepository.getActiveCards()
        val locations = locationDao.getAll()
        val states = CardStateMapper.mapAll(cards, locations, prefs)

        alarmScheduler.postReminderNotifications(states)
        alarmScheduler.scheduleDailyExactAlarm(prefs.reminderHour, prefs.reminderMinute)
        runCatching { PulseGlanceWidget().updateAll(applicationContext) }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK = "cardpulse_daily_pulse_worker"

        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyPulseWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

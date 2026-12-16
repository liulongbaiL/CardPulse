package com.cardpulse.app.reminder

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.cardpulse.app.data.local.dao.CardDao
import com.cardpulse.app.data.local.entity.CardEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SystemCalendarSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cardDao: CardDao
) {
    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun syncAllActiveCards(maskTitles: Boolean = true): Result<Int> {
        if (!hasCalendarPermission()) {
            return Result.failure(SecurityException("未授予系统日历读写权限"))
        }
        return runCatching {
            val calendarId = getOrCreateLocalCalendarId()
            val activeCards = cardDao.getActiveCards()
            var synced = 0
            for (card in activeCards) {
                val newEventId = upsertCardEvent(calendarId, card, maskTitles)
                if (newEventId != null && newEventId != card.calendarEventId) {
                    cardDao.update(card.copy(calendarEventId = newEventId))
                }
                if (newEventId != null) synced++
            }
            synced
        }
    }

    private fun getOrCreateLocalCalendarId(): Long {
        val resolver = context.contentResolver
        val projection = arrayOf(CalendarContract.Calendars._ID)
        val selection = "${CalendarContract.Calendars.ACCOUNT_NAME} = ? AND ${CalendarContract.Calendars.ACCOUNT_TYPE} = ?"
        val args = arrayOf(ACCOUNT_NAME, CalendarContract.ACCOUNT_TYPE_LOCAL)

        resolver.query(CalendarContract.Calendars.CONTENT_URI, projection, selection, args, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getLong(0)
            }
        }

        val uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT_NAME)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            .build()

        val values = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, ACCOUNT_NAME)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(CalendarContract.Calendars.NAME, "CardPulseLocal")
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, "卡脉保活日历")
            put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFF0B57D0.toInt())
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, ACCOUNT_NAME)
            put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, TimeZone.getDefault().id)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
        }
        val inserted: Uri = resolver.insert(uri, values)
            ?: error("无法创建本地保活日历账户")
        return ContentUris.parseId(inserted)
    }

    private fun upsertCardEvent(calendarId: Long, card: CardEntity, maskTitles: Boolean): Long? {
        val resolver = context.contentResolver
        val dueDate = LocalDate.ofEpochDay(card.nextDueEpochDay)
        val startMillis = dueDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val endMillis = dueDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val displayTitle = if (maskTitles) {
            "【卡脉保活】卡片 #${card.id} (${card.regionCode})"
        } else {
            "【保活红线】${card.title}"
        }
        val displayDesc = if (maskTitles) {
            "已启用日历隐私脱敏保护，请打开卡脉 App 查看具体银行或手机号及操作详情。"
        } else {
            "卡脉自动同步：请完成保活操作（${card.recommendedActionText.ifBlank { "转账或发短信保活" }}）。"
        }

        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, displayTitle)
            put(CalendarContract.Events.DESCRIPTION, displayDesc)
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.ALL_DAY, 1)
            put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
        }

        if (card.calendarEventId != null) {
            val updateUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, card.calendarEventId)
            val rows = runCatching { resolver.update(updateUri, values, null, null) }.getOrDefault(0)
            if (rows > 0) return card.calendarEventId
        }

        val insertedUri = resolver.insert(CalendarContract.Events.CONTENT_URI, values) ?: return null
        val eventId = ContentUris.parseId(insertedUri)

        // Attach 7-day and 2-day native system calendar alarms
        listOf(7 * 24 * 60, 2 * 24 * 60).forEach { minutes ->
            val reminderValues = ContentValues().apply {
                put(CalendarContract.Reminders.EVENT_ID, eventId)
                put(CalendarContract.Reminders.MINUTES, minutes)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            runCatching { resolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues) }
        }
        return eventId
    }

    companion object {
        private const val ACCOUNT_NAME = "CardPulse Local"
    }
}

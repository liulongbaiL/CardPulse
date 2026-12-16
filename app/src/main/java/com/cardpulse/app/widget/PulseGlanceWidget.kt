package com.cardpulse.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.cardpulse.app.MainActivity
import com.cardpulse.app.core.datastore.UserPreferences
import com.cardpulse.app.core.datastore.UserPreferencesRepository
import com.cardpulse.app.data.local.dao.CardDao
import com.cardpulse.app.data.local.dao.CarrierLocationDao
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.usecase.CardStateMapper
import com.cardpulse.app.reminder.AlarmScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun cardDao(): CardDao
    fun locationDao(): CarrierLocationDao
    fun prefsRepo(): UserPreferencesRepository
}

class PulseGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val prefs = runCatching { entryPoint.prefsRepo().preferencesFlow.first() }.getOrDefault(UserPreferences())
        val cards = runCatching { entryPoint.cardDao().getActiveCards() }.getOrDefault(emptyList())
        val locs = runCatching { entryPoint.locationDao().getAll() }.getOrDefault(emptyList())
        val top3 = CardStateMapper.mapAll(cards, locs, prefs).take(3)

        provideContent {
            GlanceTheme {
                WidgetBody(context, top3, maskNames = prefs.requireAppBiometricLock)
            }
        }
    }

    @Composable
    private fun WidgetBody(context: Context, items: List<CardComputedState>, maskNames: Boolean) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(24.dp)
                .background(GlanceTheme.colors.surface)
                .padding(14.dp)
                .clickable(actionStartActivity(Intent(context, MainActivity::class.java)))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = GlanceModifier.fillMaxWidth()
            ) {
                Text(
                    text = "卡脉 · 近期保活",
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                )
            }
            Spacer(modifier = GlanceModifier.height(8.dp))

            if (items.isEmpty()) {
                Text(
                    text = "全部卡片健康运行中",
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp)
                )
            } else {
                items.forEach { state ->
                    val intent = Intent(context, MainActivity::class.java).apply {
                        putExtra(AlarmScheduler.EXTRA_CARD_ID, state.card.id)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clickable(actionStartActivity(intent))
                    ) {
                        val displayName = if (maskNames) "已保护卡片 (${state.card.regionCode})" else state.card.title
                        Text(
                            text = displayName,
                            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        val daysText = if (state.remainingDays < 0) "逾${-state.remainingDays}天" else "剩${state.remainingDays}天"
                        Text(
                            text = daysText,
                            style = TextStyle(
                                color = if (state.remainingDays <= 7) GlanceTheme.colors.error else GlanceTheme.colors.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

class PulseGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PulseGlanceWidget()
}

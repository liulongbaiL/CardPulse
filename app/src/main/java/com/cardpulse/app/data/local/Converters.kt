package com.cardpulse.app.data.local

import androidx.room.TypeConverter
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.LocationCategory
import com.cardpulse.app.data.local.entity.QuotaPeriodUnit
import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.data.local.entity.SmsSendMode
import com.cardpulse.app.data.local.entity.TopUpExtendMode

class Converters {
    @TypeConverter fun fromCardType(v: CardType): String = v.name
    @TypeConverter fun toCardType(v: String): CardType = CardType.valueOf(v)

    @TypeConverter fun fromLocationCategory(v: LocationCategory): String = v.name
    @TypeConverter fun toLocationCategory(v: String): LocationCategory = LocationCategory.valueOf(v)

    @TypeConverter fun fromRuleModel(v: RuleModel): String = v.name
    @TypeConverter fun toRuleModel(v: String): RuleModel = RuleModel.valueOf(v)

    @TypeConverter fun fromTopUpExtendMode(v: TopUpExtendMode): String = v.name
    @TypeConverter fun toTopUpExtendMode(v: String): TopUpExtendMode = TopUpExtendMode.valueOf(v)

    @TypeConverter fun fromQuotaPeriodUnit(v: QuotaPeriodUnit): String = v.name
    @TypeConverter fun toQuotaPeriodUnit(v: String): QuotaPeriodUnit = QuotaPeriodUnit.valueOf(v)

    @TypeConverter fun fromSmsSendMode(v: SmsSendMode): String = v.name
    @TypeConverter fun toSmsSendMode(v: String): SmsSendMode = SmsSendMode.valueOf(v)

    @TypeConverter fun fromActionType(v: ActionType): String = v.name
    @TypeConverter fun toActionType(v: String): ActionType = ActionType.valueOf(v)
}

package com.cardpulse.app.data.local.entity

import kotlinx.serialization.Serializable

@Serializable
enum class CardType {
    BANK_CARD,
    SIM_CARD
}

@Serializable
enum class LocationCategory {
    THIS_PHONE_SIM,
    THIS_PHONE_ESIM,
    ESIM_CHIP_READER,
    SPARE_PHONE,
    DRAWER_BINDER
}

@Serializable
enum class RuleModel {
    ROLLING_WINDOW,
    TOPUP_EXPIRY,
    PERIOD_QUOTA,
    STATIC_MILESTONE
}

@Serializable
enum class TopUpExtendMode {
    FROM_ACTION_DATE,
    FROM_CURRENT_EXPIRY
}

@Serializable
enum class QuotaPeriodUnit {
    CALENDAR_MONTH,
    CALENDAR_YEAR,
    ANNIVERSARY_YEAR
}

@Serializable
enum class SmsSendMode {
    SYSTEM_INTENT,
    DIRECT_SUBSCRIPTION
}

@Serializable
enum class ActionType {
    SMS_OUT,
    CALL_OUT,
    DATA_USE,
    TOP_UP,
    TRANSFER_OUT,
    TRANSFER_IN,
    CARD_SWIPE,
    MANUAL_CHECK
}

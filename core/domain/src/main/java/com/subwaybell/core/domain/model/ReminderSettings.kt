package com.subwaybell.core.domain.model

data class ReminderSettings(
    val advanceStationCount: Int,
    val transferAlertMode: AlertMode,
    val destinationAlertMode: AlertMode,
    val enableTransferLocationCorrection: Boolean,
    val enableDestinationLocationCorrection: Boolean,
    val calendarMode: CalendarMode,
    val locationTickSeconds: Int,
) {
    companion object {
        fun default() = ReminderSettings(
            advanceStationCount = 1,
            transferAlertMode = AlertMode.Vibrate,
            destinationAlertMode = AlertMode.Sound,
            enableTransferLocationCorrection = true,
            enableDestinationLocationCorrection = true,
            calendarMode = CalendarMode.Auto,
            locationTickSeconds = 15,
        )
    }
}

enum class AlertMode {
    Vibrate,
    Sound,
}

enum class CalendarMode {
    Auto,
    Workday,
    Weekend,
    Holiday,
    Special,
}

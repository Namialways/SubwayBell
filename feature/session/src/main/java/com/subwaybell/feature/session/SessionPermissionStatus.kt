package com.subwaybell.feature.session

data class SessionPermissionStatus(
    val fineLocationGranted: Boolean,
    val backgroundLocationGranted: Boolean,
    val notificationsGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
) {
    val blockingIssues: Set<SessionPermissionIssue>
        get() = buildSet {
            if (!fineLocationGranted) add(SessionPermissionIssue.FineLocation)
            if (!notificationsGranted) add(SessionPermissionIssue.Notifications)
        }

    val warnings: Set<SessionPermissionIssue>
        get() = buildSet {
            if (!backgroundLocationGranted) add(SessionPermissionIssue.BackgroundLocation)
            if (!ignoringBatteryOptimizations) add(SessionPermissionIssue.BatteryOptimization)
        }

    val canStartWhileVisible: Boolean
        get() = blockingIssues.isEmpty()

    val canStartFromBackground: Boolean
        get() = canStartWhileVisible && backgroundLocationGranted
}

enum class SessionPermissionIssue {
    FineLocation,
    Notifications,
    BackgroundLocation,
    BatteryOptimization,
}

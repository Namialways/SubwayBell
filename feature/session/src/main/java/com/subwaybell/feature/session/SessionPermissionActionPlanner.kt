package com.subwaybell.feature.session

data class SessionPermissionPrompt(
    val title: String,
    val description: String,
    val actionLabel: String,
    val action: SessionPermissionAction,
    val required: Boolean,
)

enum class SessionPermissionAction {
    RequestRequiredRuntimePermissions,
    RequestBackgroundLocation,
    RequestBatteryOptimizationExemption,
}

class SessionPermissionActionPlanner {
    fun plan(status: SessionPermissionStatus): List<SessionPermissionPrompt> = buildList {
        if (status.blockingIssues.isNotEmpty()) {
            add(
                SessionPermissionPrompt(
                    title = "Required permissions",
                    description = "${status.blockingIssues.requiredLabel()} are required before starting a route.",
                    actionLabel = "Grant required",
                    action = SessionPermissionAction.RequestRequiredRuntimePermissions,
                    required = true,
                ),
            )
        }
        if (SessionPermissionIssue.BackgroundLocation in status.warnings) {
            add(
                SessionPermissionPrompt(
                    title = "Background location",
                    description = "Allow background location so correction can continue while the screen is off.",
                    actionLabel = "Grant background",
                    action = SessionPermissionAction.RequestBackgroundLocation,
                    required = false,
                ),
            )
        }
        if (SessionPermissionIssue.BatteryOptimization in status.warnings) {
            add(
                SessionPermissionPrompt(
                    title = "Battery optimization",
                    description = "Exempt the app from battery optimization to reduce missed reminders.",
                    actionLabel = "Open battery settings",
                    action = SessionPermissionAction.RequestBatteryOptimizationExemption,
                    required = false,
                ),
            )
        }
    }

    private fun Set<SessionPermissionIssue>.requiredLabel(): String =
        map { issue ->
            when (issue) {
                SessionPermissionIssue.FineLocation -> "precise location"
                SessionPermissionIssue.Notifications -> "notifications"
                SessionPermissionIssue.BackgroundLocation -> "background location"
                SessionPermissionIssue.BatteryOptimization -> "battery optimization"
            }
        }.joinHumanReadable()

    private fun List<String>.joinHumanReadable(): String =
        when (size) {
            0 -> ""
            1 -> single().replaceFirstChar { it.uppercase() }
            2 -> "${this[0].replaceFirstChar { it.uppercase() }} and ${this[1]}"
            else -> dropLast(1).joinToString(separator = ", ") { it.replaceFirstChar { char -> char.uppercase() } } +
                ", and ${last()}"
        }
}

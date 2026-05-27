package com.subwaybell.feature.session

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionPermissionActionPlannerTest {
    @Test
    fun plansRequiredPermissionPromptBeforeWarnings() {
        val status = SessionPermissionStatus(
            fineLocationGranted = false,
            backgroundLocationGranted = false,
            notificationsGranted = false,
            ignoringBatteryOptimizations = false,
        )

        val prompts = SessionPermissionActionPlanner().plan(status)

        assertEquals(
            listOf(
                SessionPermissionPrompt(
                    title = "Required permissions",
                    description = "Precise location and notifications are required before starting a route.",
                    actionLabel = "Grant required",
                    action = SessionPermissionAction.RequestRequiredRuntimePermissions,
                    required = true,
                ),
                SessionPermissionPrompt(
                    title = "Background location",
                    description = "Allow background location so correction can continue while the screen is off.",
                    actionLabel = "Grant background",
                    action = SessionPermissionAction.RequestBackgroundLocation,
                    required = false,
                ),
                SessionPermissionPrompt(
                    title = "Battery optimization",
                    description = "Exempt the app from battery optimization to reduce missed reminders.",
                    actionLabel = "Open battery settings",
                    action = SessionPermissionAction.RequestBatteryOptimizationExemption,
                    required = false,
                ),
            ),
            prompts,
        )
    }

    @Test
    fun returnsNoPromptsWhenAllPermissionsAreReady() {
        val status = SessionPermissionStatus(
            fineLocationGranted = true,
            backgroundLocationGranted = true,
            notificationsGranted = true,
            ignoringBatteryOptimizations = true,
        )

        val prompts = SessionPermissionActionPlanner().plan(status)

        assertEquals(emptyList<SessionPermissionPrompt>(), prompts)
    }

    @Test
    fun describesSingleMissingRequiredPermission() {
        val status = SessionPermissionStatus(
            fineLocationGranted = true,
            backgroundLocationGranted = true,
            notificationsGranted = false,
            ignoringBatteryOptimizations = true,
        )

        val prompts = SessionPermissionActionPlanner().plan(status)

        assertEquals(
            SessionPermissionPrompt(
                title = "Required permissions",
                description = "Notifications are required before starting a route.",
                actionLabel = "Grant required",
                action = SessionPermissionAction.RequestRequiredRuntimePermissions,
                required = true,
            ),
            prompts.single(),
        )
    }
}

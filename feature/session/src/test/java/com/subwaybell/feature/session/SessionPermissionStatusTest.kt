package com.subwaybell.feature.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPermissionStatusTest {
    @Test
    fun notificationAndForegroundLocationAreRequiredToStartWhileVisible() {
        val deniedLocation = SessionPermissionStatus(
            fineLocationGranted = false,
            backgroundLocationGranted = true,
            notificationsGranted = true,
            ignoringBatteryOptimizations = true,
        )
        val deniedNotifications = deniedLocation.copy(
            fineLocationGranted = true,
            notificationsGranted = false,
        )

        assertFalse(deniedLocation.canStartWhileVisible)
        assertFalse(deniedNotifications.canStartWhileVisible)
    }

    @Test
    fun backgroundLocationOnlyControlsBackgroundStartReadiness() {
        val status = SessionPermissionStatus(
            fineLocationGranted = true,
            backgroundLocationGranted = false,
            notificationsGranted = true,
            ignoringBatteryOptimizations = false,
        )

        assertTrue(status.canStartWhileVisible)
        assertFalse(status.canStartFromBackground)
        assertTrue(SessionPermissionIssue.BackgroundLocation in status.warnings)
        assertTrue(SessionPermissionIssue.BatteryOptimization in status.warnings)
    }
}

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
                    title = "必要权限",
                    description = "开始路线前需要开启精确定位和通知权限。",
                    actionLabel = "授权必要权限",
                    action = SessionPermissionAction.RequestRequiredRuntimePermissions,
                    required = true,
                ),
                SessionPermissionPrompt(
                    title = "后台定位",
                    description = "允许后台定位，锁屏后仍可进行关键站点纠偏。",
                    actionLabel = "授权后台定位",
                    action = SessionPermissionAction.RequestBackgroundLocation,
                    required = false,
                ),
                SessionPermissionPrompt(
                    title = "电池优化",
                    description = "将应用加入电池优化豁免，降低提醒被系统中断的概率。",
                    actionLabel = "打开电池设置",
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
                title = "必要权限",
                description = "开始路线前需要开启通知权限。",
                actionLabel = "授权必要权限",
                action = SessionPermissionAction.RequestRequiredRuntimePermissions,
                required = true,
            ),
            prompts.single(),
        )
    }
}

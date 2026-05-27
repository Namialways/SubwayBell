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
                    title = "必要权限",
                    description = "开始路线前需要开启${status.blockingIssues.requiredLabel()}。",
                    actionLabel = "授权必要权限",
                    action = SessionPermissionAction.RequestRequiredRuntimePermissions,
                    required = true,
                ),
            )
        }
        if (SessionPermissionIssue.BackgroundLocation in status.warnings) {
            add(
                SessionPermissionPrompt(
                    title = "后台定位",
                    description = "允许后台定位，锁屏后仍可进行关键站点纠偏。",
                    actionLabel = "授权后台定位",
                    action = SessionPermissionAction.RequestBackgroundLocation,
                    required = false,
                ),
            )
        }
        if (SessionPermissionIssue.BatteryOptimization in status.warnings) {
            add(
                SessionPermissionPrompt(
                    title = "电池优化",
                    description = "将应用加入电池优化豁免，降低提醒被系统中断的概率。",
                    actionLabel = "打开电池设置",
                    action = SessionPermissionAction.RequestBatteryOptimizationExemption,
                    required = false,
                ),
            )
        }
    }

    private fun Set<SessionPermissionIssue>.requiredLabel(): String =
        map { issue ->
            when (issue) {
                SessionPermissionIssue.FineLocation -> "精确定位"
                SessionPermissionIssue.Notifications -> "通知权限"
                SessionPermissionIssue.BackgroundLocation -> "后台定位"
                SessionPermissionIssue.BatteryOptimization -> "电池优化"
            }
        }.joinHumanReadable()

    private fun List<String>.joinHumanReadable(): String =
        when (size) {
            0 -> ""
            1 -> single()
            2 -> "${this[0]}和${this[1]}"
            else -> dropLast(1).joinToString(separator = "、") + "和${last()}"
        }
}

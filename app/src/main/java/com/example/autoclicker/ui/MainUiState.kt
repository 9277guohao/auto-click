package com.example.autoclicker.ui

import com.example.autoclicker.data.model.IntervalMode

data class MainUiState(
    val targetX: Int? = null,
    val targetY: Int? = null,
    val intervalMode: IntervalMode = IntervalMode.FIXED,
    val intervalMs: Long = 300L,
    val randomMinIntervalMs: Long = 2000L,
    val randomMaxIntervalMs: Long = 5000L,
    val isRunning: Boolean = false,
    val clickCount: Long = 0L,
    val lastExecutedAt: Long? = null,
    val isOverlayVisible: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasAccessibilityPermission: Boolean = false,
) {
    val hasSavedCoordinate: Boolean
        get() = targetX != null && targetY != null

    val statusLabel: String
        get() = when {
            isRunning -> "运行中"
            !hasAccessibilityPermission -> "等待无障碍权限"
            !hasSavedCoordinate -> "等待记录坐标"
            else -> "已暂停"
        }
}

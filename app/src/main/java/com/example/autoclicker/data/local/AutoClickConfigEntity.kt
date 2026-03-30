package com.example.autoclicker.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.autoclicker.data.model.AutoClickConfig
import com.example.autoclicker.data.model.IntervalMode

@Entity(tableName = "auto_click_config")
data class AutoClickConfigEntity(
    @PrimaryKey
    val id: Int = AutoClickConfig.DEFAULT_ID,
    val targetX: Int? = null,
    val targetY: Int? = null,
    val intervalMode: String = AutoClickConfig.DEFAULT_INTERVAL_MODE.name,
    val intervalMs: Long = AutoClickConfig.DEFAULT_FIXED_INTERVAL_MS,
    val randomMinIntervalMs: Long = AutoClickConfig.DEFAULT_RANDOM_MIN_INTERVAL_MS,
    val randomMaxIntervalMs: Long = AutoClickConfig.DEFAULT_RANDOM_MAX_INTERVAL_MS,
    val isRunning: Boolean = false,
    val clickCount: Long = 0L,
    val lastExecutedAt: Long? = null,
)

fun AutoClickConfigEntity.toModel(): AutoClickConfig = AutoClickConfig(
    id = id,
    targetX = targetX,
    targetY = targetY,
    intervalMode = IntervalMode.fromStorage(intervalMode),
    intervalMs = intervalMs,
    randomMinIntervalMs = randomMinIntervalMs,
    randomMaxIntervalMs = randomMaxIntervalMs,
    isRunning = isRunning,
    clickCount = clickCount,
    lastExecutedAt = lastExecutedAt,
)

fun AutoClickConfig.toEntity(): AutoClickConfigEntity = AutoClickConfigEntity(
    id = id,
    targetX = targetX,
    targetY = targetY,
    intervalMode = intervalMode.name,
    intervalMs = intervalMs,
    randomMinIntervalMs = randomMinIntervalMs,
    randomMaxIntervalMs = randomMaxIntervalMs,
    isRunning = isRunning,
    clickCount = clickCount,
    lastExecutedAt = lastExecutedAt,
)

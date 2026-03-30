package com.example.autoclicker.data.model

enum class IntervalMode {
    FIXED,
    RANDOM,
    ;

    companion object {
        fun fromStorage(rawValue: String?): IntervalMode =
            entries.firstOrNull { it.name == rawValue } ?: FIXED
    }
}

/**
 * 单行配置模型。
 * MVP 版本只维护一个任务配置，因此不引入更复杂的任务表结构。
 */
data class AutoClickConfig(
    val id: Int = DEFAULT_ID,
    val targetX: Int? = null,
    val targetY: Int? = null,
    val intervalMode: IntervalMode = DEFAULT_INTERVAL_MODE,
    val intervalMs: Long = DEFAULT_FIXED_INTERVAL_MS,
    val randomMinIntervalMs: Long = DEFAULT_RANDOM_MIN_INTERVAL_MS,
    val randomMaxIntervalMs: Long = DEFAULT_RANDOM_MAX_INTERVAL_MS,
    val isRunning: Boolean = false,
    val clickCount: Long = 0L,
    val lastExecutedAt: Long? = null,
) {
    companion object {
        const val DEFAULT_ID = 1
        val DEFAULT_INTERVAL_MODE = IntervalMode.FIXED
        const val DEFAULT_FIXED_INTERVAL_MS = 300L
        const val DEFAULT_RANDOM_MIN_INTERVAL_MS = 2000L
        const val DEFAULT_RANDOM_MAX_INTERVAL_MS = 5000L
    }
}

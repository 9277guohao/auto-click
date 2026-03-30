package com.example.autoclicker.service

import com.example.autoclicker.data.repository.SettingsRepository
import com.example.autoclicker.data.model.AutoClickConfig
import com.example.autoclicker.data.model.IntervalMode
import com.example.autoclicker.di.IoDispatcher
import com.example.autoclicker.util.AccessibilityBridge
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 负责以固定频率执行单点点击循环。
 * 复杂脚本调度、任务编排、重试策略都留给后续版本。
 */
@Singleton
class ClickLoopManager @Inject constructor(
    private val settingsRepository: SettingsRepository,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var loopJob: Job? = null

    fun start() {
        if (loopJob?.isActive == true) return

        loopJob = scope.launch {
            settingsRepository.ensureInitialized()
            settingsRepository.setRunning(true)

            while (isActive) {
                val config = settingsRepository.getConfig()
                val targetX = config.targetX
                val targetY = config.targetY

                if (targetX == null || targetY == null) {
                    settingsRepository.setRunning(false)
                    break
                }

                if (AccessibilityBridge.isConnected.value) {
                    val clicked = AccessibilityBridge.performClick(
                        x = targetX,
                        y = targetY,
                    )
                    if (clicked) {
                        settingsRepository.recordClick(System.currentTimeMillis())
                    }
                }

                delay(resolveDelayMs(config))
            }
        }
    }

    fun pause() {
        val activeJob = loopJob
        loopJob = null
        activeJob?.cancel()
        scope.launch {
            settingsRepository.setRunning(false)
        }
    }

    private fun resolveDelayMs(config: AutoClickConfig): Long {
        return when (config.intervalMode) {
            IntervalMode.FIXED -> config.intervalMs.coerceAtLeast(1L)
            IntervalMode.RANDOM -> {
                val minInterval = config.randomMinIntervalMs.coerceAtLeast(1L)
                val maxInterval = config.randomMaxIntervalMs.coerceAtLeast(minInterval)
                if (minInterval == maxInterval) {
                    minInterval
                } else {
                    Random.nextLong(minInterval, maxInterval + 1L)
                }
            }
        }
    }
}

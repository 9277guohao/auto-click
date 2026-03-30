package com.example.autoclicker.data.repository

import com.example.autoclicker.data.local.AutoClickConfigDao
import com.example.autoclicker.data.local.AutoClickConfigEntity
import com.example.autoclicker.data.local.toModel
import com.example.autoclicker.data.model.AutoClickConfig
import com.example.autoclicker.data.model.IntervalMode
import com.example.autoclicker.di.IoDispatcher
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class SettingsRepository @Inject constructor(
    private val dao: AutoClickConfigDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    val configFlow: Flow<AutoClickConfig> = dao.observeSingleConfig().map { entity ->
        (entity ?: defaultEntity()).toModel()
    }

    suspend fun ensureInitialized() = withContext(ioDispatcher) {
        if (dao.getById(AutoClickConfig.DEFAULT_ID) == null) {
            dao.upsert(defaultEntity())
        }
    }

    suspend fun getConfig(): AutoClickConfig = withContext(ioDispatcher) {
        (dao.getById(AutoClickConfig.DEFAULT_ID) ?: defaultEntity()).toModel()
    }

    suspend fun updateTargetPosition(x: Int, y: Int) {
        updateConfig { copy(targetX = x, targetY = y) }
    }

    suspend fun updateInterval(intervalMs: Long) {
        updateConfig {
            copy(
                intervalMode = IntervalMode.FIXED.name,
                intervalMs = intervalMs,
            )
        }
    }

    suspend fun updateIntervalMode(intervalMode: IntervalMode) {
        updateConfig { copy(intervalMode = intervalMode.name) }
    }

    suspend fun updateRandomInterval(minIntervalMs: Long, maxIntervalMs: Long) {
        updateConfig {
            copy(
                intervalMode = IntervalMode.RANDOM.name,
                randomMinIntervalMs = minIntervalMs,
                randomMaxIntervalMs = maxIntervalMs,
            )
        }
    }

    suspend fun setRunning(isRunning: Boolean) {
        updateConfig { copy(isRunning = isRunning) }
    }

    suspend fun recordClick(executedAt: Long) {
        updateConfig {
            copy(
                isRunning = true,
                clickCount = clickCount + 1,
                lastExecutedAt = executedAt,
            )
        }
    }

    private suspend fun updateConfig(
        transform: AutoClickConfigEntity.() -> AutoClickConfigEntity,
    ) = withContext(ioDispatcher) {
        val current = dao.getById(AutoClickConfig.DEFAULT_ID) ?: defaultEntity()
        dao.upsert(current.transform())
    }

    private fun defaultEntity(): AutoClickConfigEntity = AutoClickConfigEntity()
}

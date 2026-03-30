package com.example.autoclicker.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.autoclicker.data.model.IntervalMode
import com.example.autoclicker.data.repository.SettingsRepository
import com.example.autoclicker.overlay.OverlayController
import com.example.autoclicker.overlay.OverlayService
import com.example.autoclicker.service.AutoClickForegroundService
import com.example.autoclicker.util.PermissionHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val overlayPermissionFlow = MutableStateFlow(false)
    private val accessibilityPermissionFlow = MutableStateFlow(false)
    private val messageFlow = MutableSharedFlow<String>()

    val messages = messageFlow.asSharedFlow()

    val uiState = combine(
        settingsRepository.configFlow,
        overlayPermissionFlow,
        accessibilityPermissionFlow,
        OverlayController.isShown,
    ) { config, hasOverlayPermission, hasAccessibilityPermission, isOverlayVisible ->
        MainUiState(
            targetX = config.targetX,
            targetY = config.targetY,
            intervalMode = config.intervalMode,
            intervalMs = config.intervalMs,
            randomMinIntervalMs = config.randomMinIntervalMs,
            randomMaxIntervalMs = config.randomMaxIntervalMs,
            isRunning = config.isRunning,
            clickCount = config.clickCount,
            lastExecutedAt = config.lastExecutedAt,
            isOverlayVisible = isOverlayVisible,
            hasOverlayPermission = hasOverlayPermission,
            hasAccessibilityPermission = hasAccessibilityPermission,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            settingsRepository.ensureInitialized()
        }
        refreshPermissionState()
    }

    fun refreshPermissionState() {
        overlayPermissionFlow.value = PermissionHelper.canDrawOverlays(appContext)
        accessibilityPermissionFlow.value = PermissionHelper.isAccessibilityServiceEnabled(appContext)
    }

    fun updateIntervalMode(intervalMode: IntervalMode) {
        viewModelScope.launch {
            settingsRepository.updateIntervalMode(intervalMode)
        }
    }

    fun submitFixedIntervalInput(rawValue: String) {
        viewModelScope.launch {
            val trimmed = rawValue.trim()
            val intervalMs = trimmed.toLongOrNull()

            when {
                trimmed.isEmpty() -> {
                    messageFlow.emit("请输入点击间隔，单位为毫秒。")
                }

                intervalMs == null -> {
                    messageFlow.emit("点击间隔必须是数字，例如 100 或 3000。")
                }

                intervalMs <= 0L -> {
                    messageFlow.emit("点击间隔必须大于 0 毫秒。")
                }

                else -> {
                    settingsRepository.updateInterval(intervalMs)
                    messageFlow.emit("定时间隔已更新为 ${intervalMs} ms。")
                }
            }
        }
    }

    fun submitRandomIntervalInput(minRawValue: String, maxRawValue: String) {
        viewModelScope.launch {
            val minIntervalMs = minRawValue.trim().toLongOrNull()
            val maxIntervalMs = maxRawValue.trim().toLongOrNull()

            when {
                minRawValue.trim().isEmpty() || maxRawValue.trim().isEmpty() -> {
                    messageFlow.emit("请输入随机点击的最小和最大间隔，单位为毫秒。")
                }

                minIntervalMs == null || maxIntervalMs == null -> {
                    messageFlow.emit("随机间隔必须是数字，例如 2000 和 5000。")
                }

                minIntervalMs <= 0L || maxIntervalMs <= 0L -> {
                    messageFlow.emit("随机间隔必须大于 0 毫秒。")
                }

                minIntervalMs > maxIntervalMs -> {
                    messageFlow.emit("随机点击的最小间隔不能大于最大间隔。")
                }

                else -> {
                    settingsRepository.updateRandomInterval(minIntervalMs, maxIntervalMs)
                    messageFlow.emit("随机间隔已更新为 ${minIntervalMs}-${maxIntervalMs} ms。")
                }
            }
        }
    }

    fun openOverlay() {
        viewModelScope.launch {
            refreshPermissionState()
            if (!overlayPermissionFlow.value) {
                messageFlow.emit("请先授予悬浮窗权限，再打开悬浮球。")
                return@launch
            }
            OverlayService.start(appContext)
        }
    }

    fun closeOverlay() {
        OverlayService.stop(appContext)
    }

    fun startClicking() {
        viewModelScope.launch {
            refreshPermissionState()
            val config = settingsRepository.getConfig()
            when {
                !accessibilityPermissionFlow.value -> {
                    messageFlow.emit("请先在系统设置中开启无障碍服务。")
                }

                config.targetX == null || config.targetY == null -> {
                    messageFlow.emit("请先打开悬浮窗并拖到目标位置，抬手后会自动保存坐标。")
                }

                else -> {
                    messageFlow.emit("自动点击已开始，可点击悬浮球展开控制面板进行暂停。")
                    AutoClickForegroundService.start(appContext)
                }
            }
        }
    }

    fun pauseClicking() {
        AutoClickForegroundService.pause(appContext)
    }
}

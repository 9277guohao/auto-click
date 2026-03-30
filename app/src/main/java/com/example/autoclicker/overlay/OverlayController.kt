package com.example.autoclicker.overlay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 仅负责向 UI 暴露悬浮窗当前是否显示。
 * 这里不保存业务配置，配置统一走 Room。
 */
object OverlayController {
    private val _isShown = MutableStateFlow(false)
    val isShown: StateFlow<Boolean> = _isShown.asStateFlow()

    fun markShown() {
        _isShown.value = true
    }

    fun markHidden() {
        _isShown.value = false
    }
}


package com.example.autoclicker.util

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * 在同一进程内桥接 ForegroundService 和 AccessibilityService。
 * ForegroundService 不直接依赖具体页面，只通过这里发起点击。
 */
object AccessibilityBridge {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    @Volatile
    private var service: AccessibilityService? = null

    fun bind(service: AccessibilityService) {
        this.service = service
        _isConnected.value = true
    }

    fun unbind(service: AccessibilityService) {
        if (this.service === service) {
            this.service = null
            _isConnected.value = false
        }
    }

    suspend fun performClick(x: Int, y: Int): Boolean = withContext(Dispatchers.Main.immediate) {
        val currentService = service ?: return@withContext false

        suspendCancellableCoroutine { continuation ->
            val gesture = GestureDescription.Builder()
                .addStroke(
                    GestureDescription.StrokeDescription(
                        Path().apply {
                            moveTo(x.toFloat(), y.toFloat())
                        },
                        0L,
                        50L,
                    ),
                )
                .build()

            val dispatched = currentService.dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (continuation.isActive) continuation.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (continuation.isActive) continuation.resume(false)
                    }
                },
                null,
            )

            if (!dispatched && continuation.isActive) {
                continuation.resume(false)
            }
        }
    }
}


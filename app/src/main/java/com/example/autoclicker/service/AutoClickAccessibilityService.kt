package com.example.autoclicker.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.autoclicker.util.AccessibilityBridge

/**
 * 真正执行点击手势的入口。
 * 应用无法主动替用户开启该服务，只能引导用户进入系统设置手动授权。
 */
class AutoClickAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityBridge.bind(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        AccessibilityBridge.unbind(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        AccessibilityBridge.unbind(this)
        super.onDestroy()
    }
}

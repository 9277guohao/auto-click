package com.example.autoclicker.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.autoclicker.data.repository.SettingsRepository
import com.example.autoclicker.util.NotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 前台服务只解决运行稳定性和系统可见性问题，不直接做手势实现。
 * 手势执行仍然由 AccessibilityService 完成。
 */
@AndroidEntryPoint
class AutoClickForegroundService : Service() {

    @Inject
    lateinit var clickLoopManager: ClickLoopManager

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureNotificationChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_RESTORE) {
            ACTION_START -> handleStart()
            ACTION_PAUSE -> handlePause()
            ACTION_RESTORE -> restoreIfNeeded()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        clickLoopManager.pause()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleStart() {
        startForegroundInternal()
        serviceScope.launch {
            settingsRepository.ensureInitialized()
            val config = settingsRepository.getConfig()
            if (config.targetX == null || config.targetY == null) {
                settingsRepository.setRunning(false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }
            clickLoopManager.start()
        }
    }

    private fun handlePause() {
        clickLoopManager.pause()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun restoreIfNeeded() {
        serviceScope.launch {
            settingsRepository.ensureInitialized()
            val config = settingsRepository.getConfig()
            if (config.isRunning && config.targetX != null && config.targetY != null) {
                startForegroundInternal()
                clickLoopManager.start()
            } else {
                stopSelf()
            }
        }
    }

    private fun startForegroundInternal() {
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

        ServiceCompat.startForeground(
            this,
            NotificationHelper.NOTIFICATION_ID,
            NotificationHelper.buildRunningNotification(this),
            foregroundType,
        )
    }

    companion object {
        private const val ACTION_START = "com.example.autoclicker.action.START"
        private const val ACTION_PAUSE = "com.example.autoclicker.action.PAUSE"
        private const val ACTION_RESTORE = "com.example.autoclicker.action.RESTORE"

        fun start(context: Context) {
            val intent = Intent(context, AutoClickForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) {
            val intent = Intent(context, AutoClickForegroundService::class.java).apply {
                action = ACTION_PAUSE
            }
            context.startService(intent)
        }

        fun createPauseIntent(context: Context): Intent =
            Intent(context, AutoClickForegroundService::class.java).apply {
                action = ACTION_PAUSE
            }
    }
}

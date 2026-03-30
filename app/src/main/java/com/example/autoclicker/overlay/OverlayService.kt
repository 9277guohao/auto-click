package com.example.autoclicker.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.autoclicker.data.model.AutoClickConfig
import com.example.autoclicker.data.repository.SettingsRepository
import com.example.autoclicker.service.AutoClickForegroundService
import com.example.autoclicker.util.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * MVP 悬浮窗：
 * 1. 未运行时，圆形控制球本身就是“记录坐标点”，长按后可拖动保存目标位置
 * 2. 单击圆球可展开胶囊面板，直接开始/暂停任务或关闭悬浮窗
 * 3. 运行时，控制球会自动偏移到目标点旁边，避免挡住真实点击位置
 */
@AndroidEntryPoint
class OverlayService : Service() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager

    private var handleView: TextView? = null
    private var handleParams: WindowManager.LayoutParams? = null

    private var panelView: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var statusTextView: TextView? = null
    private var actionTextView: TextView? = null
    private var closeTextView: TextView? = null

    private var configObserverJob: Job? = null
    private var longPressJob: Job? = null

    private val handleSizePx by lazy { 50.dpToPx(this) }
    private val panelGapPx by lazy { 6.dpToPx(this) }
    private val controlOffsetPx by lazy { 84.dpToPx(this) }
    private val dragSlopPx by lazy { 6.dpToPx(this) }
    private val longPressTimeoutMs by lazy { ViewConfiguration.getLongPressTimeout().toLong() }
    private val panelAnimationOffsetPx by lazy { 14.dpToPx(this).toFloat() }
    private val panelEnterDurationMs = 180L
    private val panelExitDurationMs = 140L
    private val handleTapDurationMs = 90L

    private var currentTargetX: Int? = null
    private var currentTargetY: Int? = null
    private var isRunningState = false
    private var isDraggingHandle = false
    private var isPanelExpanded = false
    private var isLongPressActivated = false
    private var isPanelAnimatingOut = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!PermissionHelper.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action ?: ACTION_SHOW) {
            ACTION_SHOW -> {
                serviceScope.launch {
                    settingsRepository.ensureInitialized()
                    startConfigObserverIfNeeded()
                    val config = settingsRepository.getConfig()
                    showOverlay(config)
                }
            }

            ACTION_HIDE -> stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        configObserverJob?.cancel()
        longPressJob?.cancel()
        removeOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startConfigObserverIfNeeded() {
        if (configObserverJob != null) return

        configObserverJob = serviceScope.launch {
            settingsRepository.configFlow.collectLatest { config ->
                val previousRunning = isRunningState
                currentTargetX = config.targetX
                currentTargetY = config.targetY
                isRunningState = config.isRunning

                updateOverlayUi()

                when {
                    config.isRunning && !previousRunning -> {
                        moveHandleToControlPosition()
                    }

                    !config.isRunning && previousRunning -> {
                        moveHandleToTargetPosition()
                    }

                    !config.isRunning && !isDraggingHandle -> {
                        moveHandleToTargetPosition()
                    }
                }
            }
        }
    }

    private fun showOverlay(config: AutoClickConfig) {
        currentTargetX = config.targetX
        currentTargetY = config.targetY
        isRunningState = config.isRunning

        if (handleView != null) {
            updateOverlayUi()
            return
        }

        val initialCenter = if (config.isRunning && config.targetX != null && config.targetY != null) {
            computeControlCenter(config.targetX, config.targetY)
        } else {
            Pair(config.targetX ?: 200, config.targetY ?: 400)
        }

        val handle = TextView(this).apply {
            text = "点"
            gravity = Gravity.CENTER
            textSize = 13f
            setTextColor(Color.WHITE)
            background = buildHandleBackground(isRunningState)
            setOnTouchListener(HandleTouchListener())
        }

        val params = WindowManager.LayoutParams(
            handleSizePx,
            handleSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialCenter.first - handleSizePx / 2
            y = initialCenter.second - handleSizePx / 2
        }

        handleView = handle
        handleParams = params
        windowManager.addView(handle, params)
        OverlayController.markShown()
        updateOverlayUi()
    }

    private fun removeOverlay() {
        collapsePanel(animated = false)
        handleView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        handleView = null
        handleParams = null
        OverlayController.markHidden()
    }

    private fun updateOverlayUi() {
        handleView?.background = buildHandleBackground(isRunningState)
        statusTextView?.text = if (isRunningState) "运行中" else "已暂停"
        actionTextView?.text = if (isRunningState) "暂停" else "开始"
        actionTextView?.background = buildActionBackground(
            if (isRunningState) Color.parseColor("#D32F2F") else Color.parseColor("#1565C0"),
        )
        closeTextView?.background = buildSecondaryActionBackground()

        if (isPanelExpanded) {
            updatePanelPosition()
        }
    }

    private fun togglePanel() {
        animateHandleTap()
        if (isPanelExpanded) {
            collapsePanel()
        } else {
            expandPanel()
        }
    }

    private fun expandPanel() {
        if (handleView == null || handleParams == null) return
        if (panelView == null) {
            panelView = createPanelView()
        }
        val panel = panelView ?: return
        panel.animate().cancel()

        if (panel.parent == null) {
            panelParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
            updateOverlayUi()
            updatePanelPosition()
            panel.alpha = 0f
            panel.scaleX = 0.92f
            panel.scaleY = 0.92f
            panel.translationX = panelEnterTranslationStart()
            windowManager.addView(panel, panelParams)
        } else {
            updateOverlayUi()
            updatePanelPosition()
        }
        isPanelAnimatingOut = false
        isPanelExpanded = true
        animatePanelIn(panel)
    }

    private fun collapsePanel(
        animated: Boolean = true,
        afterCollapse: (() -> Unit)? = null,
    ) {
        val panel = panelView
        if (panel == null) {
            panelParams = null
            isPanelExpanded = false
            isPanelAnimatingOut = false
            afterCollapse?.invoke()
            return
        }

        isPanelExpanded = false

        if (panel.parent == null) {
            panelParams = null
            isPanelAnimatingOut = false
            afterCollapse?.invoke()
            return
        }

        panel.animate().cancel()

        if (!animated) {
            runCatching { windowManager.removeView(panel) }
            panelParams = null
            isPanelAnimatingOut = false
            afterCollapse?.invoke()
            return
        }

        isPanelAnimatingOut = true
        panel.animate()
            .alpha(0f)
            .scaleX(0.94f)
            .scaleY(0.94f)
            .translationX(panelExitTranslationTarget())
            .setDuration(panelExitDurationMs)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                if (!isPanelExpanded && panel.parent != null) {
                    runCatching { windowManager.removeView(panel) }
                    panelParams = null
                }
                isPanelAnimatingOut = false
                afterCollapse?.invoke()
            }
            .start()
    }

    private fun createPanelView(): LinearLayout {
        val status = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#334155"))
            setPadding(10.dpToPx(this@OverlayService), 6.dpToPx(this@OverlayService), 10.dpToPx(this@OverlayService), 6.dpToPx(this@OverlayService))
            background = buildStatusBackground()
        }

        val action = buildPanelButton {
            if (isRunningState) {
                AutoClickForegroundService.pause(this)
            } else {
                if (!PermissionHelper.isAccessibilityServiceEnabled(this)) {
                    toast("请先开启无障碍服务。")
                    return@buildPanelButton
                }
                if (currentTargetX == null || currentTargetY == null) {
                    toast("请先拖动圆球记录目标坐标。")
                    return@buildPanelButton
                }
                AutoClickForegroundService.start(this)
            }
            collapsePanel()
        }

        val close = buildPanelButton(
            label = "关闭",
            backgroundColor = Color.parseColor("#EEF2F7"),
            textColor = Color.parseColor("#334155"),
        ) {
            if (isRunningState) {
                AutoClickForegroundService.pause(this)
            }
            stopSelf()
        }

        statusTextView = status
        actionTextView = action
        closeTextView = close

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8.dpToPx(this@OverlayService), 8.dpToPx(this@OverlayService), 8.dpToPx(this@OverlayService), 8.dpToPx(this@OverlayService))
            background = buildPanelBackground()
            addView(status)
            addView(spaceView(6))
            addView(action)
            addView(spaceView(6))
            addView(close)
        }
    }

    private fun buildPanelButton(
        label: String = "",
        backgroundColor: Int = Color.parseColor("#1565C0"),
        textColor: Int = Color.WHITE,
        onClick: () -> Unit,
    ): TextView = TextView(this).apply {
        text = label
        gravity = Gravity.CENTER
        textSize = 12f
        setTextColor(textColor)
        setPadding(12.dpToPx(this@OverlayService), 8.dpToPx(this@OverlayService), 12.dpToPx(this@OverlayService), 8.dpToPx(this@OverlayService))
        background = buildActionBackground(backgroundColor)
        setOnClickListener { onClick() }
    }

    private fun spaceView(widthDp: Int): View =
        View(this).apply {
            layoutParams = LinearLayout.LayoutParams(widthDp.dpToPx(this@OverlayService), 1)
        }

    private fun updatePanelPosition() {
        val handleLayoutParams = handleParams ?: return
        val view = panelView ?: return
        val panelLayoutParams = panelParams ?: return

        val measuredWidth = view.measuredWrapContentWidth()
        val measuredHeight = view.measuredWrapContentHeight()
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        val showOnLeft = handleLayoutParams.x > screenWidth / 2
        val desiredX = if (showOnLeft) {
            handleLayoutParams.x - measuredWidth - panelGapPx
        } else {
            handleLayoutParams.x + handleSizePx + panelGapPx
        }
        val desiredY = handleLayoutParams.y + (handleSizePx - measuredHeight) / 2

        panelLayoutParams.x = desiredX.coerceIn(0, (screenWidth - measuredWidth).coerceAtLeast(0))
        panelLayoutParams.y = desiredY.coerceIn(0, (screenHeight - measuredHeight).coerceAtLeast(0))

        if (view.parent != null) {
            windowManager.updateViewLayout(view, panelLayoutParams)
        }
    }

    private fun animatePanelIn(panel: View) {
        panel.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationX(0f)
            .setDuration(panelEnterDurationMs)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun animateHandleTap() {
        handleView?.animate()?.cancel()
        handleView?.animate()
            ?.scaleX(0.93f)
            ?.scaleY(0.93f)
            ?.setDuration(handleTapDurationMs)
            ?.setInterpolator(AccelerateDecelerateInterpolator())
            ?.withEndAction {
                handleView?.animate()
                    ?.scaleX(1f)
                    ?.scaleY(1f)
                    ?.setDuration(handleTapDurationMs)
                    ?.setInterpolator(DecelerateInterpolator())
                    ?.start()
            }
            ?.start()
    }

    private fun panelEnterTranslationStart(): Float =
        if (shouldShowPanelOnLeft()) panelAnimationOffsetPx else -panelAnimationOffsetPx

    private fun panelExitTranslationTarget(): Float =
        if (shouldShowPanelOnLeft()) panelAnimationOffsetPx else -panelAnimationOffsetPx

    private fun shouldShowPanelOnLeft(): Boolean {
        val handleLayoutParams = handleParams ?: return false
        return handleLayoutParams.x > resources.displayMetrics.widthPixels / 2
    }

    private fun moveHandleToTargetPosition() {
        val targetX = currentTargetX ?: return
        val targetY = currentTargetY ?: return
        moveHandleCenterTo(targetX, targetY)
    }

    private fun moveHandleToControlPosition() {
        val targetX = currentTargetX ?: return
        val targetY = currentTargetY ?: return
        val controlCenter = computeControlCenter(targetX, targetY)
        moveHandleCenterTo(controlCenter.first, controlCenter.second)
    }

    private fun moveHandleCenterTo(centerX: Int, centerY: Int) {
        val params = handleParams ?: return
        val view = handleView ?: return
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        params.x = (centerX - handleSizePx / 2).coerceIn(0, (screenWidth - handleSizePx).coerceAtLeast(0))
        params.y = (centerY - handleSizePx / 2).coerceIn(0, (screenHeight - handleSizePx).coerceAtLeast(0))
        windowManager.updateViewLayout(view, params)

        if (isPanelExpanded) {
            updatePanelPosition()
        }
    }

    private fun computeControlCenter(targetX: Int, targetY: Int): Pair<Int, Int> {
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val halfHandle = handleSizePx / 2
        val candidates = listOf(
            Pair(targetX + controlOffsetPx, targetY - controlOffsetPx),
            Pair(targetX - controlOffsetPx, targetY - controlOffsetPx),
            Pair(targetX + controlOffsetPx, targetY + controlOffsetPx),
            Pair(targetX - controlOffsetPx, targetY + controlOffsetPx),
        )

        val valid = candidates.firstOrNull { (candidateX, candidateY) ->
            candidateX in halfHandle until (screenWidth - halfHandle) &&
                candidateY in halfHandle until (screenHeight - halfHandle)
        }

        if (valid != null) return valid

        return Pair(
            targetX.coerceIn(halfHandle, screenWidth - halfHandle),
            (targetY - controlOffsetPx).coerceIn(halfHandle, screenHeight - halfHandle),
        )
    }

    private fun buildHandleBackground(isRunning: Boolean): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                if (isRunning) Color.parseColor("#D97706") else Color.parseColor("#1565C0"),
            )
            setStroke(2.dpToPx(this@OverlayService), Color.WHITE)
        }

    private fun buildPanelBackground(): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 22.dpToPx(this@OverlayService).toFloat()
            setColor(Color.parseColor("#F8FAFC"))
            setStroke(1.dpToPx(this@OverlayService), Color.parseColor("#D6DCE5"))
        }

    private fun buildActionBackground(color: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18.dpToPx(this@OverlayService).toFloat()
            setColor(color)
        }

    private fun buildSecondaryActionBackground(): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18.dpToPx(this@OverlayService).toFloat()
            setColor(Color.parseColor("#EEF2F7"))
        }

    private fun buildStatusBackground(): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18.dpToPx(this@OverlayService).toFloat()
            setColor(Color.parseColor("#E2E8F0"))
        }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private inner class HandleTouchListener : View.OnTouchListener {
        private var initialX = 0
        private var initialY = 0
        private var initialTouchX = 0f
        private var initialTouchY = 0f
        private var moved = false

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val params = handleParams ?: return false

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    isDraggingHandle = false
                    isLongPressActivated = false

                    longPressJob?.cancel()
                    if (!isRunningState) {
                        longPressJob = serviceScope.launch {
                            delay(longPressTimeoutMs)
                            isLongPressActivated = true
                            isDraggingHandle = true
                            collapsePanel(animated = false)
                        }
                    }
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (isRunningState) return true

                    val deltaX = (event.rawX - initialTouchX).roundToInt()
                    val deltaY = (event.rawY - initialTouchY).roundToInt()

                    if (!isLongPressActivated && (abs(deltaX) > dragSlopPx || abs(deltaY) > dragSlopPx)) {
                        longPressJob?.cancel()
                    }

                    if (isLongPressActivated) {
                        moved = true
                        val screenWidth = resources.displayMetrics.widthPixels
                        val screenHeight = resources.displayMetrics.heightPixels
                        params.x = (initialX + deltaX).coerceIn(0, (screenWidth - handleSizePx).coerceAtLeast(0))
                        params.y = (initialY + deltaY).coerceIn(0, (screenHeight - handleSizePx).coerceAtLeast(0))
                        windowManager.updateViewLayout(view, params)
                    }
                    return true
                }

                MotionEvent.ACTION_UP -> {
                    longPressJob?.cancel()

                    if (isLongPressActivated && moved && !isRunningState) {
                        isDraggingHandle = false
                        val centerX = params.x + handleSizePx / 2
                        val centerY = params.y + handleSizePx / 2
                        currentTargetX = centerX
                        currentTargetY = centerY
                        serviceScope.launch {
                            settingsRepository.updateTargetPosition(centerX, centerY)
                        }
                    } else if (!isLongPressActivated) {
                        togglePanel()
                    }
                    isDraggingHandle = false
                    isLongPressActivated = false
                    moved = false
                    return true
                }

                MotionEvent.ACTION_CANCEL -> {
                    longPressJob?.cancel()
                    isDraggingHandle = false
                    isLongPressActivated = false
                    moved = false
                    return true
                }
            }
            return false
        }
    }

    companion object {
        private const val ACTION_SHOW = "com.example.autoclicker.overlay.SHOW"
        private const val ACTION_HIDE = "com.example.autoclicker.overlay.HIDE"

        fun start(context: Context) {
            context.startService(
                Intent(context, OverlayService::class.java).apply {
                    action = ACTION_SHOW
                },
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, OverlayService::class.java).apply {
                    action = ACTION_HIDE
                },
            )
        }
    }
}

private fun Int.dpToPx(context: Context): Int =
    (this * context.resources.displayMetrics.density).roundToInt()

private fun View.measuredWrapContentWidth(): Int {
    measure(
        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
    )
    return measuredWidth
}

private fun View.measuredWrapContentHeight(): Int {
    measure(
        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
    )
    return measuredHeight
}

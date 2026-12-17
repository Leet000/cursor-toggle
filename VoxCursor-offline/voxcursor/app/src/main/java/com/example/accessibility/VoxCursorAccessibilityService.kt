package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.data.AccessibilityGestureDispatcher
import com.example.data.CursorEngineBus

class VoxCursorAccessibilityService : AccessibilityService(), AccessibilityGestureDispatcher {

    private var windowManager: WindowManager? = null
    private var overlayView: CursorOverlayView? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WindowManager::class.java)
        attachOverlay()
        val (w, h, d) = readScreenMetrics()
        CursorEngineBus.attachAccessibilityDispatcher(this, w, h, d)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val (w, h, d) = readScreenMetrics()
        CursorEngineBus.updateScreenBounds(w, h, d)
    }

    override fun onDestroy() {
        CursorEngineBus.detachAccessibilityDispatcher()
        detachOverlay()
        super.onDestroy()
    }

    private fun attachOverlay() {
        if (overlayView != null) return
        val view = CursorOverlayView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        runCatching {
            windowManager?.addView(view, params)
            overlayView = view
        }
    }

    private fun detachOverlay() {
        overlayView?.let { view ->
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        overlayView = null
    }

    private fun readScreenMetrics(): Triple<Float, Float, Float> {
        val density = resources.displayMetrics.density
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager?.currentWindowMetrics?.bounds
            if (bounds != null) {
                Triple(bounds.width().toFloat(), bounds.height().toFloat(), density)
            } else {
                Triple(
                    resources.displayMetrics.widthPixels.toFloat(),
                    resources.displayMetrics.heightPixels.toFloat(),
                    density
                )
            }
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager?.defaultDisplay?.getRealMetrics(dm)
            Triple(dm.widthPixels.toFloat(), dm.heightPixels.toFloat(), density)
        }
    }

    override fun updateOverlayCursor(
        xPx: Float,
        yPx: Float,
        sizeDp: Float,
        isListening: Boolean
    ) {
        mainHandler.post {
            overlayView?.updateCursor(xPx, yPx, sizeDp, isListening)
        }
    }

    override fun showOverlayTapPulse(xPx: Float, yPx: Float, isDouble: Boolean) {
        mainHandler.post {
            overlayView?.triggerTapPulse(xPx, yPx, isDouble)
        }
    }

    override fun showOverlaySwipeTrail(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float
    ) {
        mainHandler.post {
            overlayView?.triggerSwipeTrail(startX, startY, endX, endY)
        }
    }

    override fun dispatchTap(xPx: Float, yPx: Float) {
        val path = Path().apply { moveTo(xPx, yPx) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    override fun dispatchDoubleTap(xPx: Float, yPx: Float) {
        val path1 = Path().apply { moveTo(xPx, yPx) }
        val path2 = Path().apply { moveTo(xPx, yPx) }
        val stroke1 = GestureDescription.StrokeDescription(path1, 0L, 50L)
        val stroke2 = GestureDescription.StrokeDescription(path2, 130L, 50L)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke1)
            .addStroke(stroke2)
            .build()
        dispatchGesture(gesture, null, null)
    }

    override fun dispatchLongPress(xPx: Float, yPx: Float) {
        val path = Path().apply { moveTo(xPx, yPx) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 680L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    override fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ) {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(
            path,
            0L,
            durationMs.coerceIn(100L, 1200L)
        )
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    override fun performSystemBack() {
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    override fun performSystemHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    companion object {
        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, VoxCursorAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServices.split(':')
                .mapNotNull { ComponentName.unflattenFromString(it) }
                .any { it == expected }
        }
    }
}

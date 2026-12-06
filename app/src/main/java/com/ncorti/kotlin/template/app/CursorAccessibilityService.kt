package com.ncorti.kotlin.template.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class CursorAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var cursorView: TextView
    private lateinit var controlPanel: LinearLayout
    private lateinit var cursorParams: WindowManager.LayoutParams

    private var cursorX = 350f
    private var cursorY = 700f
    private var isJoystickMode = false
    private var joyDX = 0f
    private var joyDY = 0f

    private val handler = Handler(Looper.getMainLooper())
    private val joystickLoop = object : Runnable {
        override fun run() {
            if (isJoystickMode && (joyDX != 0f || joyDY != 0f)) {
                moveCursorBy(joyDX, joyDY)
            }
            handler.postDelayed(this, 16)
        }
    }

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        cursorView = TextView(this).apply {
            text = "↖"
            textSize = 26f
            setTextColor(Color.RED)
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }

        cursorParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = cursorX.toInt()
            y = cursorY.toInt()
        }
        windowManager.addView(cursorView, cursorParams)

        controlPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#CC1E1E1E"))
            setPadding(16, 16, 16, 16)
        }

        val btnLeft = Button(this).apply {
            text = "L-Click"
            setOnClickListener { dispatchTap(cursorX, cursorY, 50L) }
        }

        val btnRight = Button(this).apply {
            text = "R-Click"
            setOnClickListener { dispatchTap(cursorX, cursorY, 600L) }
        }

        val padView = TextView(this).apply {
            text = "  [ PAD ]  "
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#FF3A3A3A"))
            setPadding(24, 24, 24, 24)
        }

        var lastTouchX = 0f
        var lastTouchY = 0f
        var centerX = 0f
        var centerY = 0f

        padView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.rawX
                    lastTouchY = event.rawY
                    centerX = v.width / 2f
                    centerY = v.height / 2f
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!isJoystickMode) {
                        val dx = (event.rawX - lastTouchX) * 1.4f
                        val dy = (event.rawY - lastTouchY) * 1.4f
                        moveCursorBy(dx, dy)
                        lastTouchX = event.rawX
                        lastTouchY = event.rawY
                    } else {
                        joyDX = ((event.x - centerX) / centerX).coerceIn(-1f, 1f) * 12f
                        joyDY = ((event.y - centerY) / centerY).coerceIn(-1f, 1f) * 12f
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    joyDX = 0f
                    joyDY = 0f
                }
            }
            true
        }

        val btnToggle = Button(this).apply {
            text = "Mode: Pad"
            setOnClickListener {
                isJoystickMode = !isJoystickMode
                text = if (isJoystickMode) "Mode: Joy" else "Mode: Pad"
                padView.text = if (isJoystickMode) "  ( JOY )  " else "  [ PAD ]  "
            }
        }

        controlPanel.addView(btnToggle)
        controlPanel.addView(padView)
        controlPanel.addView(btnLeft)
        controlPanel.addView(btnRight)

        val panelParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 60
        }

        windowManager.addView(controlPanel, panelParams)
        handler.post(joystickLoop)
    }

    private fun moveCursorBy(dx: Float, dy: Float) {
        val metrics = resources.displayMetrics
        cursorX = (cursorX + dx).coerceIn(0f, metrics.widthPixels.toFloat())
        cursorY = (cursorY + dy).coerceIn(0f, metrics.heightPixels.toFloat())
        cursorParams.x = cursorX.toInt()
        cursorParams.y = cursorY.toInt()
        windowManager.updateViewLayout(cursorView, cursorParams)
    }

    private fun dispatchTap(x: Float, y: Float, durationMs: Long) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(joystickLoop)
        if (::cursorView.isInitialized) windowManager.removeView(cursorView)
        if (::controlPanel.isInitialized) windowManager.removeView(controlPanel)
    }
}

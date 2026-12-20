package com.ayyub.poygachi

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.opengl.GLSurfaceView

class MainActivity : Activity() {
    private lateinit var game: CityGameView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        val root = FrameLayout(this)
        game = CityGameView(this)
        root.addView(game, FrameLayout.LayoutParams(-1, -1))
        val brand = TextView(this).apply {
            text = "AYYUB POYGACHI"
            textSize = 19f; setTextColor(Color.WHITE); setShadowLayer(8f, 2f, 2f, Color.BLACK)
            setPadding(24, 16, 24, 12); letterSpacing = 0.12f
        }
        root.addView(brand, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        val speed = TextView(this).apply {
            text = "0 KM/H"; textSize = 20f; setTextColor(Color.WHITE); setShadowLayer(6f, 1f, 1f, Color.BLACK)
            setPadding(22, 12, 22, 12)
        }
        game.onSpeed = { value -> runOnUiThread { speed.text = "${value.toInt()} KM/H" } }
        root.addView(speed, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
        val left = control("◀") { game.input.left = it }
        val right = control("▶") { game.input.right = it }
        val gas = control("GAZ") { game.input.gas = it }
        val brake = control("TORMOZ") { game.input.brake = it }
        root.addView(left, FrameLayout.LayoutParams(92, 76, Gravity.BOTTOM or Gravity.START).apply { leftMargin = 22; bottomMargin = 22 })
        root.addView(right, FrameLayout.LayoutParams(92, 76, Gravity.BOTTOM or Gravity.START).apply { leftMargin = 122; bottomMargin = 22 })
        root.addView(brake, FrameLayout.LayoutParams(104, 76, Gravity.BOTTOM or Gravity.END).apply { rightMargin = 132; bottomMargin = 22 })
        root.addView(gas, FrameLayout.LayoutParams(104, 76, Gravity.BOTTOM or Gravity.END).apply { rightMargin = 22; bottomMargin = 22 })
        val camera = control("KAMERA") { pressed -> if (pressed) game.nextCamera() }
        root.addView(camera, FrameLayout.LayoutParams(112, 58, Gravity.TOP or Gravity.START).apply { leftMargin = 22; topMargin = 18 })
        setContentView(root)
    }

    private fun control(label: String, action: (Boolean) -> Unit): TextView = TextView(this).apply {
        text = label; textSize = 16f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        setBackgroundColor(0xAA111820.toInt()); isClickable = true
        setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { action(true); true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { action(false); true }
                else -> true
            }
        }
    }

    override fun onResume() { super.onResume(); if (::game.isInitialized) game.onResume() }
    override fun onPause() { if (::game.isInitialized) game.onPause(); super.onPause() }
}

class DriveInput { @Volatile var gas=false; @Volatile var brake=false; @Volatile var left=false; @Volatile var right=false }
class CityGameView(activity: Activity) : GLSurfaceView(activity) {
    val input = DriveInput()
    private val renderer = CityRenderer(input)
    var onSpeed: ((Float) -> Unit)? = null
    init { setEGLContextClientVersion(2); setRenderer(renderer); renderMode = RENDERMODE_CONTINUOUSLY; renderer.speedCallback = { onSpeed?.invoke(it) } }
    fun nextCamera() { renderer.cameraMode = (renderer.cameraMode + 1) % 3 }
}

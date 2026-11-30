package com.shunyx.os.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

/**
 * Lightweight 30px top & bottom hacker-style status overlay shown when an external app
 * is launched from SHUNYX Terminal.
 */
class CyberOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var topBar: TextView? = null
    private var bottomBar: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE_NAME) ?: "EXTERNAL_APP"
        showBars(pkg)
        return START_NOT_STICKY
    }

    private fun showBars(pkg: String) {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as WindowManager).also {
            windowManager = it
        }
        removeBars()

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val commonFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        val topParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            30,
            layoutType,
            commonFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val bottomParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            30,
            layoutType,
            commonFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
        }

        topBar = createCyberBar("SHUNYX // SESSION: $pkg // ENCRYPTED").also {
            runCatching { wm.addView(it, topParams) }
        }
        bottomBar = createCyberBar("SYS: SECURE  |  CMD: ACTIVE  |  SHUNYX OS").also {
            runCatching { wm.addView(it, bottomParams) }
        }
    }

    private fun createCyberBar(text: String): TextView =
        TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#00FF41"))
            setBackgroundColor(Color.parseColor("#E6050705"))
            textSize = 9f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            maxLines = 1
        }

    private fun removeBars() {
        val wm = windowManager ?: return
        topBar?.let { runCatching { wm.removeView(it) } }
        bottomBar?.let { runCatching { wm.removeView(it) } }
        topBar = null
        bottomBar = null
    }

    override fun onDestroy() {
        removeBars()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"

        fun start(context: Context, packageName: String) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, CyberOverlayService::class.java).apply {
                putExtra(EXTRA_PACKAGE_NAME, packageName)
            }
            runCatching { context.startService(intent) }
        }
    }
}

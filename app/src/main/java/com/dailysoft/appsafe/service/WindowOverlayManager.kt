package com.dailysoft.appsafe.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.dailysoft.appsafe.R

/**
 * System-level Window Overlay Manager utilizing TYPE_APPLICATION_OVERLAY and FLAG_SECURE
 * to immediately shield locked third-party app windows and eliminate Recents screenshot content leaks.
 */
object WindowOverlayManager {

    private var overlayView: View? = null
    private var isPassthroughShield: Boolean = false
    private var currentShieldedPackage: String? = null

    /**
     * Attaches a transparent FLAG_SECURE overlay window over an active locked application.
     * Allows normal touch interaction while forcing Android SurfaceFlinger to redact
     * all Recents task snapshots taken while the app is in use.
     */
    @Synchronized
    fun showPassthroughSecureShield(context: Context, packageName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            return
        }

        val appContext = context.applicationContext

        // If an opaque privacy shield is already active, do not replace with transparent passthrough
        if (overlayView != null && !isPassthroughShield) {
            return
        }

        // If passthrough shield is already attached for this package, return
        if (overlayView != null && isPassthroughShield && currentShieldedPackage == packageName) {
            return
        }

        // Remove old overlay view if changing package or type
        hidePrivacyShield(appContext)

        val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            ?: return

        val view = FrameLayout(appContext) // Transparent container

        val layoutType = if (context is android.accessibilityservice.AccessibilityService) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_SECURE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        try {
            windowManager.addView(view, params)
            overlayView = view
            isPassthroughShield = true
            currentShieldedPackage = packageName
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Attaches an opaque solid privacy shield view over the screen with FLAG_SECURE.
     */
    @Synchronized
    fun showPrivacyShield(context: Context, packageName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            return
        }

        val appContext = context.applicationContext

        // If opaque shield is already active for this package, return
        if (overlayView != null && !isPassthroughShield && currentShieldedPackage == packageName) {
            return
        }

        // Remove any existing overlay view
        hidePrivacyShield(appContext)

        val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            ?: return

        val view = createShieldView(appContext)

        val layoutType = if (context is android.accessibilityservice.AccessibilityService) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_SECURE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        try {
            windowManager.addView(view, params)
            overlayView = view
            isPassthroughShield = false
            currentShieldedPackage = packageName
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @Synchronized
    fun hidePrivacyShield(context: Context) {
        val view = overlayView ?: return
        val appContext = context.applicationContext
        val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            ?: return

        try {
            windowManager.removeView(view)
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            overlayView = null
            isPassthroughShield = false
            currentShieldedPackage = null
        }
    }

    fun isShieldActive(): Boolean = overlayView != null

    fun getShieldedPackage(): String? = currentShieldedPackage

    private fun createShieldView(context: Context): View {
        val frameLayout = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_launcher_full)
            val size = (72 * context.resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                bottomMargin = (16 * context.resources.displayMetrics.density).toInt()
            }
        }

        val text = TextView(context).apply {
            text = context.getString(R.string.privacy_shield_text)
            setTextColor(Color.WHITE)
            textSize = 16f
        }

        container.addView(icon)
        container.addView(text)

        val frameParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER
        }

        frameLayout.addView(container, frameParams)
        return frameLayout
    }
}
package com.dhikri.islamic.data.update

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.sync.Mutex
import android.widget.FrameLayout
import android.view.animation.Animation
import android.view.animation.TranslateAnimation
import android.view.animation.DecelerateInterpolator
import android.view.animation.AccelerateInterpolator
import androidx.core.content.res.ResourcesCompat
import com.dhikri.islamic.R
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.work.*
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

internal class FloatingSlot {
    private val mutex = Mutex()
    suspend fun show(block: suspend () -> Boolean): Boolean {
        if (!mutex.tryLock()) return false
        return try { block() } finally { mutex.unlock() }
    }
}

class FloatingDhikr(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        private val slot = FloatingSlot()
        private const val WORK = "floating_dhikr"
        val intervals = listOf(15, 30, 60, 120)
        private val phrases = listOf("سُبْحَانَ اللهِ", "الْحَمْدُ لِلَّهِ", "لَا إِلَهَ إِلَّا اللهُ", "اللهُ أَكْبَرُ")
        private fun prefs(context: Context) = context.getSharedPreferences(WORK, 0)
        fun interval(context: Context) = prefs(context).getInt("minutes", 60).takeIf { it in intervals } ?: 60
        fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)
        fun configure(context: Context, active: Boolean, minutes: Int): Boolean {
            require(minutes in intervals)
            val allowed = active && Settings.canDrawOverlays(context)
            prefs(context).edit().putBoolean("enabled", allowed).putInt("minutes", minutes).apply()
            val work = WorkManager.getInstance(context)
            if (!allowed) {
                work.cancelUniqueWork(WORK)
                return false
            }
            val request = PeriodicWorkRequestBuilder<FloatingDhikr>(minutes.toLong(), TimeUnit.MINUTES)
                .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES).build()
            work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
            return true
        }

        suspend fun display(context: Context, preview: Boolean = false): Boolean = withContext(Dispatchers.Main.immediate) {
            slot.show { showPill(context.applicationContext, preview) }
        }

        @Suppress("DEPRECATION")
        private suspend fun showPill(app: Context, preview: Boolean): Boolean {
            if (!Settings.canDrawOverlays(app) || (!preview && !enabled(app)) ||
                app.getSystemService(PowerManager::class.java)?.isInteractive != true ||
                app.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != false) return false
            val windows = app.getSystemService(WindowManager::class.java) ?: return false
            val density = app.resources.displayMetrics.density
            val inset = (density * 10).toInt()
            val index = prefs(app).getInt("index", 0).coerceIn(phrases.indices)
            val pill = TextView(app).apply {
                text = phrases[index]
                textSize = 19f
                typeface = ResourcesCompat.getFont(app, R.font.naskh_reading)
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(inset * 2, inset, inset * 2, inset)
                background = GradientDrawable().apply {
                    setColor(0xFF041833.toInt())
                    val radius = 26 * density
                    cornerRadii = floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius)
                    setStroke(density.toInt().coerceAtLeast(1), 0xAAFFFFFF.toInt())
                }
            }
            val frame = FrameLayout(app).apply {
                layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
                addView(pill, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
            }
            fun slide(enter: Boolean) = TranslateAnimation(
                Animation.RELATIVE_TO_SELF, if (enter) 1f else 0f,
                Animation.RELATIVE_TO_SELF, if (enter) 0f else 1f,
                Animation.ABSOLUTE, 0f, Animation.ABSOLUTE, 0f
            ).apply {
                duration = if (enter) 270L else 210L
                interpolator = if (enter) DecelerateInterpolator() else AccelerateInterpolator()
                fillAfter = true
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.getAbsoluteGravity(Gravity.START, android.view.View.LAYOUT_DIRECTION_RTL)
                y = 5 * inset
                alpha = .78f
            }
            val screenOff = CompletableDeferred<Unit>()
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.action == Intent.ACTION_SCREEN_OFF) screenOff.complete(Unit)
                }
            }
            try {
                ContextCompat.registerReceiver(app, receiver, IntentFilter(Intent.ACTION_SCREEN_OFF),
                    ContextCompat.RECEIVER_NOT_EXPORTED)
            } catch (_: RuntimeException) {
                return false
            }
            try {
                if (app.getSystemService(PowerManager::class.java)?.isInteractive != true) return false
                try {
                    windows.addView(frame, params)
                } catch (_: RuntimeException) {
                    return false
                }
                try {
                    if (!preview) prefs(app).edit().putInt("index", (index + 1) % phrases.size).apply()
                    pill.startAnimation(slide(true))
                    if (withTimeoutOrNull(4250L) { screenOff.await() } == null) {
                        pill.startAnimation(slide(false))
                        withTimeoutOrNull(250L) { screenOff.await() }
                    }
                    return true
                } finally {
                    pill.clearAnimation()
                    runCatching { windows.removeViewImmediate(frame) }
                }
            } finally {
                app.unregisterReceiver(receiver)
            }
        }
    }

    override suspend fun doWork(): Result {
        if (enabled(applicationContext)) display(applicationContext)
        return Result.success()
    }
}

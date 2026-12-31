package com.dhikri.islamic

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhikri.islamic.data.podcast.PodcastPlaybackService
import com.dhikri.islamic.data.update.DailyQuranReminders
import com.dhikri.islamic.data.update.UpdateCheckWorker
import com.dhikri.islamic.ui.navigation.DhikriAppShell
import com.dhikri.islamic.ui.theme.DhikriTheme
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel

class MainActivity : ComponentActivity() {

    private val autoUpdateRequested = mutableStateOf(false)
    private val deepLinkTarget = mutableStateOf<Triple<Int, Int, Int>?>(null)

    private fun consumeDeepLink(intent: Intent?) {
        val page = intent?.getIntExtra(DailyQuranReminders.EXTRA_OPEN_PAGE, -1) ?: -1
        if (page in 1..604) {
            val surahId = intent?.getIntExtra(DailyQuranReminders.EXTRA_OPEN_SURAH_ID, 0) ?: 0
            val ayah = intent?.getIntExtra(DailyQuranReminders.EXTRA_OPEN_AYAH, 1) ?: 1
            if (surahId in 0..114 && ayah in 0..286) deepLinkTarget.value = Triple(page, surahId, ayah)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) android.widget.Toast.makeText(this, "الإشعارات متوقفة. يمكنك تفعيلها من إعدادات ذِكري ضمن التنبيهات.", android.widget.Toast.LENGTH_LONG).show()
    }

    private fun requestNotificationsOnce() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted && !getPreferences(MODE_PRIVATE).getBoolean("asked_notifications", false)) {
                getPreferences(MODE_PRIVATE).edit().putBoolean("asked_notifications", true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (UpdateCheckWorker.consumeUpdateRequest(this, intent)) {
            autoUpdateRequested.value = true
        }
        consumeDeepLink(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val app = application as DhikriApplication
        val factory = DhikriViewModel.Factory(app.repository, app.settingsRepository)

        setContent {
            val vm: DhikriViewModel = viewModel(factory = factory)
            val settings by vm.settings.collectAsState()
            val shouldAutoUpdate by autoUpdateRequested

            androidx.lifecycle.compose.LifecycleResumeEffect(vm) {
                if (!vm.resumePendingInstall(this@MainActivity)) vm.checkForAppUpdate(silent = true, context = applicationContext)
                onPauseOrDispose { }
            }

            LaunchedEffect(shouldAutoUpdate) {
                if (shouldAutoUpdate) {
                    autoUpdateRequested.value = false
                    vm.triggerAutoUpdateFromNotification(this@MainActivity)
                }
            }

            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (settings.themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }

            LaunchedEffect(effectiveDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (effectiveDark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (effectiveDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DhikriTheme(darkTheme = effectiveDark) {
                    DhikriAppShell(
                        viewModel = vm,
                        deepLinkTarget = deepLinkTarget.value,
                        onDeepLinkConsumed = { deepLinkTarget.value = null },
                        onReady = ::requestNotificationsOnce
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (UpdateCheckWorker.consumeUpdateRequest(this, intent)) {
            autoUpdateRequested.value = true
        }
        consumeDeepLink(intent)
    }

    override fun onDestroy() {
        if (isFinishing) {
            runCatching { PodcastPlaybackService.sendAction(this, PodcastPlaybackService.ACTION_STOP) }
        }
        super.onDestroy()
    }
}

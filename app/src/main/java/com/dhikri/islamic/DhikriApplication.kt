package com.dhikri.islamic

import android.app.Application
import com.dhikri.islamic.data.local.DhikriDatabase
import com.dhikri.islamic.data.preferences.UserSettingsRepository
import com.dhikri.islamic.data.repository.DhikriRepository
import com.dhikri.islamic.data.update.PreAdhanReminderWorker
import com.dhikri.islamic.data.update.UpdateCheckWorker

class DhikriApplication : Application() {
    lateinit var database: DhikriDatabase
        private set
    lateinit var repository: DhikriRepository
        private set
    lateinit var settingsRepository: UserSettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) Thread.getDefaultUncaughtExceptionHandler()?.let { previous ->
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                try {
                    val cause = error.cause ?: error
                    val frame = cause.stackTrace.firstOrNull { it.className.startsWith("com.dhikri.islamic.") }
                    // The system handler can terminate the process immediately after this returns.
                    val saved = getSharedPreferences("diagnostics", MODE_PRIVATE).edit()
                        .putString("last", "${cause.javaClass.simpleName} @ ${frame ?: "Android"}")
                        .commit()
                    if (!saved) android.util.Log.w("Dhikri", "Crash summary could not be saved")
                } finally { previous.uncaughtException(thread,error) }
            }
        }
        database = DhikriDatabase.getInstance(this)
        DhikriDatabase.syncBundledTafsirsInBackground(this, database)
        repository = DhikriRepository(this, database)
        settingsRepository = UserSettingsRepository(this)
        // Only transient single-ayah audio is stored here. Leave user downloads alone.
        Thread({
            val supported = com.dhikri.islamic.ui.screens.ayahReciters.map { it.id }.toSet()
            val root = java.io.File(cacheDir, "ayah_audio")
            root.listFiles()?.filter { it.isDirectory && it.name !in supported }?.forEach { dir ->
                dir.listFiles()?.filter { it.isFile && it.name.matches(Regex("[0-9]{3}_[0-9]{3}\\.mp3")) }
                    ?.forEach { it.delete() }
                dir.delete()
            }
        }, "ayah-cache-cleanup").start()
        UpdateCheckWorker.schedulePeriodicCheck(this)
        PreAdhanReminderWorker.ensureScheduledOnStartup(this)
    }
}

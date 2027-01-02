package com.dhikri.islamic.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dhikri.islamic.data.local.entity.*
import com.dhikri.islamic.data.preferences.UserSettings
import com.dhikri.islamic.data.preferences.UserSettingsRepository
import android.content.Context
import com.dhikri.islamic.data.repository.DhikriRepository
import com.dhikri.islamic.data.update.AppUpdateInfo
import com.dhikri.islamic.data.update.AppUpdater
import com.dhikri.islamic.ui.components.WhatsNewTracker
import com.dhikri.islamic.data.update.PreAdhanReminderWorker
import com.dhikri.islamic.data.update.UpdateCheckWorker
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DhikriViewModel(
    private val repository: DhikriRepository,
    private val settingsRepository: UserSettingsRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    val surahs: StateFlow<List<SurahEntity>> = repository.observeAllSurahs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val juzs: StateFlow<List<JuzMetadataEntity>> = repository.observeAllJuzs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hizbQuarters: StateFlow<List<HizbQuarterEntity>> = repository.observeAllHizbQuarters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sajdahs: StateFlow<List<AyahEntity>> = repository.observeSajdahAyahs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lastRead: StateFlow<ReadingHistoryEntity?> = repository.observeLastRead()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedVerses = repository.observeSavedVerses()
    val favoriteAyahs: StateFlow<List<FavoriteAyahEntity>> = repository.observeFavoriteAyahs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tafsirBooks: StateFlow<List<TafsirBookEntity>> = repository.observeTafsirBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val adhkarCategories: StateFlow<List<AdhkarCategoryEntity>> = repository.observeAdhkarCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteAdhkar: StateFlow<List<AdhkarItemEntity>> = repository.observeFavoriteAdhkar()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stories: StateFlow<List<StoryEntity>> = repository.observeStories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tasbihPresets: StateFlow<List<TasbihPresetEntity>> = repository.observeTasbihPresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tasbihDailyLogs: StateFlow<List<TasbihDailyLogEntity>> = repository.observeTasbihDailyLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todayTasbihTotal: StateFlow<Int> = repository.observeTodayTasbihTotal()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val downloadPackages: StateFlow<List<DownloadPackageEntity>> = repository.observeDownloadPackages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchResults = MutableStateFlow<List<AyahEntity>>(emptyList())
    val searchResults: StateFlow<List<AyahEntity>> = _searchResults.asStateFlow()

    private val _tafsirSearchResults = MutableStateFlow<List<TafsirEntryEntity>>(emptyList())
    val tafsirSearchResults: StateFlow<List<TafsirEntryEntity>> = _tafsirSearchResults.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _updateProgress = MutableStateFlow<Int?>(null)
    val updateProgress: StateFlow<Int?> = _updateProgress.asStateFlow()

    private val _updateStatusMsg = MutableStateFlow<String?>(null)
    val updateStatusMsg: StateFlow<String?> = _updateStatusMsg.asStateFlow()

    private var checking = false
    private var lastSuccessfulCheck: Long? = null

    fun checkForAppUpdate(silent: Boolean = false, context: Context? = null) {
        if (!AppUpdater.updatesEnabled) {
            if (!silent) _updateStatusMsg.value = "نسخة تجريبية مستقلة. التحديثات الرسمية تخص النسخة الأساسية."
            return
        }
        if (checking || _updateProgress.value != null) return
        if (silent && lastSuccessfulCheck?.let { android.os.SystemClock.elapsedRealtime() - it < 60000L } == true) return
        checking = true
        viewModelScope.launch {
            try {
                if (!silent) _updateStatusMsg.value = "جارٍ البحث عن تحديث…"
                val result = AppUpdater.lookupRelease()
                if (result.isFailure) {
                    _updateStatusMsg.value = "تعذّر فحص التحديثات. تحقق من الاتصال وأعد المحاولة."
                    return@launch
                }
                val info = result.getOrNull()
                lastSuccessfulCheck = android.os.SystemClock.elapsedRealtime()
                _availableUpdate.value = info
                _updateStatusMsg.value = if (info != null) {
                    "يتوفر تحديث جديد (${info.latestVersion})"
                } else "أنت تستخدم أحدث إصدار من تطبيق ذِكْرِي"
                if (context != null && info != null) UpdateCheckWorker.notifyIfNew(context, info.latestVersion)
            } finally {
                checking = false
            }
        }
    }

    fun triggerAutoUpdateFromNotification(context: Context) {
        if (_updateProgress.value != null) return
        viewModelScope.launch {
            val info = _availableUpdate.value ?: AppUpdater.checkForUpdate().also {
                _availableUpdate.value = it
            }
            if (info != null) {
                installAppUpdate(context)
            }
        }
    }

    private var pendingPermission: AppUpdateInfo? = null

    fun resumePendingInstall(context: Context): Boolean {
        val info = pendingPermission ?: return false
        pendingPermission = null
        startInstall(context, info, returning = true)
        return true
    }

    fun installAppUpdate(context: Context) {
        val info = _availableUpdate.value ?: return
        startInstall(context, info, returning = false)
    }

    private fun startInstall(context: Context, info: AppUpdateInfo, returning: Boolean) {
        if (_updateProgress.value != null || pendingPermission != null) return
        val step = AppUpdater.nextInstallStep(runCatching { AppUpdater.mayInstall(context) }.getOrDefault(false), returning)
        if (step != AppUpdater.InstallStep.DOWNLOAD) {
            _updateStatusMsg.value = "اسمح بالتثبيت من ذِكري في إعدادات الجهاز، ثم ارجع للتطبيق"
            if (step == AppUpdater.InstallStep.SETTINGS) {
                pendingPermission = info
                try {
                    AppUpdater.requestInstallPermission(context)
                } catch (_: Exception) {
                    pendingPermission = null
                    _updateStatusMsg.value = "افتح إعدادات الجهاز ← تثبيت تطبيقات غير معروفة ← ذِكري، ثم أعد المحاولة"
                }
            }
            return
        }
        viewModelScope.launch {
            _updateProgress.value = 0
            _updateStatusMsg.value = "جاري تحميل التحديث (${info.latestVersion})..."
            val res = AppUpdater.downloadAndInstall(context, info.apkUrl, info.sha256Url) { pct ->
                _updateProgress.value = pct
            }
            _updateProgress.value = null
            if (res.isFailure) {
                val reason = res.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                _updateStatusMsg.value = reason ?: "تعذّر تحميل التحديث — تأكد من الاتصال بالإنترنت"
            } else {
                _updateStatusMsg.value = "تم فتح مثبّت النظام. اضغط على تثبيت لإكمال التحديث"
            }
        }
    }

    private val pageCache = LruCache<Int, List<AyahEntity>>(16)

    fun getCachedPageAyahs(pageNumber: Int): List<AyahEntity> =
        pageCache.get(pageNumber.coerceIn(1, 604)) ?: emptyList()

    fun observePageAyahs(pageNumber: Int): Flow<List<AyahEntity>> {
        val safePage = pageNumber.coerceIn(1, 604)
        return repository.observeAyahsByPage(safePage).onEach { list ->
            if (list.isNotEmpty()) pageCache.put(safePage, list)
        }
    }

    fun prefetchAdjacentPages(pageNumber: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            listOf(pageNumber - 1, pageNumber + 1)
                .filter { it in 1..604 && pageCache.get(it) == null }
                .forEach { adj ->
                    val data = repository.observeAyahsByPage(adj).first()
                    if (data.isNotEmpty()) pageCache.put(adj, data)
                }
        }
    }

    fun observeAdhkarItems(categoryId: Int): Flow<List<AdhkarItemEntity>> =
        repository.observeAdhkarItems(categoryId)

    suspend fun getTafsirForAyah(surahId: Int, ayahNumber: Int): List<TafsirEntryEntity> =
        repository.getTafsirForAyah(surahId, ayahNumber)

    private var quranSearchJob: kotlinx.coroutines.Job? = null
    fun searchQuran(query: String) {
        quranSearchJob?.cancel()
        _searchResults.value = emptyList()
        if (query.trim().length < 2) return
        quranSearchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(180)
            _searchResults.value = repository.searchQuran(query)
        }
    }

    private var tafsirSearchJob: kotlinx.coroutines.Job? = null
    fun searchTafsir(query: String) {
        tafsirSearchJob?.cancel()
        _tafsirSearchResults.value = emptyList()
        if (query.trim().length < 2) return
        tafsirSearchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(180)
            _tafsirSearchResults.value = repository.searchTafsir(query)
        }
    }

    fun saveLastRead(surahId: Int, ayahNumber: Int, pageNumber: Int) {
        viewModelScope.launch {
            repository.saveLastRead(surahId, ayahNumber, pageNumber)
        }
    }

    fun addBookmark(surahId: Int, ayahNumber: Int, pageNumber: Int, label: String) {
        viewModelScope.launch {
            repository.addBookmark(surahId, ayahNumber, pageNumber, label)
        }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.deleteBookmark(bookmark) }
    }

    fun toggleFavoriteAyah(ayah: AyahEntity, isCurrentlyFav: Boolean) {
        viewModelScope.launch { repository.toggleFavoriteAyah(ayah, isCurrentlyFav) }
    }

    fun toggleAdhkarFavorite(itemId: Int, isFavorite: Boolean) {
        viewModelScope.launch { repository.toggleAdhkarFavorite(itemId, isFavorite) }
    }

    fun toggleStoryFavorite(storyId: Int, isFavorite: Boolean) {
        viewModelScope.launch { repository.toggleStoryFavorite(storyId, isFavorite) }
    }

    internal fun activityFor(days: List<String>) = repository.weeklyTasbih(days)
        .map { repository.activity.summary(days, it) }

    internal fun pageViewed(page: Int) = repository.activity.recordPage(page)
    internal fun cardCompleted() = repository.activity.completeCard()
    internal fun recordIstighfar() = viewModelScope.launch { repository.recordIstighfar() }

    fun incrementTasbih(preset: TasbihPresetEntity) {
        viewModelScope.launch {
            repository.incrementTasbih(preset)
            settingsRepository.setLastTasbihPresetId(preset.id)
        }
    }

    fun decrementTasbih(preset: TasbihPresetEntity) {
        viewModelScope.launch { repository.decrementTasbih(preset) }
    }

    fun setDailyTasbihGoal(goal: Int) = viewModelScope.launch { settingsRepository.setDailyTasbihGoal(goal) }

    fun resetTasbih(preset: TasbihPresetEntity) {
        viewModelScope.launch { repository.resetTasbihCounter(preset) }
    }

    fun addCustomTasbih(phrase: String, target: Int) {
        viewModelScope.launch { repository.addCustomTasbih(phrase, target) }
    }

    fun deleteCustomTasbih(preset: TasbihPresetEntity) {
        viewModelScope.launch { repository.deleteCustomTasbih(preset) }
    }

    fun startPackageDownload(bookKey: String) = repository.enqueueTafsirDownload(bookKey)
    fun pauseOrCancelDownload(bookKey: String) = viewModelScope.launch { repository.pauseDownload(bookKey) }
    fun deleteOptionalPackage(packageKey: String) {
        viewModelScope.launch { repository.deleteOptionalPackage(packageKey) }
    }

    // Settings
    fun setDarkMode(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDarkMode(enabled) }
    fun versesOf(id: Int) = repository.versesOf(id)
    fun setTimedScene(value: Boolean) = viewModelScope.launch { settingsRepository.setTimedScene(value) }
    fun setThemeMode(mode: String) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    // Read back the saved snapshot instead of a possibly stale UI StateFlow.
    private val prayerWrites = Mutex()
    private fun changePrayerSettings(context: Context, write: suspend UserSettingsRepository.() -> Unit) =
        viewModelScope.launch {
            prayerWrites.withLock {
                settingsRepository.write()
                PreAdhanReminderWorker.syncWithSettings(context.applicationContext, settingsRepository.settings.first())
            }
        }

    fun setPrayerCityName(context: Context, cityName: String) =
        changePrayerSettings(context) { setPrayerCityName(cityName) }
    fun setPreAdhanReminderEnabled(context: Context, enabled: Boolean) =
        changePrayerSettings(context) { setPreAdhanReminderEnabled(enabled) }
    fun setCalculationMethod(context: Context, methodKey: String) =
        changePrayerSettings(context) { setCalculationMethod(methodKey) }
    fun setAsrMadhab(context: Context, madhabKey: String) =
        changePrayerSettings(context) { setAsrMadhab(madhabKey) }
    fun setHighLatitudeRule(context: Context, ruleKey: String) =
        changePrayerSettings(context) { setHighLatitudeRule(ruleKey) }
    fun setPrayerOffsets(context: Context, fajr: Int, dhuhr: Int, asr: Int, maghrib: Int, isha: Int) =
        changePrayerSettings(context) { setPrayerOffsets(fajr, dhuhr, asr, maghrib, isha) }
    fun setPrayerNotificationEnabled(context: Context, prayerName: String, enabled: Boolean) =
        changePrayerSettings(context) { setPrayerNotificationEnabled(prayerName, enabled) }
    fun setNightReadingMode(enabled: Boolean) = viewModelScope.launch { settingsRepository.setNightReadingMode(enabled) }
    fun setReadingTheme(themeKey: String) = viewModelScope.launch { settingsRepository.setReadingTheme(themeKey) }
    fun setMushafFontSize(sizeSp: Float) = viewModelScope.launch { settingsRepository.setMushafFontSize(sizeSp) }
    fun setVibrationEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setVibrationEnabled(enabled) }
    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setSoundEnabled(enabled) }
    fun setDhikrReminder(context: Context, istighfar: Boolean, enabled: Boolean) =
        changePrayerSettings(context) { setDhikrReminder(istighfar, enabled) }
    fun setLastTasbihPresetId(id: Int) = viewModelScope.launch { settingsRepository.setLastTasbihPresetId(id) }
    fun startKhatmah(days: Int) = viewModelScope.launch { settingsRepository.startKhatmah(days, 1) }
    fun updateKhatmahPage(page: Int) = viewModelScope.launch { settingsRepository.updateKhatmahPage(page) }
    fun resetKhatmah() = viewModelScope.launch { settingsRepository.resetKhatmah() }

    class Factory(
        private val repository: DhikriRepository,
        private val settingsRepository: UserSettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DhikriViewModel(repository, settingsRepository) as T
    }
}

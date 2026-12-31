package com.dhikri.islamic.ui.screens
import androidx.compose.material.icons.automirrored.filled.ArrowBack

import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.dhikri.islamic.data.podcast.PodcastPlaybackService
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.dhikri.islamic.domain.util.ActivityWeek
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dhikri.islamic.data.local.entity.AyahEntity
import com.dhikri.islamic.data.local.entity.TafsirEntryEntity
import com.dhikri.islamic.domain.util.AyahImageShareHelper
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.HafsFontFamily
import com.dhikri.islamic.ui.theme.ReadingThemes
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.theme.readingThemeByKey
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

internal data class AyahReciter(
    val id: String,
    val nameArabic: String,
    val shortLabel: String
)

internal val ayahReciters = listOf(
    AyahReciter("husary", "الشيخ محمود خليل الحصري", "الحصري"),
    AyahReciter("minshawy", "الشيخ محمد صديق المنشاوي", "المنشاوي"),
    AyahReciter("abdulbasit", "الشيخ عبد الباسط عبد الصمد", "عبد الباسط")
)

internal fun ayahAudioCandidates(reciterId: String, s3: String, a3: String, globalAyahId: Int): List<String> = when (reciterId) {
    "minshawy" -> listOf(
        "https://everyayah.com/data/Minshawy_Murattal_128kbps/$s3$a3.mp3",
        "https://cdn.islamic.network/quran/audio/128/ar.minshawi/$globalAyahId.mp3"
    )
    "abdulbasit" -> listOf(
        "https://everyayah.com/data/Abdul_Basit_Murattal_64kbps/$s3$a3.mp3",
        "https://cdn.islamic.network/quran/audio/64/ar.abdulbasitmurattal/$globalAyahId.mp3"
    )
    else -> listOf(
        "https://verses.quran.foundation/Husary/mp3/$s3$a3.mp3",
        "https://cdn.islamic.network/quran/audio/128/ar.husary/$globalAyahId.mp3",
        "https://cdn.islamic.network/quran/audio/64/ar.husary/$globalAyahId.mp3",
        "https://everyayah.com/data/Husary_64kbps/$s3$a3.mp3"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafReaderScreen(
    onIndex: () -> Unit,
    onListen: (Int) -> Unit,
    initialPage: Int,
    initialSurahId: Int = 0,
    initialAyahNumber: Int = 0,
    viewModel: DhikriViewModel,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    var currentPage by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(initialPage.coerceIn(1, 604)) }
    var pendingSurahId by remember { mutableIntStateOf(if(currentPage==initialPage) initialSurahId else 0) }
    var pendingAyahNumber by remember { mutableIntStateOf(initialAyahNumber) }
    var selectedSurahOverride by remember { mutableIntStateOf(if(currentPage==initialPage) initialSurahId else 0) }
    var hasScrolledToTarget by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val cachedInitial = remember(currentPage) { viewModel.getCachedPageAyahs(currentPage) }
    val pageFlow = remember(currentPage) { viewModel.observePageAyahs(currentPage) }
    val loaded by pageFlow.collectAsState(initial = cachedInitial)
    val ayahs = loaded.takeIf { it.firstOrNull()?.pageNumber == currentPage } ?: cachedInitial
    val bookmarks by viewModel.bookmarks.collectAsState()
    val bookmark = bookmarks.firstOrNull { it.pageNumber == currentPage && it.label == "صفحة $currentPage" }
    val paragraphs = remember(ayahs,currentPage) {
        val groups=mutableListOf<MutableList<AyahEntity>>()
        for(a in ayahs) {
            if(groups.lastOrNull()?.firstOrNull()?.surahId!=a.surahId) {
                groups.add(mutableListOf())
            }
            groups.last().add(a)
        }
        groups
    }
    val surahs by viewModel.surahs.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val favoriteAyahs by viewModel.favoriteAyahs.collectAsState()

    var selectedAyah by remember { mutableStateOf<AyahEntity?>(null) }
    var selectedTafsirEntries by remember { mutableStateOf<List<TafsirEntryEntity>>(emptyList()) }
    var showThemePicker by remember { mutableStateOf(false) }
    var isFullScreen by remember { mutableStateOf(true) }
    var showAyahPlayer by remember { mutableStateOf(false) }
    var isPlayingAyahAudio by remember { mutableStateOf(false) }
    var isPausedAyahAudio by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(0) } // 0=إيقاف, 1=مرة, 2=3 مرات, 3=مستمر
    var selectedReciterId by remember { mutableStateOf("husary") }
    var remainingRepeats by remember { mutableIntStateOf(0) }
    var pendingPlayerEdge by remember { mutableIntStateOf(0) } // 1=first on next page, -1=last on prev page
    var audioStatusText by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var loadingAyah by remember { mutableStateOf(false) }
    var audioJob by remember { mutableStateOf<Job?>(null) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val currentView = LocalView.current
    val preferred = readingThemeByKey(settings.readingThemeKey)
    var readerOverride by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val palette = readerOverride?.let { readingThemeByKey(it) } ?: if (preferred.isDark == tones.dark) preferred else
        readingThemeByKey(if (tones.dark) "amoled_dark" else "parchment")

    DisposableEffect(currentView) {
        currentView.keepScreenOn = true
        onDispose { currentView.keepScreenOn = false }
    }

    DisposableEffect(context) {
        onDispose {
            audioJob?.cancel()
            audioJob = null
            runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
            runCatching { tts?.stop(); tts?.shutdown() }
        }
    }

    var speechPending by remember { mutableStateOf(false) }
    fun stopAllAudio(clearStatus: Boolean = true) {
        speechPending = false
        audioJob?.cancel()
        audioJob = null
        runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
        mediaPlayer = null
        isPlayingAyahAudio = false
        isPausedAyahAudio = false
        remainingRepeats = 0
        loadingAyah = false
        if (clearStatus) audioStatusText = null
        runCatching { tts?.stop() }
    }

    val stopScreen: () -> Unit = remember { { stopAllAudio() } }
    DisposableEffect(stopScreen) {
        onDispose { PodcastPlaybackService.dropScreenAudio(stopScreen) }
    }

    fun speakArabicMeaning(text: String) {
        stopAllAudio()
        PodcastPlaybackService.takeScreenAudio(stopScreen)
        val existing = tts
        if (existing != null) {
            existing.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word_meaning")
            return
        }
        speechPending = true
        var created: TextToSpeech? = null
        created = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS && created === tts && speechPending) {
                created?.language = Locale("ar")
                created?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word_meaning")
            }
        }
        tts = created
    }

    fun repeatCountForMode(mode: Int): Int = when (mode) {
        1 -> 1
        2 -> 2
        else -> 0
    }

    // Fast cached single-ayah pronunciation (64kbps -> ~35KB, downloads in ~0.3s and plays from local cache!)
    fun playAyahPronunciation(surahId: Int, ayahNumber: Int, globalAyahId: Int) {
        stopAllAudio()
        PodcastPlaybackService.takeScreenAudio(stopScreen)
        remainingRepeats = repeatCountForMode(repeatMode)
        val s3 = "%03d".format(java.util.Locale.ROOT, surahId)
        val a3 = "%03d".format(java.util.Locale.ROOT, ayahNumber)
        loadingAyah = true
        audioStatusText = "جارٍ تحميل التلاوة…"

        val reciter = ayahReciters.firstOrNull { it.id == selectedReciterId } ?: ayahReciters.first()
        audioJob = scope.launch {
            val cacheDir = File(context.cacheDir, "ayah_audio/${reciter.id}").apply { mkdirs() }
            val localFile = File(cacheDir, "${s3}_${a3}.mp3")

            val ready = if (localFile.exists() && localFile.length() > 1500L) {
                true
            } else {
                withContext(Dispatchers.IO) {
                    val candidates = ayahAudioCandidates(reciter.id, s3, a3, globalAyahId)
                    var success = false
                    for (urlStr in candidates) {
                        val downloaded = runCatching {
                            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 7_000
                                readTimeout = 9_000
                                instanceFollowRedirects = true
                                setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                            }
                            if (conn.responseCode == 200) {
                                val tmpFile = File.createTempFile("${s3}_${a3}_", ".tmp", cacheDir)
                                val expectedLen = conn.contentLengthLong
                                conn.inputStream.use { inp ->
                                    tmpFile.outputStream().use { out -> inp.copyTo(out) }
                                }
                                conn.disconnect()
                                val validSize = tmpFile.length() > 1500L && (expectedLen <= 0L || tmpFile.length() >= expectedLen)
                                if (validSize) {
                                    if (localFile.exists()) localFile.delete()
                                    tmpFile.renameTo(localFile)
                                } else {
                                    tmpFile.delete()
                                    false
                                }
                            } else {
                                conn.disconnect()
                                false
                            }
                        }.getOrDefault(false)
                        if (downloaded) {
                            success = true
                            break
                        }
                    }
                    success
                }
            }

            loadingAyah = false
            if (!ready) {
                isPlayingAyahAudio = false
                audioStatusText = "تحتاج اتصال إنترنت سريع لسماع نطق الآية"
                return@launch
            }

            runCatching {

                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(localFile.absolutePath)
                    prepare()
                    setOnCompletionListener { player ->
                        if (repeatMode == 3) {
                            runCatching {
                                player.seekTo(0)
                                player.start()
                            }.onFailure {
                                isPlayingAyahAudio = false
                                isPausedAyahAudio = false
                                audioStatusText = null
                            }
                        } else if (remainingRepeats > 0) {
                            remainingRepeats--
                            runCatching {
                                player.seekTo(0)
                                player.start()
                            }.onFailure {
                                isPlayingAyahAudio = false
                                isPausedAyahAudio = false
                                audioStatusText = null
                            }
                        } else {
                            isPlayingAyahAudio = false
                            isPausedAyahAudio = false
                            audioStatusText = "انتهت تلاوة الآية"
                        }
                    }
                    start()
                }
                mediaPlayer = mp
                isPlayingAyahAudio = true
                isPausedAyahAudio = false
                audioStatusText = "يُقرأ الآن بصوت ${reciter.shortLabel}"
            }.onFailure {
                isPlayingAyahAudio = false
                isPausedAyahAudio = false
                audioStatusText = "تعذّر تشغيل الصوت"
            }
        }
    }

    fun togglePlayPause(ayah: AyahEntity) {
        val mp = mediaPlayer
        if (isPlayingAyahAudio && mp != null) {
            runCatching { mp.pause() }
            isPlayingAyahAudio = false
            isPausedAyahAudio = true
            audioStatusText = "متوقف مؤقتًا"
        } else if (isPausedAyahAudio && mp != null) {
            runCatching { mp.start() }
            isPlayingAyahAudio = true
            isPausedAyahAudio = false
            audioStatusText = "يُقرأ الآن بصوت ${(ayahReciters.firstOrNull { it.id == selectedReciterId } ?: ayahReciters.first()).shortLabel}"
        } else {
            playAyahPronunciation(ayah.surahId, ayah.ayahNumber, ayah.id)
        }
    }

    fun movePlayerAyah(step: Int) {
        val current = selectedAyah ?: return
        val idx = ayahs.indexOfFirst { it.id == current.id }
        if (idx >= 0) {
            val targetIdx = idx + step
            if (targetIdx in ayahs.indices) {
                val nextAyah = ayahs[targetIdx]
                selectedAyah = nextAyah
                playAyahPronunciation(nextAyah.surahId, nextAyah.ayahNumber, nextAyah.id)
            } else if (step > 0 && currentPage < 604) {
                stopAllAudio()
                pendingPlayerEdge = 1
                pendingSurahId = 0
                pendingAyahNumber = 0
                selectedSurahOverride = 0
                hasScrolledToTarget = false
                currentPage++
            } else if (step < 0 && currentPage > 1) {
                stopAllAudio()
                pendingPlayerEdge = -1
                pendingSurahId = 0
                pendingAyahNumber = 0
                selectedSurahOverride = 0
                hasScrolledToTarget = false
                currentPage--
            }
        }
    }

    LaunchedEffect(currentPage) {
        if (pendingSurahId <= 0) {
            listState.scrollToItem(0)
        }
        viewModel.prefetchAdjacentPages(currentPage)
    }

    LaunchedEffect(currentPage, ayahs, pendingPlayerEdge) {
        if (pendingPlayerEdge != 0 && ayahs.isNotEmpty() && showAyahPlayer) {
            val edgeAyah = if (pendingPlayerEdge > 0) ayahs.first() else ayahs.last()
            pendingPlayerEdge = 0
            selectedAyah = edgeAyah
            playAyahPronunciation(edgeAyah.surahId, edgeAyah.ayahNumber, edgeAyah.id)
        }
    }

    LaunchedEffect(currentPage, ayahs, pendingSurahId, pendingAyahNumber) {
        if (pendingSurahId > 0 && ayahs.isNotEmpty() && !hasScrolledToTarget) {
            val targetIdx = ayahs.indexOfFirst { ayah ->
                ayah.surahId == pendingSurahId && (pendingAyahNumber <= 0 || ayah.ayahNumber == pendingAyahNumber)
            }.takeIf { it >= 0 } ?: ayahs.indexOfFirst { it.surahId == pendingSurahId }
            if (targetIdx >= 0) {
                listState.scrollToItem(paragraphs.indexOfFirst { ayahs[targetIdx] in it }.coerceAtLeast(0))
            }
            hasScrolledToTarget = true
            pendingSurahId = 0
            pendingAyahNumber = 0
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { scrolling ->
                if (scrolling && hasScrolledToTarget) {
                    selectedSurahOverride = 0
                }
            }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val visiblePage = currentPage.takeIf {
        ayahs.isNotEmpty() && pendingSurahId <= 0 && selectedAyah == null && !showAyahPlayer && !showThemePicker
    }
    LaunchedEffect(lifecycle, visiblePage) {
        val page = visiblePage ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            kotlinx.coroutines.delay(ActivityWeek.VIEW_TIME_MS)
            viewModel.pageViewed(page)
        }
    }

    LaunchedEffect(currentPage, ayahs, pendingSurahId, selectedSurahOverride) {
        if (pendingSurahId <= 0) {
            val targetToSave = if (selectedSurahOverride > 0) {
                ayahs.firstOrNull { it.surahId == selectedSurahOverride } ?: ayahs.firstOrNull()
            } else {
                ayahs.firstOrNull()
            }
            targetToSave?.let { first ->
                viewModel.saveLastRead(first.surahId, first.ayahNumber, currentPage)
            }
        }
    }

    LaunchedEffect(selectedAyah) {
        val a = selectedAyah
        selectedTafsirEntries = if (a != null) {
            viewModel.getTafsirForAyah(a.surahId, a.ayahNumber)
                .filterNot { it.bookKey == "arabic_seraj" && it.textContent.isBlank() && it.footnotes.isNullOrBlank() }
        } else {
            emptyList()
        }
    }

    BackHandler(enabled = showAyahPlayer || selectedAyah != null || showThemePicker || !isFullScreen) {
        when {
            showAyahPlayer -> {
                stopAllAudio()
                showAyahPlayer = false
            }
            showThemePicker -> showThemePicker = false
            selectedAyah != null -> {
                stopAllAudio()
                selectedAyah = null
            }
            !isFullScreen -> isFullScreen = true
        }
    }

    val visibleAyah by remember(ayahs, paragraphs) {
        derivedStateOf {
            if (ayahs.isEmpty()) null
            else paragraphs.getOrNull(listState.firstVisibleItemIndex)?.firstOrNull()
        }
    }
    val activeAyah = visibleAyah ?: ayahs.firstOrNull()
    val displaySurahId = if (selectedSurahOverride > 0) selectedSurahOverride else (activeAyah?.surahId ?: 1)
    val headerSurah = surahs.firstOrNull { it.id == displaySurahId }

    var fold by remember { mutableFloatStateOf(0f) }
    var turning by remember { mutableStateOf(false) }
    fun turnPage(step: Int) {
        if (turning) return
        val from = currentPage
        val destination = (from + step).coerceIn(1,604)
        val direction = if (step < 0) -1f else 1f
        turning = true
        scope.launch {
            try {
                val flip = androidx.compose.animation.core.Animatable(fold)
                if (from != destination) {
                    flip.animateTo(direction, androidx.compose.animation.core.tween(165)) { fold = value }
                    if (currentPage != from) return@launch
                    pendingSurahId = 0
                    pendingAyahNumber = 0
                    selectedSurahOverride = 0
                    hasScrolledToTarget = false
                    currentPage = destination
                    flip.snapTo(-direction)
                    fold = -direction
                }
                flip.animateTo(0f, androidx.compose.animation.core.tween(180)) { fold = value }
            } finally { fold = 0f; turning = false }
        }
    }
    fun arabic(n:Int) = n.toString().map { '٠' + it.digitToInt() }.joinToString("")
    val paper = palette.background
    val ink = palette.textColor
    val trim = palette.accentColor
    val opening = currentPage <= 2
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val paperDensity = androidx.compose.ui.platform.LocalDensity.current
    val juz = activeAyah?.juzNumber ?: 1
    val part = if(juz==1) "الجزء الأول" else "الجزء ${arabic(juz)}"
    val title = headerSurah?.nameArabic.orEmpty()
    var menuVisible by remember { mutableStateOf(false) }
    if(menuVisible) {
        var search by remember { mutableStateOf("") }
        fun clean(value:String) = value.trim().removePrefix("سورة").trim()
            .replace('أ','ا').replace('إ','ا').replace('آ','ا')
        val q=clean(search)
        val results=surahs.filter { clean(it.nameArabic).contains(q) || q.toIntOrNull()==it.id }
        ModalBottomSheet(onDismissRequest={menuVisible=false},containerColor=paper,contentColor=ink,
            sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            Column(Modifier.fillMaxWidth().fillMaxHeight(.85f).padding(horizontal=16.dp).imePadding()) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick={
                        val key=if(palette.isDark) "parchment" else "amoled_dark"
                        readerOverride=key
                        viewModel.setReadingTheme(key)
                    }) {
                        Icon(if(palette.isDark) Icons.Default.LightMode else Icons.Default.DarkMode,null,tint=trim)
                        Text(if(palette.isDark) " نهاري" else " ليلي",color=ink)
                    }
                    TextButton(onClick={viewModel.setMushafFontSize(settings.mushafFontSizeSp+2f)},enabled=settings.mushafFontSizeSp<42f) {Text("أ+ تكبير",color=ink)}
                    TextButton(onClick={viewModel.setMushafFontSize(settings.mushafFontSizeSp-2f)},enabled=settings.mushafFontSizeSp>18f) {Text("أ− تصغير",color=ink)}
                }
                OutlinedTextField(search,{search=it},modifier=Modifier.fillMaxWidth(),singleLine=true,
                    leadingIcon={Icon(Icons.Default.Search,null,tint=trim)},placeholder={Text("ابحث باسم السورة أو رقمها",color=trim)},
                    colors=OutlinedTextFieldDefaults.colors(focusedTextColor=ink,unfocusedTextColor=ink,cursorColor=trim,
                        focusedBorderColor=trim,unfocusedBorderColor=trim.copy(.6f)),shape=RoundedCornerShape(14.dp))
                Text("فهرس السور",Modifier.padding(vertical=10.dp),color=trim,fontWeight=FontWeight.Bold)
                if(results.isEmpty()) Text("لا توجد سورة بهذا الاسم أو الرقم",color=ink)
                LazyColumn(Modifier.weight(1f)) {
                    items(results,key={it.id}) { surah ->
                        Row(Modifier.fillMaxWidth().clickable {
                            selectedSurahOverride=surah.id
                            pendingSurahId=surah.id
                            pendingAyahNumber=1
                            hasScrolledToTarget=false
                            currentPage=surah.startPage
                            menuVisible=false
                        }.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(arabic(surah.id),Modifier.width(42.dp),color=trim)
                            Text(surah.nameArabic,Modifier.weight(1f),fontFamily=HafsFontFamily,fontSize=22.sp,color=ink)
                            Text("ص ${arabic(surah.startPage)}",color=trim)
                        }
                        HorizontalDivider(color=trim.copy(.18f))
                    }
                }
            }
        }
    }
    Scaffold(
        containerColor = paper,
        topBar = {
            if (isFullScreen) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().height(44.dp).clickable { isFullScreen=false }.padding(horizontal=12.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                    IconButton(onClick={menuVisible=true}) { Icon(Icons.Default.Menu,"فهرس السور وأدوات القراءة",tint=trim) }
                    Text(part,Modifier.weight(1f),color=trim,fontSize=14.sp)
                    Text(title,color=trim,fontSize=14.sp)
                }
            } else {
                Row(Modifier.fillMaxWidth().statusBarsPadding().height(48.dp),verticalAlignment=Alignment.CenterVertically) {
                    IconButton(onClick=onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack,"رجوع",tint=palette.accentColor) }
                    Text(headerSurah?.let { "سورة ${it.nameArabic}" } ?: "المصحف الشريف",Modifier.weight(1f).padding(start=48.dp),fontSize=14.sp,color=palette.textColor,textAlign=TextAlign.Center)
                    IconButton(onClick={
                        readerOverride=if(palette.isDark) "parchment" else "amoled_dark"
                        viewModel.setReadingTheme(readerOverride!!)
                    }) { Icon(if(palette.isDark) Icons.Default.LightMode else Icons.Default.DarkMode,"تبديل وضع القراءة",tint=palette.accentColor) }
                    IconButton(onClick={isFullScreen=!isFullScreen}) { Icon(if(isFullScreen) Icons.Default.MoreVert else Icons.Default.Fullscreen,"أدوات القراءة",tint=palette.accentColor) }
                }
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top=48.dp),horizontalArrangement=Arrangement.Center) {
                    IconButton(onClick = {
                        if (bookmark != null) viewModel.deleteBookmark(bookmark)
                        else activeAyah?.let { viewModel.addBookmark(it.surahId,it.ayahNumber,currentPage,"صفحة $currentPage") }
                    }) {
                        Icon(if (bookmark == null) Icons.Default.BookmarkBorder else Icons.Default.Bookmark,
                            if (bookmark == null) "حفظ الصفحة" else "إزالة حفظ الصفحة")
                    }
                    IconButton(onClick = { showThemePicker = true }) {
                        Icon(Icons.Default.Palette, contentDescription = "ألوان القراءة لراحة العين")
                    }
                }
            }
        },
        bottomBar = {
            if (isFullScreen) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=12.dp,vertical=4.dp),
                    horizontalArrangement=if(currentPage%2==1) Arrangement.Start else Arrangement.End) {
                    Box(Modifier.clickable { isFullScreen=false }.padding(vertical=6.dp)
                        .border(1.dp,trim.copy(.7f),RoundedCornerShape(24.dp)).padding(horizontal=18.dp,vertical=2.dp)) {
                        Text(arabic(currentPage),fontSize=13.sp,color=trim)
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().background(palette.background).navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
                        TextButton(onClick={ turnPage(1) },enabled=currentPage<604) { Text("التالية ‹",color=palette.accentColor) }
                        Text("صفحة $currentPage",color=palette.textColor)
                        TextButton(onClick={ turnPage(-1) },enabled=currentPage>1) { Text("› السابقة",color=palette.accentColor) }
                    }
                    HorizontalDivider(color=palette.dividerColor)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
                        Button(onClick={ onListen(displaySurahId) },enabled=activeAyah!=null,
                            colors=ButtonDefaults.buttonColors(containerColor=SoftGold,contentColor=EmeraldDark),
                            contentPadding=PaddingValues(horizontal=12.dp)) {
                            Icon(Icons.Default.PlayArrow,null)
                            Text("استمع للسورة")
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (!isFullScreen) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick={ viewModel.setMushafFontSize(settings.mushafFontSizeSp-2f) }) { Text("أ−",color=palette.accentColor,fontSize=18.sp) }
                    Text("الجزء ${activeAyah?.juzNumber ?: 1}  •  الحزب ${activeAyah?.hizbNumber ?: 1}",color=palette.textColor)
                    TextButton(onClick={ viewModel.setMushafFontSize(settings.mushafFontSizeSp+2f) }) { Text("أ+",color=palette.accentColor,fontSize=18.sp) }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal=10.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize()
                        .pointerInput(currentPage) {
                            detectHorizontalDragGestures(
                                onDragCancel = { turnPage(0) },
                                onDragEnd = { turnPage(when { fold > .13f -> 1; fold < -.13f -> -1; else -> 0 }) }
                            ) { change, dx ->
                                if (!turning) {
                                    change.consume()
                                    fold = (fold + dx / size.width.coerceAtLeast(1)).coerceIn(-.88f,.88f)
                                }
                            }
                        }
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(if (fold > 0f) 1f else 0f, .5f)
                            rotationY = -88f * fold
                            cameraDistance = 18f * density
                        }
                        .drawWithContent {
                            drawContent()
                            if (fold != 0f) {
                                val shadow = Color.Black.copy(alpha = kotlin.math.abs(fold) * .32f)
                                val stops = listOf(shadow, tones.ink.copy(alpha=.13f),Color.Transparent)
                                drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(if (fold > 0f) stops else stops.reversed()))
                            }
                        }.illumination(trim),
                    shape = RoundedCornerShape(28.dp,6.dp,28.dp,6.dp),
                    border = BorderStroke(1.dp,trim),
                    color = paper
                ) {
                    BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp)
                        .border(1.dp,trim.copy(.55f),RoundedCornerShape(22.dp,4.dp,22.dp,4.dp))
                        .padding(horizontal=15.dp,vertical=18.dp)) {
                    val pageWidth=constraints.maxWidth
                    val pageHeight=constraints.maxHeight
                    val requested=settings.mushafFontSizeSp
                    val font = remember(paragraphs,pageWidth,pageHeight,requested,paperDensity,opening,measurer) {
                        val body=paragraphs.map { group -> group.joinToString(" ") { v ->
                            v.textHafsV20+" ﴿"+arabic(v.ayahNumber)+"﴾"+(if(v.isSajdah==1) " ۩" else "")
                        } }
                        val headers=ayahs.filter { it.ayahNumber==1 }
                        val room=pageHeight-with(paperDensity) { (headers.size*48 + headers.count { it.surahId!=1 && it.surahId!=9 }*46 + body.size*8).dp.roundToPx() }
                        var low=14f
                        var high=with(paperDensity){ (pageWidth.toDp().value / 13.5f).coerceIn(22f,34f) }
                        repeat(6) {
                            val mid=(low+high)/2f
                            val h=body.sumOf { line -> measurer.measure(line,
                                style=androidx.compose.ui.text.TextStyle(fontFamily=HafsFontFamily,fontSize=mid.sp,lineHeight=(mid*1.85f).sp),
                                constraints=androidx.compose.ui.unit.Constraints(maxWidth=pageWidth)).size.height }
                            if(h<=room) low=mid else high=mid
                        }
                        (low+requested-26f).coerceIn(14f,48f)
                    }
                    LazyColumn(state=listState,modifier=Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center) {
                        items(paragraphs,key={it.first().id}) { verses ->
                            val first=verses.first()
                            if(first.ayahNumber==1) {
                                val name=surahs.firstOrNull { it.id==first.surahId }?.nameArabic.orEmpty()
                                HorizontalDivider(color=palette.dividerColor)
                                Text("✧   سورة $name   ✧",Modifier.fillMaxWidth().background(palette.surface).padding(vertical=8.dp),
                                    color=trim,textAlign=TextAlign.Center,fontSize=16.sp)
                                HorizontalDivider(color=palette.dividerColor)
                                if(first.surahId!=1 && first.surahId!=9) {
                                    Text("بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ",Modifier.fillMaxWidth().padding(top=8.dp),
                                        fontFamily=HafsFontFamily,fontSize=22.sp,
                                        color=palette.textColor,textAlign=TextAlign.Center)
                                }
                            }
                            val text=remember(verses,favoriteAyahs,palette,trim) {
                                buildAnnotatedString {
                                    verses.forEachIndexed { index,verse ->
                                        if(index>0) append(" ")
                                        withLink(LinkAnnotation.Clickable("ayah-${verse.id}") {
                                            selectedSurahOverride=verse.surahId
                                            selectedAyah=verse
                                        }) {
                                            append(verse.textHafsV20)
                                            val number=verse.ayahNumber.toString().map { '٠' + it.digitToInt() }.joinToString("")
                                            withStyle(SpanStyle(color=trim)) {
                                                append(" ﴿$number﴾")
                                                if(verse.isSajdah==1) append(" ۩")
                                                if(favoriteAyahs.any { it.ayahId==verse.id }) append(" ★")
                                            }
                                        }
                                    }
                                }
                            }
                            Text(text,Modifier.fillMaxWidth().padding(vertical=4.dp),fontFamily=HafsFontFamily,
                                fontSize=font.sp,lineHeight=(font*1.85f).sp,
                                color=ink,textAlign=if(opening) TextAlign.Center else TextAlign.Justify)
                        }
                        }
                    }
                }

            }
        }
    }

    if (showThemePicker) {
        ModalBottomSheet(onDismissRequest = { showThemePicker = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("اختر لون القراءة لراحة العين", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                ReadingThemes.forEach { theme ->
                    val isSelected = theme.key == palette.key
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            readerOverride=theme.key
                            viewModel.setReadingTheme(theme.key)
                            showThemePicker = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.background),
                        border = BorderStroke(if (isSelected) 2.5.dp else 1.dp, if (isSelected) theme.accentColor else theme.dividerColor)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(22.dp).clip(CircleShape).background(theme.accentColor))
                                Text(theme.labelArabic, color = theme.textColor, fontWeight = FontWeight.Bold)
                            }
                            if (isSelected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = theme.accentColor)
                        }
                    }
                }
            }
        }
    }

    selectedAyah?.let { ayah ->
        val surahName = surahs.firstOrNull { it.id == ayah.surahId }?.nameArabic ?: ""
        val isFav = favoriteAyahs.any { it.ayahId == ayah.id }

        ModalBottomSheet(
            onDismissRequest = {
                stopAllAudio()
                selectedAyah = null
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("سورة $surahName — آية ${ayah.ayahNumber}", style = MaterialTheme.typography.titleLarge, color = tones.accent)
                Text(ayah.textHafsV20, fontFamily = HafsFontFamily, fontSize = 22.sp, lineHeight = 38.sp)

                Button(
                    onClick = {
                        if (selectedReciterId != "husary") stopAllAudio()
                        selectedReciterId = "husary"
                        repeatMode = 0
                        togglePlayPause(ayah)
                    },
                    enabled = !loadingAyah,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tones.panel, contentColor = tones.accent)
                ) {
                    Icon(if (isPlayingAyahAudio) Icons.Default.Pause else Icons.Default.PlayCircleFilled, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(when {
                        isPlayingAyahAudio -> "إيقاف مؤقت"
                        isPausedAyahAudio -> "متابعة الاستماع"
                        else -> "استماع بصوت الحصري"
                    }, fontWeight = FontWeight.Bold)
                }

                audioStatusText?.let { msg ->
                    Text(msg, fontSize = 12.sp, color = tones.accent, fontWeight = FontWeight.SemiBold)
                }

                // Sleek Icon + 1-Line Label Quick Actions Row (zero broken Arabic text)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AyahActionChip(
                        icon = Icons.Default.BookmarkAdd,
                        label = "علامة",
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.addBookmark(ayah.surahId, ayah.ayahNumber, currentPage, "سورة $surahName (آية ${ayah.ayahNumber})") }
                    )
                    AyahActionChip(
                        icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        label = if (isFav) "محفوظة" else "مفضلة",
                        highlighted = isFav,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleFavoriteAyah(ayah, isFav) }
                    )
                    AyahActionChip(
                        icon = Icons.Default.ContentCopy,
                        label = "نسخ",
                        modifier = Modifier.weight(1f),
                        onClick = { clipboard.setText(AnnotatedString("${ayah.textHafsV20} [سورة $surahName: ${ayah.ayahNumber}]")) }
                    )
                    AyahActionChip(
                        icon = Icons.Default.Image,
                        label = "صورة",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            AyahImageShareHelper.shareAyahAsImage(
                                context = context,
                                surahName = surahName,
                                ayahNumber = ayah.ayahNumber,
                                ayahText = ayah.textHafsV20
                            )
                        }
                    )
                    AyahActionChip(
                        icon = Icons.Default.Share,
                        label = "نص",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "﴿${ayah.textHafsV20}﴾ [سورة $surahName: ${ayah.ayahNumber}]\nعبر تطبيق ذِكري")
                            }
                            context.startActivity(Intent.createChooser(share, "مشاركة الآية"))
                        }
                    )
                }

                HorizontalDivider()

                if (selectedTafsirEntries.isEmpty()) {
                    Text("التفسير غير محمّل لهذه الآية. يمكنك تنزيله من مركز التنزيلات.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        stopAllAudio()
                        selectedAyah = null
                        onOpenDownloads()
                    }) { Text("فتح مركز التنزيلات") }
                } else {
                    selectedTafsirEntries.forEach { entry ->
                        val label = when (entry.bookKey) {
                            "arabic_moyassar" -> "التفسير الميسر"
                            "arabic_seraj" -> "معاني الكلمات (السراج)"
                            "arabic_mokhtasar" -> "المختصر في التفسير"
                            else -> entry.bookKey
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(0.8.dp, tones.accent.copy(alpha = 0.3f))
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, fontWeight = FontWeight.Bold, color = tones.accent)
                                    IconButton(onClick = { speakArabicMeaning(entry.textContent) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.RecordVoiceOver, contentDescription = "نطق الشرح", tint = tones.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(entry.textContent, lineHeight = 24.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    val currentPlayerAyah = selectedAyah
    if (showAyahPlayer && currentPlayerAyah != null) {
        val playerAyah = currentPlayerAyah
        val playerSurah = surahs.firstOrNull { it.id == playerAyah.surahId }
        val playerSurahName = playerSurah?.nameArabic ?: ""
        val totalAyahsInSurah = playerSurah?.ayahCount ?: 0
        val idxInPage = ayahs.indexOfFirst { it.id == playerAyah.id }
        val canGoPrev = idxInPage > 0 || currentPage > 1
        val canGoNext = (idxInPage >= 0 && idxInPage < ayahs.lastIndex) || currentPage < 604
        val repeatLabel = when (repeatMode) {
            1 -> "مرة"
            2 -> "3 مرات"
            3 -> "مستمر ∞"
            else -> "إيقاف"
        }

        Dialog(
            onDismissRequest = {
                stopAllAudio()
                showAyahPlayer = false
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = tones.panel
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مشغل الآية — سورة $playerSurahName",
                                color = tones.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = (ayahReciters.firstOrNull { it.id == selectedReciterId } ?: ayahReciters.first()).nameArabic,
                                color = tones.ink.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tones.accent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = if (totalAyahsInSurah > 0) "آية ${playerAyah.ayahNumber} / $totalAyahsInSurah" else "آية ${playerAyah.ayahNumber}",
                                color = tones.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                stopAllAudio()
                                showAyahPlayer = false
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق المشغل", tint = tones.ink)
                        }
                    }

                    // Center Ayah Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 18.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = tones.surface(Color(0xFF122B4F)),
                        border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "﴿ الآية ${playerAyah.ayahNumber} ﴾",
                                color = tones.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = playerAyah.textHafsV20,
                                fontFamily = HafsFontFamily,
                                fontSize = 25.sp,
                                lineHeight = 44.sp,
                                color = tones.ink,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Status + Controls
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ayahReciters.forEach { rec ->
                                val isSel = rec.id == selectedReciterId
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (selectedReciterId != rec.id) {
                                                selectedReciterId = rec.id
                                                playAyahPronunciation(playerAyah.surahId, playerAyah.ayahNumber, playerAyah.id)
                                            }
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) tones.accent else tones.surface(Color(0xFF193764)),
                                    border = BorderStroke(1.dp, if (isSel) tones.accent else tones.accent.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = rec.shortLabel,
                                        color = if (isSel) tones.panel else tones.ink,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = tones.ink.copy(alpha = 0.05f),
                            border = BorderStroke(0.8.dp, tones.ink.copy(alpha = 0.12f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (isPlayingAyahAudio) Color(0xFF34D399) else tones.accent)
                                    )
                                    Text(
                                        text = audioStatusText ?: "جاهز للتشغيل",
                                        color = tones.ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "التكرار: $repeatLabel",
                                    color = tones.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = tones.surface(Color(0xFF122B4F)),
                            border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        FilledTonalIconButton(
                                            onClick = { movePlayerAyah(-1) },
                                            enabled = canGoPrev,
                                            modifier = Modifier.size(54.dp),
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = tones.surface(Color(0xFF193764)),
                                                contentColor = tones.ink
                                            )
                                        ) {
                                            Icon(Icons.Default.SkipPrevious, contentDescription = "الآية السابقة", modifier = Modifier.size(28.dp))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("السابقة", color = tones.ink.copy(alpha = 0.8f), fontSize = 11.sp)
                                    }

                                    FilledIconButton(
                                        onClick = { togglePlayPause(playerAyah) },
                                        modifier = Modifier.size(72.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = SoftGold,
                                            contentColor = tones.panel
                                        )
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingAyahAudio) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlayingAyahAudio) "إيقاف مؤقت" else "تشغيل",
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        FilledTonalIconButton(
                                            onClick = { movePlayerAyah(1) },
                                            enabled = canGoNext,
                                            modifier = Modifier.size(54.dp),
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = tones.surface(Color(0xFF193764)),
                                                contentColor = tones.ink
                                            )
                                        ) {
                                            Icon(Icons.Default.SkipNext, contentDescription = "الآية التالية", modifier = Modifier.size(28.dp))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("التالية", color = tones.ink.copy(alpha = 0.8f), fontSize = 11.sp)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            repeatMode = (repeatMode + 1) % 4
                                            remainingRepeats = repeatCountForMode(repeatMode)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (repeatMode != 0) tones.accent.copy(alpha = 0.2f) else tones.surface(Color(0xFF193764)),
                                            contentColor = if (repeatMode != 0) tones.accent else tones.ink
                                        ),
                                        border = BorderStroke(1.dp, if (repeatMode != 0) tones.accent else tones.accent.copy(alpha = 0.35f))
                                    ) {
                                        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تكرار: $repeatLabel", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            stopAllAudio(clearStatus = false)
                                            audioStatusText = "تم الإيقاف"
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color(0xFF3B1D2A),
                                            contentColor = Color(0xFFFCA5A5)
                                        ),
                                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f))
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("إيقاف", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        AyahImageShareHelper.shareAyahAsImage(
                                            context = context,
                                            surahName = playerSurahName,
                                            ayahNumber = playerAyah.ayahNumber,
                                            ayahText = playerAyah.textHafsV20
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = SoftGold.copy(alpha = 0.14f),
                                        contentColor = tones.accent
                                    ),
                                    border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.6f))
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("مشاركة الآية كصورة", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AyahActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) tones.accent.copy(alpha = 0.22f) else EmeraldDark.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (highlighted) tones.accent else tones.accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tones.accent, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                color = tones.ink,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

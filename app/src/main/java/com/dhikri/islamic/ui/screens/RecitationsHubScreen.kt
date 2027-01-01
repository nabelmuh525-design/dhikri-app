package com.dhikri.islamic.ui.screens

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dhikri.islamic.data.podcast.PlaybackQueueItem
import com.dhikri.islamic.data.podcast.PodcastPlaybackService
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private data class QuranReciterCard(
    val id: String,
    val nameArabic: String,
    val styleArabic: String,
    val requiredArabicTokens: List<String>,
    val quranicAudioPathHint: String,
    val quranicAudioDirectUrl: String,
    val mp3QuranFallbackUrl: String,
    val gradient: List<Color>
)

private val recitersCatalog = listOf(
    QuranReciterCard(
        id = "ayyub",
        nameArabic = "محمد أيوب",
        styleArabic = "مرتّل — الحرم النبوي",
        requiredArabicTokens = listOf("محمد", "ايوب"),
        quranicAudioPathHint = "muhammad_ayyoob",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/muhammad_ayyoob/",
        mp3QuranFallbackUrl = "https://server8.mp3quran.net/ayyub/",
        gradient = listOf(Color(0xFF1A437A), Color(0xFF0B1F3B))
    ),
    QuranReciterCard(
        id = "ajm",
        nameArabic = "أحمد بن علي العجمي",
        styleArabic = "مرتّل — تلاوة خاشعة",
        requiredArabicTokens = listOf("احمد", "العجمي"),
        quranicAudioPathHint = "ahmed_ibn_3ali_al-3ajamy",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/ahmed_ibn_3ali_al-3ajamy/",
        mp3QuranFallbackUrl = "https://server10.mp3quran.net/ajm/",
        gradient = listOf(Color(0xFF2E6B4F), Color(0xFF133B28))
    ),
    QuranReciterCard(
        id = "basit",
        nameArabic = "عبد الباسط عبد الصمد",
        styleArabic = "المصحف المرتّل",
        requiredArabicTokens = listOf("عبد", "الباسط"),
        quranicAudioPathHint = "abdul_basit_murattal",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/abdul_basit_murattal/",
        mp3QuranFallbackUrl = "https://server7.mp3quran.net/basit/",
        gradient = listOf(Color(0xFF8C6B1F), Color(0xFF4A360B))
    ),
    QuranReciterCard(
        id = "husr",
        nameArabic = "محمود خليل الحصري",
        styleArabic = "المصحف المرتّل",
        requiredArabicTokens = listOf("محمود", "الحصري"),
        quranicAudioPathHint = "mahmood_khaleel_al-husaree",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/mahmood_khaleel_al-husaree/",
        mp3QuranFallbackUrl = "https://server13.mp3quran.net/husr/",
        gradient = listOf(Color(0xFF1F6A8A), Color(0xFF0E3E56))
    ),
    QuranReciterCard(
        id = "shatri",
        nameArabic = "أبو بكر الشاطري",
        styleArabic = "المصحف المرتّل",
        requiredArabicTokens = listOf("الشاطري"),
        quranicAudioPathHint = "abu_bakr_ash-shaatree",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/abu_bakr_ash-shaatree/",
        mp3QuranFallbackUrl = "https://server11.mp3quran.net/shatri/",
        gradient = listOf(Color(0xFF1F6A8A), Color(0xFF0E3E56))
    ),
    QuranReciterCard(
        id = "badr",
        nameArabic = "بدر التركي",
        styleArabic = "حفص عن عاصم • مرتّل",
        requiredArabicTokens = listOf("بدر","التركي"),
        quranicAudioPathHint = "badr-turki",
        quranicAudioDirectUrl = "https://cdn.mp3quran.net/audio/badr-turki/r1/",
        mp3QuranFallbackUrl = "https://cdn.mp3quran.net/audio/badr-turki/r1/",
        gradient = listOf(Color(0xFF1F6A8A), Color(0xFF0E3E56))
    ),
    QuranReciterCard(
        id = "minsh",
        nameArabic = "محمد صديق المنشاوي",
        styleArabic = "المصحف المرتّل",
        requiredArabicTokens = listOf("محمد", "المنشاوي"),
        quranicAudioPathHint = "muhammad_siddeeq_al-minshaawee",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/muhammad_siddeeq_al-minshaawee/",
        mp3QuranFallbackUrl = "https://server10.mp3quran.net/minsh/",
        gradient = listOf(Color(0xFF564494), Color(0xFF2B2054))
    ),
    QuranReciterCard(
        id = "maher",
        nameArabic = "ماهر المعيقلي",
        styleArabic = "إمام الحرم المكي — مرتّل",
        requiredArabicTokens = listOf("ماهر", "المعيقلي"),
        quranicAudioPathHint = "maher_256",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/maher_256/",
        mp3QuranFallbackUrl = "https://server12.mp3quran.net/maher/",
        gradient = listOf(Color(0xFF215B63), Color(0xFF0D2E33))
    ),
    QuranReciterCard(
        id = "yasser",
        nameArabic = "ياسر الدوسري",
        styleArabic = "إمام الحرم المكي — مرتّل",
        requiredArabicTokens = listOf("ياسر", "الدوسري"),
        quranicAudioPathHint = "yasser_ad-dussary",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/yasser_ad-dussary/",
        mp3QuranFallbackUrl = "https://server11.mp3quran.net/yasser/",
        gradient = listOf(Color(0xFF7B435B), Color(0xFF411D2D))
    ),
    QuranReciterCard(
        id = "s_gmd",
        nameArabic = "سعد الغامدي",
        styleArabic = "مرتّل — تلاوة هادئة",
        requiredArabicTokens = listOf("سعد", "الغامدي"),
        quranicAudioPathHint = "sa3d_al-ghaamidi",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/sa3d_al-ghaamidi/complete/",
        mp3QuranFallbackUrl = "https://server7.mp3quran.net/s_gmd/",
        gradient = listOf(Color(0xFF3E6947), Color(0xFF1B3621))
    ),
    QuranReciterCard(
        id = "shur",
        nameArabic = "سعود الشريم",
        styleArabic = "إمام الحرم المكي — مرتّل",
        requiredArabicTokens = listOf("سعود", "الشريم"),
        quranicAudioPathHint = "sa3ood_al-shuraym",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/sa3ood_al-shuraym/",
        mp3QuranFallbackUrl = "https://server7.mp3quran.net/shur/",
        gradient = listOf(Color(0xFF274C77), Color(0xFF102540))
    ),
    QuranReciterCard(
        id = "frs_a",
        nameArabic = "فارس عباد",
        styleArabic = "مرتّل — تلاوة نقية",
        requiredArabicTokens = listOf("فارس", "عباد"),
        quranicAudioPathHint = "fares",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/fares/",
        mp3QuranFallbackUrl = "https://server8.mp3quran.net/frs_a/",
        gradient = listOf(Color(0xFF7A5622), Color(0xFF3E290D))
    ),
    QuranReciterCard(
        id = "ali_jaber",
        nameArabic = "علي جابر",
        styleArabic = "إمام الحرم المكي — مرتّل",
        requiredArabicTokens = listOf("علي", "جابر"),
        quranicAudioPathHint = "abdullaah_alee_jaabir_studio",
        quranicAudioDirectUrl = "https://download.quranicaudio.com/quran/abdullaah_alee_jaabir_studio/",
        mp3QuranFallbackUrl = "https://server11.mp3quran.net/a_jbr/",
        gradient = listOf(Color(0xFF1B4965), Color(0xFF0D283A))
    )
)

private fun normalizeArabicForMatch(input: String): String {
    return input
        .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .lowercase()
        .trim()
}

private fun isExcludedStyle(text: String): Boolean {
    val norm = normalizeArabicForMatch(text)
    val banned = listOf(
        "mujawwad", "mojawwad", "مجود",
        "muallim", "معلم",
        "children", "اطفال",
        "warsh", "ورش",
        "qaloon", "قالون",
        "doori", "الدوري",
        "soosi", "السوسي",
        "shubah", "شعبه",
        "translation", "ترجمه",
        "taraweeh", "تراويح"
    )
    return banned.any { norm.contains(it) }
}

private fun fetchQuranicAudioServers(): Map<String, String> {
    val result = mutableMapOf<String, String>()
    runCatching {
        val conn = (URL("https://quranicaudio.com/api/qaris").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "DHIKRI-Android")
        }
        if (conn.responseCode == 200) {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sectionId = obj.optInt("section_id", 1)
                if (sectionId != 1) continue
                val relPath = obj.optString("relative_path").trim().trimStart('/')
                if (relPath.isBlank()) continue
                val enName = obj.optString("name")
                val arName = obj.optString("arabic_name")
                val combined = "$enName $arName $relPath"
                if (isExcludedStyle(combined)) continue

                val normAr = normalizeArabicForMatch(arName)
                val lowerPath = relPath.lowercase()
                val normalizedBase = "https://download.quranicaudio.com/quran/" +
                    if (relPath.endsWith("/")) relPath else "$relPath/"

                recitersCatalog.forEach { card ->
                    val pathMatches = lowerPath.startsWith(card.quranicAudioPathHint.lowercase())
                    val arabicMatches = normAr.isNotBlank() &&
                        card.requiredArabicTokens.all { tok -> normAr.contains(tok) }
                    if (pathMatches) {
                        result[card.id] = normalizedBase
                    } else if (arabicMatches && card.id !in result) {
                        result[card.id] = normalizedBase
                    }
                }
            }
        }
        conn.disconnect()
    }
    return result
}

private fun fetchMp3QuranMurattalServers(): Map<String, String> {
    val result = mutableMapOf<String, String>()
    runCatching {
        val conn = (URL("https://www.mp3quran.net/api/v3/reciters?language=ar").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "DHIKRI-Android")
        }
        if (conn.responseCode == 200) {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(body).optJSONArray("reciters")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val normName = normalizeArabicForMatch(obj.optString("name"))
                    val moshafs = obj.optJSONArray("moshaf") ?: continue
                    if (moshafs.length() == 0) continue

                    // Pick strictly Hafs an Asim - Murattal (complete 114 surahs, never Mujawwad/Muallim)
                    var bestServer: String? = null
                    var bestScore = -1
                    for (m in 0 until moshafs.length()) {
                        val mObj = moshafs.optJSONObject(m) ?: continue
                        val server = mObj.optString("server")
                        if (!server.startsWith("https://")) continue
                        val mName = normalizeArabicForMatch(mObj.optString("name"))
                        if (isExcludedStyle(mName) || !mName.contains("حفص") || !mName.contains("مرتل")) continue
                        val surahTotal = mObj.optInt("surah_total", 0)
                        var score = 0
                        if (surahTotal != 114) continue
                        val chapters = mObj.optString("surah_list").split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                        if (chapters != (1..114).toSet()) continue
                        if (mName.contains("حفص")) score += 5
                        if (mName.contains("مرتل")) score += 5
                        if (score > bestScore) {
                            bestScore = score
                            bestServer = if (server.endsWith("/")) server else "$server/"
                        }
                    }
                    val chosen = bestServer ?: continue

                    recitersCatalog.forEach { card ->
                        if (card.id !in result && card.requiredArabicTokens.all { tok -> normName.contains(tok) }) {
                            result[card.id] = chosen
                        }
                    }
                }
            }
        }
        conn.disconnect()
    }
    return result
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecitationsHubScreen(
    viewModel: DhikriViewModel,
    openActivePlayer: Boolean = false,
    initialSurah: Int = 0,
    initialReader: String = "",
    onRead: (Int,Int) -> Unit,
    onBack: () -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val surahs by viewModel.surahs.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val starPrefs = context.getSharedPreferences("saved_audio",0)
    var stars by remember { mutableStateOf(starPrefs.getStringSet("tracks",emptySet()).orEmpty().toSet()) }

    var selectedReciter by remember { mutableStateOf<QuranReciterCard?>(null) }
    var quranicAudioServers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var mp3QuranServers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val bgPlayback by PodcastPlaybackService.state.collectAsState()
    val playingSurahId: Int? = if (bgPlayback.showId.startsWith("quran_") && (bgPlayback.isPlaying || bgPlayback.isBuffering)) {
        bgPlayback.episodeId.substringAfterLast("_").toIntOrNull()
    } else null
    val playingSurahName: String? = if (playingSurahId != null) bgPlayback.episodeTitle else null
    var downloadingSurahId by remember { mutableStateOf<Int?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var searchSurah by remember { mutableStateOf("") }
    var showSurahPlayer by remember { mutableStateOf(false) }
    var requestedSurahId by remember { mutableStateOf<Int?>(null) }
    var requestedSurahName by remember { mutableStateOf<String?>(null) }
    var isBatchDownloading by remember { mutableStateOf(false) }
    var batchDoneCount by remember { mutableIntStateOf(0) }
    var batchTotalCount by remember { mutableIntStateOf(37) }
    var batchJob by remember { mutableStateOf<Job?>(null) }
    var handledAutoOpenPlayer by remember { mutableStateOf(false) }

    LaunchedEffect(openActivePlayer, bgPlayback.showId, bgPlayback.episodeId) {
        if (openActivePlayer && !handledAutoOpenPlayer && bgPlayback.showId.startsWith("quran_")) {
            val reciterId = bgPlayback.showId.removePrefix("quran_")
            val matchedReciter = recitersCatalog.firstOrNull { it.id == reciterId }
            if (matchedReciter != null) {
                selectedReciter = matchedReciter
                requestedSurahId = bgPlayback.episodeId.substringAfterLast("_").toIntOrNull()
                requestedSurahName = bgPlayback.episodeTitle
                showSurahPlayer = true
                handledAutoOpenPlayer = true
            }
        }
    }

    // Resolve live official QuranicAudio.com (Quran.com) + strict MP3Quran Murattal fallbacks once
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val qa = fetchQuranicAudioServers()
            val mp3 = fetchMp3QuranMurattalServers()
            quranicAudioServers = qa
            mp3QuranServers = mp3
        }
    }

    fun stopPlayback() {
        PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_STOP)
        statusMessage = null
    }

    // Keep Quran recitation playing smoothly in background & when screen is locked!
    BackHandler(enabled = selectedReciter != null) {
        selectedReciter = null
        searchSurah = ""
    }

    fun localAudioFile(reciter: QuranReciterCard, surahId: Int): File {
        val dir = File(context.filesDir, "recitations_v2/${reciter.id}").apply { mkdirs() }
        val standard = File(dir, "%03d.mp3".format(java.util.Locale.ROOT, surahId))
        if (standard.exists()) return standard
        // Preserve offline files named using the device locale in older builds.
        val previous = File(dir, "%03d.mp3".format(java.util.Locale.getDefault(), surahId))
        return if (previous.exists()) previous else standard
    }

    fun candidateUrls(reciter: QuranReciterCard, surahId: Int): List<String> {
        val fileName = "%03d.mp3".format(java.util.Locale.ROOT, surahId)
        val preferred = reciter.id in setOf("husr","shur","shatri","badr")
        val bases = listOfNotNull(
            mp3QuranServers[reciter.id]?.takeIf { preferred },
            reciter.mp3QuranFallbackUrl.takeIf { preferred },
            quranicAudioServers[reciter.id],
            reciter.quranicAudioDirectUrl,
            mp3QuranServers[reciter.id],
            reciter.mp3QuranFallbackUrl
        ).distinct()
        return bases.map { base ->
            val clean = if (base.endsWith("/")) base else "$base/"
            "$clean$fileName"
        }
    }

    fun resolveWorkingAudioUrl(reciter: QuranReciterCard, surahId: Int): String {
        val candidates = candidateUrls(reciter, surahId)
        for (candidate in candidates) {
            val finalUrl = runCatching {
                val c = (URL(candidate).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    instanceFollowRedirects = true
                    connectTimeout = 6_000
                    readTimeout = 6_000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                }
                val code = c.responseCode
                val resolved = c.url.toString()
                c.disconnect()
                if (code in 200..299) resolved else null
            }.getOrNull()
            if (finalUrl != null) return finalUrl
        }
        return candidates.first()
    }

    var resolveJob by remember { mutableStateOf<Job?>(null) }
    var waitingFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(bgPlayback.episodeId, waitingFor) {
        val expected = waitingFor ?: return@LaunchedEffect
        if(bgPlayback.episodeId!=expected) kotlinx.coroutines.delay(56000L)
        if(waitingFor==expected) waitingFor=null
    }
    fun playSurah(reciter: QuranReciterCard, surahId: Int, surahName: String) {
        val trackId = "quran_${reciter.id}_$surahId"
        requestedSurahId = surahId
        requestedSurahName = "سورة $surahName"
        showSurahPlayer = true
        resolveJob?.cancel()
        waitingFor = null
        if (bgPlayback.episodeId == trackId && bgPlayback.errorMessage == null) {
            if (!bgPlayback.isPlaying && !bgPlayback.isBuffering)
                PodcastPlaybackService.sendAction(context,PodcastPlaybackService.ACTION_TOGGLE)
            return
        }
        waitingFor = trackId
        statusMessage = "جاري تشغيل سورة $surahName (تعمل بالخلفية وعند قفل الشاشة)..."

        resolveJob = scope.launch {
            val localFile = localAudioFile(reciter, surahId)
            val resolvedTarget: String = if (localFile.exists() && localFile.length() > 10_000L) {
                localFile.absolutePath
            } else {
                withContext(Dispatchers.IO) {
                    resolveWorkingAudioUrl(reciter, surahId)
                }
            }

            val resolvedBase = if (resolvedTarget.startsWith("http")) {
                resolvedTarget.substringBeforeLast("/") + "/"
            } else {
                (quranicAudioServers[reciter.id] ?: reciter.quranicAudioDirectUrl).let {
                    if (it.endsWith("/")) it else "$it/"
                }
            }
            val orderedSurahs = surahs.sortedBy { it.id }
            val startIdx = orderedSurahs.indexOfFirst { it.id == surahId }.coerceAtLeast(0)
            val queueItems = orderedSurahs.map { s ->
                val f = localAudioFile(reciter, s.id)
                val targetUrlOrPath = if (s.id == surahId) {
                    resolvedTarget
                } else if (f.exists() && f.length() > 10_000L) {
                    f.absolutePath
                } else {
                    resolvedBase + "%03d.mp3".format(java.util.Locale.ROOT, s.id)
                }
                PlaybackQueueItem(
                    showId = "quran_${reciter.id}",
                    showTitle = "القرآن الكريم • ${reciter.nameArabic}",
                    trackId = "quran_${reciter.id}_${s.id}",
                    title = "سورة ${s.nameArabic}",
                    audioPathOrUrl = targetUrlOrPath,
                    saveProgress = false
                )
            }
            PodcastPlaybackService.playDirectQueue(context, queueItems, startIdx)
            statusMessage = "يُتلى الآن: سورة $surahName — ${reciter.nameArabic}"
        }
    }

    fun downloadSurah(reciter: QuranReciterCard, surahId: Int, surahName: String) {
        if (downloadingSurahId != null) return
        downloadingSurahId = surahId
        statusMessage = "جاري تحميل سورة $surahName للاستماع أوفلاين..."
        scope.launch(Dispatchers.IO) {
            val target = localAudioFile(reciter, surahId)
            val tmpTarget = File(target.parentFile, "${target.name}.tmp")
            val workingUrl = resolveWorkingAudioUrl(reciter, surahId)
            val ok = runCatching {
                val conn = (URL(workingUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                }
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    return@runCatching false
                }
                val expectedLen = conn.contentLengthLong
                conn.inputStream.use { input ->
                    tmpTarget.outputStream().use { output -> input.copyTo(output) }
                }
                conn.disconnect()
                val valid = tmpTarget.length() > 10_000L && (expectedLen <= 0L || tmpTarget.length() >= expectedLen)
                if (valid) {
                    if (target.exists()) target.delete()
                    tmpTarget.renameTo(target)
                } else {
                    tmpTarget.delete()
                    false
                }
            }.getOrElse {
                runCatching { tmpTarget.delete() }
                false
            }

            withContext(Dispatchers.Main) {
                downloadingSurahId = null
                refreshTick++
                statusMessage = if (ok) "تم تحميل سورة $surahName بنجاح (تعمل أوفلاين)" else "فشل التحميل — تأكد من الإنترنت"
            }
        }
    }

    fun downloadJuzAmma(reciter: QuranReciterCard) {
        if (isBatchDownloading) return
        val juzAmmaSurahs = surahs.filter { it.id in 78..114 }.sortedBy { it.id }
        if (juzAmmaSurahs.isEmpty()) return
        isBatchDownloading = true
        batchTotalCount = juzAmmaSurahs.size
        batchDoneCount = juzAmmaSurahs.count { localAudioFile(reciter, it.id).let { f -> f.exists() && f.length() > 10_000L } }
        statusMessage = "جاري تحميل جزء عمّ ($batchDoneCount / $batchTotalCount)..."

        batchJob = scope.launch(Dispatchers.IO) {
            var okCount = batchDoneCount
            for (s in juzAmmaSurahs) {
                if (!isActive) break
                val target = localAudioFile(reciter, s.id)
                if (target.exists() && target.length() > 10_000L) continue
                withContext(Dispatchers.Main) { downloadingSurahId = s.id }
                val tmpTarget = File(target.parentFile, "${target.name}.tmp")
                val workingUrl = resolveWorkingAudioUrl(reciter, s.id)
                val ok = runCatching {
                    val conn = (URL(workingUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                    }
                    if (conn.responseCode !in 200..299) {
                        conn.disconnect()
                        return@runCatching false
                    }
                    val expectedLen = conn.contentLengthLong
                    conn.inputStream.use { input ->
                        tmpTarget.outputStream().use { output -> input.copyTo(output) }
                    }
                    conn.disconnect()
                    val valid = tmpTarget.length() > 10_000L && (expectedLen <= 0L || tmpTarget.length() >= expectedLen)
                    if (valid) {
                        if (target.exists()) target.delete()
                        tmpTarget.renameTo(target)
                    } else {
                        tmpTarget.delete()
                        false
                    }
                }.getOrElse {
                    runCatching { tmpTarget.delete() }
                    false
                }
                if (ok) okCount++
                withContext(Dispatchers.Main) {
                    batchDoneCount = okCount
                    refreshTick++
                    statusMessage = "جاري تحميل جزء عمّ ($okCount / ${juzAmmaSurahs.size})..."
                }
            }
            withContext(Dispatchers.Main) {
                downloadingSurahId = null
                isBatchDownloading = false
                batchJob = null
                statusMessage = if (okCount >= juzAmmaSurahs.size) {
                    "تم تحميل جزء عمّ بالكامل (37/37) للاستماع أوفلاين"
                } else {
                    "توقف التحميل عند $okCount / ${juzAmmaSurahs.size} سورة"
                }
            }
        }
    }

    LaunchedEffect(initialSurah,surahs) {
        if (!handledAutoOpenPlayer && surahs.isNotEmpty() && (initialSurah in 1..114 || (openActivePlayer && !bgPlayback.showId.startsWith("quran_")))) {
            val chapter = surahs.firstOrNull { it.id==initialSurah } ?: surahs.first()
            val reader = recitersCatalog.firstOrNull { it.id == initialReader } ?: recitersCatalog.firstOrNull { "quran_${it.id}" == bgPlayback.showId }
                ?: recitersCatalog.first { it.id=="maher" }
            handledAutoOpenPlayer = true
            selectedReciter = reader
            requestedSurahId = chapter.id
            requestedSurahName = "سورة ${chapter.nameArabic}"
            showSurahPlayer = true
            if(initialSurah>0) playSurah(reader,chapter.id,chapter.nameArabic)
        }
    }
    val currentReciter = selectedReciter
    if (currentReciter == null) {
        var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
        val matches = recitersCatalog.sortedByDescending { it.id == "husr" }.filter {
            query.isBlank() || it.nameArabic.replace('أ','ا').contains(query.trim().replace('أ','ا'))
        }
        Scaffold(containerColor = tones.paper, topBar = {
            DhikriCompactTopBar(title = "مكتبة التلاوات", subtitle = "استماع وتنزيل السور", onBack = onBack)
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    OutlinedTextField(query, { query = it }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(), shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = tones.ink,
                            unfocusedTextColor = tones.ink, cursorColor = tones.accent, focusedBorderColor = tones.accent),
                        placeholder = { Text("ابحث باسم القارئ", color = tones.muted(Color(0xFFADC2DB))) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = tones.accent) },
                        trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) {
                            Icon(Icons.Default.Close, "مسح البحث", tint = tones.accent)
                        } })
                }
                if (matches.isEmpty()) item { Text("لم نجد قارئًا بهذا الاسم", color = tones.ink) }
                items(matches, key = { it.id }) { reader ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .clickable { selectedReciter = reader }) {
                        Artwork(tones.scene, Modifier.matchParentSize())
                        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                            tones.surface(Color(0x22031930)), tones.surface(Color(0xF0031930))))).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            val portrait = when(reader.id) {
                                "badr" -> com.dhikri.islamic.R.drawable.rec_badr
                                "ayyub" -> com.dhikri.islamic.R.drawable.rec_ayyub
                                "ajm" -> com.dhikri.islamic.R.drawable.rec_ajm
                                "basit" -> com.dhikri.islamic.R.drawable.rec_basit
                                "husr" -> com.dhikri.islamic.R.drawable.rec_husr
                                "shatri" -> com.dhikri.islamic.R.drawable.rec_shatri
                                "minsh" -> com.dhikri.islamic.R.drawable.rec_minsh
                                "maher" -> com.dhikri.islamic.R.drawable.rec_maher
                                "yasser" -> com.dhikri.islamic.R.drawable.rec_yasser
                                "s_gmd" -> com.dhikri.islamic.R.drawable.rec_s_gmd
                                "shur" -> com.dhikri.islamic.R.drawable.rec_shur
                                "frs_a" -> com.dhikri.islamic.R.drawable.rec_frs_a
                                "ali_jaber" -> com.dhikri.islamic.R.drawable.rec_ali_jaber
                                else -> null
                            }
                            if (portrait != null) androidx.compose.foundation.Image(
                                androidx.compose.ui.res.painterResource(portrait), null,
                                Modifier.size(76.dp).clip(CircleShape).border(1.dp, tones.accent, CircleShape),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(reader.nameArabic, fontFamily = com.dhikri.islamic.ui.theme.CairoTitle, textAlign = TextAlign.Center, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = tones.ink)
                            Text("${reader.styleArabic}  •  تصفّح السور", textAlign = TextAlign.Center, color = tones.accent, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    } else {
        // STAGE 2: Dedicated Surah List for the Selected Reciter
        val filteredSurahs = remember(surahs, searchSurah,currentReciter.id) {
            val q = searchSurah.trim().removePrefix("سورة ").trim()
            surahs.filter { (it.nameArabic.contains(q) || it.id == q.toIntOrNull()) }
        }
        Scaffold(containerColor = tones.paper,
            bottomBar = {
                if (statusMessage != null) {
                    Surface(
                        modifier = Modifier.clickable {
                            if (playingSurahId != null || bgPlayback.showId.startsWith("quran_")) {
                                showSurahPlayer = true
                            }
                        },
                        color = tones.panel,
                        border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.6f)),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = tones.accent)
                                Text(
                                    text = statusMessage ?: "",
                                    color = tones.ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (playingSurahId != null) {
                                IconButton(onClick = { stopPlayback() }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "إيقاف", tint = tones.accent)
                                }
                            }
                        }
                    }
                }
            }
        ) { padding ->
                val juzAmmaDownloaded = remember(currentReciter.id, refreshTick, surahs) {
                    surahs.count { it.id in 78..114 && localAudioFile(currentReciter, it.id).let { f -> f.exists() && f.length() > 10_000L } }
                }
            LazyColumn(Modifier.fillMaxSize().padding(padding).imePadding(),
                contentPadding = PaddingValues(bottom = 28.dp)) {
                item {
                    Box(Modifier.fillMaxWidth()) {
                        Artwork(tones.scene, Modifier.matchParentSize())
                        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                            tones.surface(Color(0x77021226)), tones.paper))).statusBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton({ selectedReciter = null; searchSurah = "" }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع", tint = tones.accent)
                                }
                                Text("مكتبة التلاوات", Modifier.weight(1f), textAlign = TextAlign.Center, color = tones.accent)
                                if (playingSurahId != null) IconButton({ stopPlayback() }) {
                                    Icon(Icons.Default.StopCircle, "إيقاف", tint = tones.accent)
                                } else Spacer(Modifier.width(48.dp))
                            }
                            Spacer(Modifier.height(28.dp))
                            Text(currentReciter.nameArabic, fontFamily = com.dhikri.islamic.ui.theme.CairoTitle, textAlign = TextAlign.Center, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = tones.ink)
                            Text(currentReciter.styleArabic, textAlign = TextAlign.Center, color = tones.accent)
                        }
                    }
                }
                item {
                    OutlinedTextField(searchSurah, { searchSurah = it }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = tones.ink,
                            unfocusedTextColor = tones.ink, cursorColor = tones.accent, focusedBorderColor = tones.accent),
                        placeholder = { Text("اسم السورة أو رقمها", color = tones.muted(Color(0xFFADC2DB))) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = tones.accent) },
                        trailingIcon = { if (searchSurah.isNotEmpty()) IconButton({ searchSurah = "" }) {
                            Icon(Icons.Default.Close, "مسح البحث", tint = tones.accent)
                        } })
                }
                if (searchSurah.isBlank()) item {
                    Column(Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(22.dp))
                        .background(tones.surface(Color(0xFF102E4A))).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("جزء عمّ", fontSize = 18.sp, color = tones.ink, fontWeight = FontWeight.Bold)
                                Text("تم تنزيل $juzAmmaDownloaded من 37 سورة", color = tones.muted(Color(0xFFB3C9E0)), fontSize = 13.sp)
                            }
                            TextButton(onClick = { if (isBatchDownloading) batchJob?.cancel() else downloadJuzAmma(currentReciter) },
                                enabled = isBatchDownloading || juzAmmaDownloaded < 37) {
                                Text(if (isBatchDownloading) "إيقاف" else if (juzAmmaDownloaded == 37) "مكتمل" else "تنزيل الكل", color = tones.accent)
                            }
                        }
                        LinearProgressIndicator(progress = { juzAmmaDownloaded / 37f }, color = tones.accent,
                            trackColor = tones.surface(Color(0xFF315371)), modifier = Modifier.fillMaxWidth().clip(CircleShape))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("تشغيل تلقائي للسورة التالية", Modifier.weight(1f), color = tones.ink, fontSize = 14.sp)
                            Switch(checked = bgPlayback.autoPlayNext,
                                onCheckedChange = { PodcastPlaybackService.setAutoPlayNext(context, it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = tones.paper, checkedTrackColor = SoftGold))
                        }
                    }
                }
                item {
                    Text(if (filteredSurahs.isEmpty()) "لم نجد سورة مطابقة" else "السور  •  ${filteredSurahs.size}",
                        Modifier.padding(horizontal = 20.dp, vertical = 10.dp), color = tones.accent, fontWeight = FontWeight.Bold)
                }
                items(filteredSurahs, key = { it.id }) { surah ->
                    val isPlaying = playingSurahId == surah.id && bgPlayback.showId == "quran_${currentReciter.id}"
                        val isDownloaded = localAudioFile(currentReciter, surah.id).let { it.exists() && it.length() > 10_000L }
                        val isDownloading = downloadingSurahId == surah.id
                    Row(Modifier.fillMaxWidth().background(if (isPlaying) tones.surface(Color(0xFF123556)) else tones.paper)
                        .clickable { playSurah(currentReciter, surah.id, surah.nameArabic) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).border(1.dp, tones.accent.copy(alpha = .65f),
                            RoundedCornerShape(22.dp,22.dp,8.dp,8.dp)), contentAlignment = Alignment.Center) {
                            Text(surah.id.toString(), color = tones.accent)
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 5.dp)) {
                            Text("سورة ${surah.nameArabic}", color = tones.ink, fontSize = 20.sp,
                                fontFamily = com.dhikri.islamic.ui.theme.HafsFontFamily)
                            Text(if (isPlaying) "قيد التشغيل" else "${surah.ayahCount} آية",
                                color = if (isPlaying) tones.accent else tones.muted(Color(0xFFB3C9E0)), fontSize = 13.sp)
                        }
                        val starKey = "${currentReciter.id}:${surah.id}"
                        val saved = starKey in stars
                        IconButton(onClick = {
                            stars = if(saved) stars-starKey else stars+starKey
                            starPrefs.edit().putStringSet("tracks",stars).apply()
                        }) { Icon(if(saved) Icons.Default.Star else Icons.Default.StarBorder, if(saved) "إزالة التلاوة من المفضلة" else "حفظ التلاوة بالمفضلة",tint=tones.accent) }
                                if (isDownloading) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = tones.accent)
                                } else {
                                    IconButton(onClick = { downloadSurah(currentReciter, surah.id, surah.nameArabic) }) {
                                        Icon(
                                            imageVector = if (isDownloaded) Icons.Default.CheckCircle else Icons.Default.Download,
                                            contentDescription = if (isDownloaded) "تم التنزيل" else "تنزيل",
                                            tint = if (isDownloaded) tones.muted(Color(0xFF4ADE80)) else tones.muted(Color(0xFFB3C9E0))
                                        )
                                    }
                                }
                        IconButton({ if (isPlaying) stopPlayback() else playSurah(currentReciter, surah.id, surah.nameArabic) }) {
                            Icon(if (isPlaying) Icons.Default.StopCircle else Icons.Default.PlayCircle,
                                if (isPlaying) "إيقاف" else "تشغيل", tint = tones.accent, modifier = Modifier.size(36.dp))
                        }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = tones.surface(Color(0xFF193750)))
                }
            }
        }
    }

    if (showSurahPlayer && currentReciter != null) {
        val isCurrentReciterTrack = waitingFor == null && bgPlayback.showId == "quran_${currentReciter.id}"
        val activeSurahId = if (isCurrentReciterTrack) bgPlayback.episodeId.substringAfterLast("_").toIntOrNull() else requestedSurahId
        val activeSurah = surahs.firstOrNull { it.id == activeSurahId }
        val activeTitle = when {
            isCurrentReciterTrack && bgPlayback.episodeTitle.isNotBlank() -> bgPlayback.episodeTitle
            !requestedSurahName.isNullOrBlank() -> requestedSurahName ?: "تلاوة القرآن"
            activeSurah != null -> "سورة ${activeSurah.nameArabic}"
            else -> "تلاوة القرآن"
        }
        val canPrev = (activeSurahId ?: 1) > 1
        val canNext = (activeSurahId ?: 1) < 114
        val durationSec = (bgPlayback.durationMs / 1000).coerceAtLeast(0)
        val posSec = (bgPlayback.currentPositionMs / 1000).coerceAtLeast(0)
        fun fmtSec(sec: Int): String = "%02d:%02d".format(sec / 60, sec % 60)

        var readerMenu by remember { mutableStateOf(false) }
        var surahMenu by remember { mutableStateOf(false) }
        val chapterId = activeSurahId ?: 1
        val ready = isCurrentReciterTrack && bgPlayback.errorMessage==null
        val progress = if (ready && durationSec>0) (posSec.toFloat()/durationSec).coerceIn(0f,1f) else 0f
        fun action(code:String) { if(ready) PodcastPlaybackService.sendAction(context,code) }
        fun choose(id:Int,reader:QuranReciterCard=currentReciter) {
            val chapter=surahs.firstOrNull { it.id==id } ?: return
            selectedReciter=reader
            playSurah(reader,id,chapter.nameArabic)
        }
        Dialog(onDismissRequest={ showSurahPlayer=false },properties=DialogProperties(usePlatformDefaultWidth=false)) {
            Surface(Modifier.fillMaxSize(),color=tones.surface(Color(0xFF06152C)),contentColor=tones.ink) {
                BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
                    val coverHeight=(maxHeight-418.dp).coerceIn(160.dp,370.dp)
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=18.dp),
                        horizontalAlignment=Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                            IconButton(onClick={ showSurahPlayer=false }) { Icon(Icons.Default.KeyboardArrowDown,"تصغير",tint=tones.accent) }
                            Text("مشغّل التلاوات",fontSize=19.sp)
                            IconButton(onClick={ resolveJob?.cancel(); waitingFor=null;stopPlayback();showSurahPlayer=false }) {
                                Icon(Icons.Default.Stop,"إيقاف",tint=tones.accent)
                            }
                        }
                        val arch=RoundedCornerShape(145.dp,145.dp,12.dp,12.dp)
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(tones.scene),null,
                            Modifier.fillMaxWidth(.88f).height(coverHeight).padding(vertical=8.dp)
                                .border(1.dp,tones.accent,arch).padding(5.dp).clip(arch).border(1.dp,tones.accent,arch),
                            alignment=Alignment.CenterEnd,contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                        Text(activeTitle,fontSize=30.sp,fontFamily=com.dhikri.islamic.ui.theme.HafsFontFamily,textAlign=TextAlign.Center)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.weight(1.4f)) {
                                TextButton(onClick={readerMenu=true},modifier=Modifier.fillMaxWidth()) {
                                    Text(currentReciter.nameArabic, fontFamily = com.dhikri.islamic.ui.theme.CairoTitle,color=tones.accent,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown,"القارئ",tint=tones.accent)
                                }
                                DropdownMenu(readerMenu,{readerMenu=false}) {
                                    recitersCatalog.forEach { reader ->
                                        DropdownMenuItem(text={Text(reader.nameArabic)},onClick={readerMenu=false;choose(chapterId,reader)})
                                    }
                                }
                            }
                            Box(Modifier.weight(1f)) {
                                TextButton(onClick={surahMenu=true},modifier=Modifier.fillMaxWidth()) {
                                    Text(activeSurah?.nameArabic ?: "السورة",color=tones.accent,maxLines=1,modifier=Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown,"السورة",tint=tones.accent)
                                }
                                DropdownMenu(surahMenu,{surahMenu=false}) {
                                    surahs.forEach { chapter ->
                                        DropdownMenuItem(text={Text("${chapter.id}  •  ${chapter.nameArabic}")},onClick={surahMenu=false;choose(chapter.id)})
                                    }
                                }
                            }
                        }
                        Text(when {
                            waitingFor!=null -> "جارٍ تجهيز التلاوة…"
                            !ready -> bgPlayback.errorMessage ?: "اضغط للتشغيل"
                            bgPlayback.isBuffering -> "جارٍ التحميل…"
                            bgPlayback.isPlaying -> "يُتلى الآن"
                            else -> "متوقف مؤقتًا"
                        },fontSize=12.sp,color=tones.muted(Color(0xFFC2D4EF)))
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Box(Modifier.fillMaxWidth().height(56.dp),contentAlignment=Alignment.Center) {
                                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(horizontal=10.dp).height(44.dp)) {
                                    repeat(48) { n ->
                                        val x=(n+.5f)*size.width/48
                                        val half=size.height*(.075f+.41f*kotlin.math.abs(kotlin.math.sin(n*.37)*kotlin.math.cos(n*2.6)).toFloat())
                                        drawLine(if(n<progress*48) tones.accent else Color(0xFF496487),
                                            androidx.compose.ui.geometry.Offset(x,center.y-half),androidx.compose.ui.geometry.Offset(x,center.y+half),
                                            3.dp.toPx(),androidx.compose.ui.graphics.StrokeCap.Round)
                                    }
                                }
                                if(ready && durationSec>0) Slider(value=progress,
                                    onValueChange={PodcastPlaybackService.seekTo(context,(it*bgPlayback.durationMs).toInt())},
                                    colors=SliderDefaults.colors(thumbColor=tones.accent,activeTrackColor=Color.Transparent,inactiveTrackColor=Color.Transparent))
                            }
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                Text(fmtSec(if(ready)posSec else 0),fontSize=12.sp)
                                Text(if(ready && durationSec>0) fmtSec(durationSec) else "--:--",fontSize=12.sp)
                            }
                            Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly) {
                                IconButton(onClick={choose(chapterId-1)},enabled=canPrev) {Icon(Icons.Default.SkipPrevious,"السابقة")}
                                IconButton(onClick={action(PodcastPlaybackService.ACTION_REWIND)},enabled=ready) {Text("−15",color=tones.accent)}
                                FilledIconButton(onClick={if(ready)action(PodcastPlaybackService.ACTION_TOGGLE) else choose(chapterId)},
                                    enabled=waitingFor==null,modifier=Modifier.size(64.dp),colors=IconButtonDefaults.filledIconButtonColors(containerColor=SoftGold,contentColor=EmeraldDark)) {
                                    Icon(if(ready && bgPlayback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,"تشغيل أو إيقاف مؤقت",Modifier.size(36.dp))
                                }
                                IconButton(onClick={action(PodcastPlaybackService.ACTION_FORWARD)},enabled=ready) {Text("+15",color=tones.accent)}
                                IconButton(onClick={choose(chapterId+1)},enabled=canNext) {Icon(Icons.Default.SkipNext,"التالية")}
                            }
                        }
                        HorizontalDivider(color=tones.accent.copy(.35f))
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                            TextButton(onClick={action(PodcastPlaybackService.ACTION_TOGGLE_REPEAT)},enabled=ready) {
                                Text(if(bgPlayback.repeatCurrent)"تكرار ✓" else "تكرار",color=tones.accent)
                            }
                            TextButton(onClick={activeSurah?.let { showSurahPlayer=false;onRead(it.startPage,it.id) }}) {Text("اقرأ السورة",color=tones.accent)}
                            TextButton(onClick={action(PodcastPlaybackService.ACTION_CYCLE_SPEED)},enabled=ready) {Text("${bgPlayback.playbackSpeed}×",color=tones.accent)}
                        }
                    }
                }
            }
        }
    }
}

internal fun savedTracks(stars:Set<String>) = stars.sorted().mapNotNull { key ->
    val chapter = key.substringAfter(':').toIntOrNull() ?: return@mapNotNull null
    val reader = recitersCatalog.firstOrNull { it.id==key.substringBefore(':') } ?: return@mapNotNull null
    if(chapter in 1..114) Triple(key,reader.nameArabic,chapter) else null
}

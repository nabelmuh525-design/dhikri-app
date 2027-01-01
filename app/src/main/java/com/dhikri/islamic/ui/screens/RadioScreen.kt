package com.dhikri.islamic.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhikri.islamic.R
import com.dhikri.islamic.data.podcast.PodcastPlaybackService
import com.dhikri.islamic.data.podcast.QuranRadio
import com.dhikri.islamic.data.podcast.RadioStation
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.LocalTones

@Composable
internal fun RadioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val tones = LocalTones.current
    val prefs = remember(context) { context.getSharedPreferences("quran_radio", Context.MODE_PRIVATE) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("stars", emptySet()).orEmpty().toSet()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(prefs) {
        val clean = favorites.filter { QuranRadio.find(it) != null }.toSet()
        if (clean != favorites) {
            favorites = clean
            prefs.edit().putStringSet("stars", clean).apply()
        }
        if (QuranRadio.find(prefs.getString("last", null).orEmpty()) == null)
            prefs.edit().remove("last").apply()
    }
    val playback by PodcastPlaybackService.state.collectAsStateWithLifecycle()
    val live = playback.takeIf { it.isRadio }
    val current = QuranRadio.find(live?.episodeId.orEmpty())
    val active = live != null && (live.isPlaying || live.isBuffering || live.waitingForFocus)
    val connectionLabel = when {
        live?.waitingForFocus == true -> "بانتظار انتهاء المقاطعة الصوتية"
        live?.isBuffering != true -> "بث مباشر"
        live.reconnectAttempt > 0 -> "إعادة الاتصال • ${live.reconnectAttempt} من 3"
        else -> "جارٍ الاتصال…"
    }
    val stations = QuranRadio.stations.filter { it.inRadioTab(tab, favorites) }
    val previous = current ?: QuranRadio.find(prefs.getString("last", null).orEmpty())
    val selected = current?.takeIf { active } ?: previous?.takeIf { it in stations }
        ?: stations.firstOrNull() ?: QuranRadio.stations.first()
    val failedHere = current == selected && live?.errorMessage != null
    var startFailed by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(live?.errorMessage, startFailed, tab) {
        if (live?.errorMessage != null || startFailed) list.scrollToItem(0)
    }

    LaunchedEffect(tab) { list.scrollToItem(0) }

    fun toggle(station: RadioStation) {
        startFailed = false
        if (station == current && active) {
            PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_STOP)
        } else {
            runCatching { PodcastPlaybackService.playRadio(context, station) }
                .onSuccess { prefs.edit().putString("last", station.trackId).apply() }
                .onFailure { startFailed = true }
        }
    }

    Scaffold(
        containerColor = tones.paper,
        topBar = { DhikriCompactTopBar(title = "الإذاعات الإسلامية", onBack = onBack) },
        bottomBar = {
            if (active) Surface(color = tones.panel) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(connectionLabel,
                            color = tones.accent, fontSize = 13.sp)
                        Text(listOfNotNull(selected.country,selected.name).joinToString(" • "), color = tones.ink, fontWeight = FontWeight.Bold)
                    }
                    Gilded("إيقاف البث") { toggle(selected) }
                }
            }
        }
    ) { inset ->
        LazyColumn(Modifier.fillMaxSize().padding(inset), state = list,
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if(active || stations.isNotEmpty()) item {
                ReadingBanner(if (tones.dark) R.drawable.prayer_lake else R.drawable.dawn,
                    when {
                        live?.isBuffering == true || live?.waitingForFocus == true -> connectionLabel
                        active -> "على الهواء"
                        failedHere -> "توقف البث"
                        else -> "المحطة المختارة"
                    }, selected.name, when {
                        selected.regional -> "بديل دولي • ${selected.country}"
                        selected.country != null -> "بث مباشر • ${selected.country}"
                        else -> "تلاوات مباشرة"
                    })
            }
            if (startFailed || failedHere) {
                item {
                    Text(if (startFailed) "تعذّر بدء المشغّل. حاول مجددًا." else live?.errorMessage.orEmpty(),
                        color = tones.ink)
                }
            }
            if (!active && stations.isNotEmpty()) item {
                Gilded(if (failedHere || startFailed) "إعادة المحاولة" else "تشغيل الإذاعة",
                    Modifier.fillMaxWidth()) { toggle(selected) }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("القرّاء", "البلدان", "المفضلة", "دولي").forEachIndexed { index, title ->
                        FilterChip(selected = tab == index, onClick = { tab = index },
                            label = { Text(title) })
                    }
                }
                if (tab == 1) Text("تشمل محطات محلية ونسخًا للمدن. البث الدولي في تبويب مستقل.",
                    color = tones.ink, fontSize = 13.sp)
            }
            if (stations.isEmpty()) item {
                Text("اضغط على النجمة بجانب المحطة لتظهر هنا.", color = tones.ink)
            }
            items(stations, key = { it.trackId }) { station ->
                val playing = station == current && active
                val starred = station.trackId in favorites
                Surface(color = tones.panel, shape = RoundedCornerShape(20.dp),
                    border = if (playing) BorderStroke(1.dp, tones.accent) else null) {
                    Row(Modifier.fillMaxWidth().clickable(
                        onClickLabel = if (playing) "إيقاف البث" else "تشغيل المحطة"
                    ) { toggle(station) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            if (playing && live?.isBuffering == true) {
                                CircularProgressIndicator(Modifier.size(26.dp), color = tones.accent, strokeWidth = 2.dp)
                            } else Icon(if (playing) Icons.Default.StopCircle else Icons.Default.PlayCircleFilled,
                                null, tint = tones.accent, modifier = Modifier.size(33.dp))
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                            station.country?.let { country ->
                                Text(if (station.regional) "$country • بديل دولي" else country,
                                    color = tones.accent, fontSize = 14.sp)
                            }
                            Text(station.name, color = tones.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = {
                            favorites = if (starred) favorites - station.trackId else favorites + station.trackId
                            prefs.edit().putStringSet("stars", favorites).apply()
                        }) {
                            Icon(if (starred) Icons.Default.Star else Icons.Default.StarBorder,
                                if (starred) "إزالة ${station.name} من المفضلة" else "إضافة ${station.name} إلى المفضلة",
                                tint = if (starred) tones.accent else tones.ink.copy(alpha = .65f))
                        }
                    }
                }
            }
        }
    }
}

internal fun RadioStation.inRadioTab(tab: Int, favorites: Set<String>) = when (tab) {
    1 -> country != null && !regional
    2 -> trackId in favorites
    3 -> regional
    else -> country == null && !regional
}

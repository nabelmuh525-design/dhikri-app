package com.dhikri.islamic.ui.screens

import com.dhikri.islamic.data.preferences.prayerConfig

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhikri.islamic.R
import com.dhikri.islamic.data.podcast.PodcastPlaybackService
import com.dhikri.islamic.domain.util.PrayerTimesCalculator
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.HafsFontFamily
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    guiding: Boolean,
    onGuideFinished: (Boolean) -> Unit,
    viewModel: DhikriViewModel,
    onOpenQuran: () -> Unit,
    onOpenAdhkarTab: () -> Unit,
    onOpenRecitations: () -> Unit,
    onOpenRecitationPlayer: () -> Unit = onOpenRecitations,
    onOpenTasbih: () -> Unit,
    onOpenPodcasts: () -> Unit,
    onOpenRuqyah: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPrayerTimes: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenRadio: () -> Unit,
    onRamadan: () -> Unit,
    onOpenHijri: () -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val updateMessage by viewModel.updateStatusMsg.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    // Only MiniTimeline observes elapsed time.
    val miniPlayer = remember {
        PodcastPlaybackService.state.map { it.copy(currentPositionMs = 0) }.distinctUntilChanged()
    }
    val activePlayback by miniPlayer.collectAsStateWithLifecycle(com.dhikri.islamic.data.podcast.PodcastPlaybackState())
    val updateProgress by viewModel.updateProgress.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    val nowMillis by prayerClock()
    var showCityPicker by remember { mutableStateOf(false) }
    // Prayer times are rounded to minutes. Only the countdown reads the second tick.
    val minute by remember { derivedStateOf(structuralEqualityPolicy()) { nowMillis / 60_000L } }
    val prayerSchedule = remember(settings, minute) {
        PrayerTimesCalculator.computeSchedule(settings.prayerCityName, minute * 60_000L, settings.prayerConfig())
    }

    val datePillText = remember(prayerSchedule.city, minute) {
        SimpleDateFormat("EEEE • d MMMM yyyy", Locale("ar")).apply {
            timeZone = java.util.TimeZone.getTimeZone(prayerSchedule.city.timeZoneId)
        }.format(Date(minute * 60_000L))
    }
    val navy = tones.paper
    val next = prayerSchedule.nextPrayer

    BoxWithConstraints(Modifier.fillMaxSize().background(navy)) {
        val phase = remember(settings.timedScene, prayerSchedule.city, minute) {
            if (settings.timedScene) scenePhase(prayerSchedule.city, minute * 60_000L) else null
        }
        val nightScene = if (phase == null) effectiveDark else phase == "night"
        Image(painterResource(if (nightScene) R.drawable.royal_night else R.drawable.royal_day),
            null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds,
            colorFilter = sceneTint(phase))
        val veil = if (effectiveDark == nightScene) .14f else .78f
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to navy.copy(alpha = veil), .23f to navy.copy(alpha = veil * .75f),
            .37f to Color.Transparent, 1f to navy.copy(alpha = .45f)
        )))
        if (nightScene) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                .357f to Color.Transparent, .39f to Color(0xB0061C35),
                .59f to Color(0xAA061C35), 1f to Color(0x55061C35)
            )))
        }
        val scroll = rememberScrollState()
        val store = remember(context) { context.dailyPrefs() }
        val shortcuts = Shortcut.entries
        var ramadan by remember { mutableStateOf(store.getBoolean("ramadan",false)) }
        androidx.compose.runtime.DisposableEffect(store) {
            val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
                if (key == "ramadan") ramadan = prefs.getBoolean("ramadan",false)
            }
            store.registerOnSharedPreferenceChangeListener(listener)
            onDispose { store.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        val anchors = remember(guiding) { if (guiding) mutableStateMapOf<String, Rect>() else null }
        Column(Modifier.fillMaxSize().statusBarsPadding()
            .then(if (guiding) Modifier.clearAndSetSemantics {} else Modifier)) {
            if (!guiding && availableUpdate == null && updateMessage?.startsWith("تعذّر فحص") == true) {
                TextButton(onClick = { viewModel.checkForAppUpdate(context = context.applicationContext) },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("تعذّر فحص التحديثات  •  إعادة المحاولة", color = tones.accent)
                }
            }
            if (!guiding) availableUpdate?.let { update ->
                Surface(color = SoftGold, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.SystemUpdate, null, tint = EmeraldDark)
                        Text(updateMessage ?: "تحديث جديد متاح  v${update.latestVersion}", Modifier.weight(1f),
                            color = EmeraldDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Button(onClick = { viewModel.installAppUpdate(context) }, enabled = updateProgress == null,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark, contentColor = Color.White)) {
                            Text(updateProgress?.let { "$it%" } ?: "تحديث الآن")
                        }
                    }
                }
            }
        val heroHeight = (this@BoxWithConstraints.maxHeight * .38f - 24.dp).coerceAtLeast(190.dp)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().heightIn(min = heroHeight).padding(horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("ذِكْرِي", fontFamily = com.dhikri.islamic.ui.theme.CairoTitle, color = tones.accent, fontWeight = FontWeight.Bold, fontSize = 25.sp)
                        Spacer(Modifier.weight(1f))
                        Text(prayerSchedule.city.nameArabic, color = tones.ink,
                            modifier = Modifier.tourAnchor("city", anchors, scroll).clickable { showCityPicker = true }.padding(12.dp))
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, "الإعدادات", tint = tones.accent)
                        }
                    }
                    Box(Modifier.fillMaxWidth().clickable { onOpenPrayerTimes() }, contentAlignment = Alignment.TopCenter) {
                        Column(Modifier.padding(top = 2.dp, bottom = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("﴿ أَلَا بِذِكۡرِ ٱللَّهِ تَطۡمَئِنُّ ٱلۡقُلُوبُ ﴾",fontFamily=HafsFontFamily,fontSize=16.sp,color=tones.ink)
                            Text("باقي على صلاة ${next.nameArabic}", fontFamily = com.dhikri.islamic.ui.theme.CairoTitle, color = tones.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                HomeCountdown(next.timeMillis, tones.ink) { nowMillis }
                            }
                        }
                    }
                }
            }
            val renderCards: @Composable (List<Shortcut>) -> Unit = { entries ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    entries.chunked(3).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            group.forEach { tile ->
                                val action = when(tile) {
                                    Shortcut.BEADS -> onOpenTasbih
                                    Shortcut.AUDIO -> onOpenRecitations
                                    Shortcut.PODCAST -> onOpenPodcasts
                                    Shortcut.RUQYAH -> onOpenRuqyah
                                    Shortcut.QURAN -> onOpenQuran
                                    Shortcut.ADHKAR -> onOpenAdhkarTab
                                    Shortcut.SAVED -> onOpenFavorites
                                    Shortcut.MORE -> onOpenMore
                                }
                                HomeTile(tile.label, if (tones.dark) tile.night else tile.day, action,
                                    Modifier.tourAnchor(tile.name, anchors, scroll))
                            }
                        }
                    }
                }
            }
            if (ramadan) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).royalGlass(tones.dark)
                    .clickable(onClick = onRamadan).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ToolTitle("رمضان  •  مواقيت اليوم وخطة الختمة")
                    RamadanTimes(prayerSchedule)
                }
                Spacer(Modifier.height(9.dp))
            }
            renderCards(shortcuts.take(6))
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth()) {
                // Shared mini-player for recitations, podcasts and live radio.
                if (activePlayback.episodeId.isNotBlank() && !(activePlayback.isRadio && activePlayback.errorMessage != null)) {
                    androidx.compose.runtime.key(activePlayback.episodeId) {
                        var drag by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
                        var settling by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                        var closing by remember { mutableStateOf(false) }
                        val miniScope = rememberCoroutineScope()
                        val radio = activePlayback.isRadio
                        val quran = activePlayback.showId.startsWith("quran_")
                        val trackId = activePlayback.episodeId
                        fun stop() {
                            if (PodcastPlaybackService.state.value.episodeId == trackId)
                                PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_STOP)
                        }
                        Surface(
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                .padding(horizontal=16.dp).padding(bottom=10.dp)
                                .pointerInput(trackId) {
                                    fun finish(cancel: Boolean) {
                                        if (closing) return
                                        val width = size.width.toFloat().coerceAtLeast(1f)
                                        val direction = miniDismissDirection(drag, width, cancel)
                                        closing = direction != 0
                                        settling?.cancel()
                                        settling = miniScope.launch {
                                            val target = direction * (width + 24.dp.toPx())
                                            Animatable(drag).animateTo(target, tween(170)) { drag = value }
                                            if (direction != 0) stop()
                                        }
                                    }
                                    detectHorizontalDragGestures(
                                        onDragStart = { if (!closing) settling?.cancel() },
                                        onDragEnd = { finish(false) },
                                        onDragCancel = { finish(true) },
                                        onHorizontalDrag = { change, dx ->
                                            change.consume()
                                            if (!closing) drag += dx
                                        }
                                    )
                                }
                                // Physical translation follows the finger in both RTL and LTR.
                                .graphicsLayer {
                                    translationX = drag
                                    alpha = (1f - abs(drag) / size.width.coerceAtLeast(1f)).coerceIn(0f,1f)
                                }
                                .clickable(enabled=!closing) {
                                    when {
                                        radio -> onOpenRadio()
                                        quran -> onOpenRecitationPlayer()
                                        else -> onOpenPodcasts()
                                    }
                                },
                            shape=RoundedCornerShape(22.dp),color=tones.panel.copy(alpha=.97f),
                            border=BorderStroke(1.dp,tones.accent.copy(alpha=.45f))
                        ) {
                            Column(Modifier.background(Brush.verticalGradient(listOf(
                                Color(0x174E9DF5),Color.Transparent))).padding(horizontal=12.dp,vertical=8.dp)) {
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.size(40.dp).background(tones.accent.copy(alpha=.12f),CircleShape),contentAlignment=Alignment.Center) {
                                        Icon(when { radio -> Icons.Default.Podcasts; quran -> Icons.Default.Headphones; else -> Icons.Default.Mic },
                                            null,tint=tones.accent,modifier=Modifier.size(24.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(activePlayback.episodeTitle,color=tones.ink,fontWeight=FontWeight.Bold,
                                            fontSize=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                        Row(verticalAlignment=Alignment.CenterVertically) {
                                            if (radio && activePlayback.isPlaying && !activePlayback.isBuffering && !activePlayback.waitingForFocus)
                                                Box(Modifier.padding(end=6.dp).size(7.dp).background(Color(0xFF37BE87),CircleShape))
                                            Text(when {
                                                activePlayback.errorMessage != null -> "تعذّر التشغيل"
                                                activePlayback.waitingForFocus -> "بانتظار عودة الصوت"
                                                radio && activePlayback.isBuffering && activePlayback.reconnectAttempt>0 ->
                                                    "إعادة الاتصال • ${activePlayback.reconnectAttempt} من 3"
                                                activePlayback.isBuffering -> "جارٍ الاتصال…"
                                                radio -> if(activePlayback.isPlaying) "بث مباشر" else "بانتظار البث"
                                                else -> activePlayback.showTitle.removePrefix("القرآن الكريم • ")
                                            },color=tones.accent,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                        }
                                    }
                                    IconButton(onClick={stop()}) {
                                        if(radio) Icon(Icons.Default.Stop,"إيقاف البث",Modifier.size(38.dp).background(SoftGold,CircleShape).padding(8.dp),tint=EmeraldDark)
                                        else Icon(Icons.Default.Close,"إغلاق المشغل",Modifier.size(20.dp),tint=tones.ink.copy(alpha=.76f))
                                    }
                                }
                                if(!radio) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                        ModernSeek15IconButton(false) { PodcastPlaybackService.sendAction(context,PodcastPlaybackService.ACTION_REWIND) }
                                        IconButton(onClick={PodcastPlaybackService.sendAction(context,PodcastPlaybackService.ACTION_TOGGLE)}) {
                                            Icon(if(activePlayback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                if(activePlayback.isPlaying) "إيقاف مؤقت" else "تشغيل",
                                                Modifier.size(38.dp).background(SoftGold,CircleShape).padding(8.dp),tint=EmeraldDark)
                                        }
                                        ModernSeek15IconButton(true) { PodcastPlaybackService.sendAction(context,PodcastPlaybackService.ACTION_FORWARD) }
                                        MiniTimeline(trackId,Modifier.weight(1f).padding(start=8.dp))
                                    }
                                }
                            }
                        }
                    }
                }

            }
            val strip = Modifier.fillMaxWidth().padding(horizontal = 16.dp).royalGlass(tones.dark)
            Row(strip.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(48.dp))
                Text(datePillText, Modifier.weight(1f).clickable(onClick = onOpenHijri).padding(vertical = 13.dp),
                    textAlign = TextAlign.Center, color = tones.ink, fontSize = 14.sp)
                IconButton(onClick = { viewModel.setDarkMode(!effectiveDark) },
                    modifier = Modifier.tourAnchor("theme", anchors, scroll)) {
                    Image(painterResource(if (effectiveDark) R.drawable.glass_moon else R.drawable.glass_day_sun),
                        if (effectiveDark) "تفعيل الوضع النهاري" else "تفعيل الوضع الليلي", Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.height(9.dp))
            BoxWithConstraints(strip.clickable(onClick = onOpenPrayerTimes)
                .padding(horizontal = 14.dp, vertical = 12.dp)) {
                val roomy = maxWidth >= 280.dp * LocalDensity.current.fontScale
                val prayers = prayerSchedule.prayers
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    prayers.chunked(if (roomy) 5 else 3).forEach { group ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            group.forEachIndexed { index, prayer ->
                                val active = prayer.timeMillis == next.timeMillis
                                if (index > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(tones.accent.copy(.43f)))
                                Column(Modifier.weight(1f).background(
                                    if (active) tones.accent.copy(.14f) else Color.Transparent,
                                    RoundedCornerShape(9.dp)).padding(vertical = 3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(prayer.nameArabic, color = if (active) tones.accent else tones.ink,
                                        fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(prayer.formatted12h(), color = if (active) tones.accent else tones.ink,
                                        fontSize = 12.sp, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }

            if (showCityPicker) PrayerCityPicker(viewModel) { showCityPicker = false }

            Spacer(Modifier.height(14.dp))

            if (shortcuts.size > 6) {
                renderCards(shortcuts.drop(6))
                Spacer(Modifier.height(14.dp))
            }


            Spacer(Modifier.height(16.dp))
        }
        }
        if (anchors != null) {
            HomeTour(shortcuts, anchors, scroll,
                onCity = { showCityPicker = true },
                onTheme = { viewModel.setDarkMode(!effectiveDark) },
                onFinish = onGuideFinished)
        }
    }
}

@Composable
private fun prayerClock(): androidx.compose.runtime.LongState {
    val time = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val tick = System.currentTimeMillis()
                time.longValue = tick
                delay(1_000L - tick % 1_000L)
            }
        }
    }
    return time
}

@Composable
private fun HomeCountdown(deadline: Long, color: Color, now: () -> Long) {
    val clock = PrayerTimesCalculator.formatCountdown((deadline - now()).coerceAtLeast(0L))
    val digits = buildString(clock.length) {
        clock.forEach { ch -> append(ch.digitToIntOrNull()?.let { '٠' + it } ?: ch) }
    }
    Text(digits, color = color, fontSize = 32.sp, fontWeight = FontWeight.Bold,
        fontFamily = com.dhikri.islamic.ui.theme.ReadingFont, maxLines = 1,
        style = androidx.compose.ui.text.TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr))
}

@Composable
private fun RowScope.HomeTile(label: String, @androidx.annotation.DrawableRes icon: Int, action: () -> Unit, modifier: Modifier) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    Column(
        modifier = modifier.weight(1f)
            .clip(RoundedCornerShape(13.dp))
            .royalGlass(tones.dark, crown = true)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                if (lifecycle.currentState == Lifecycle.State.RESUMED) action()
            }
            .padding(start = 5.dp, end = 5.dp, top = 13.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(icon), null, Modifier.size(62.dp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val mask = Brush.radialGradient(0f to Color.Black, .76f to Color.Black,
                    1f to Color.Transparent, radius = size.minDimension * .5f)
                onDrawWithContent {
                    drawContent()
                    drawRect(mask, blendMode = BlendMode.DstIn)
                }
            })
        Text(label, fontFamily = com.dhikri.islamic.ui.theme.CairoTitle, color = tones.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center)
    }
}

@Composable
private fun ModernSeek15IconButton(
    isForward: Boolean,
    onClick: () -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClickLabel=if(isForward) "تقديم 15 ثانية" else "ترجيع 15 ثانية",onClick=onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
            val tint = tones.muted(Color(0xFFFFF3D1))
            if (isForward) {
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    style = stroke
                )
                val tipX = size.width * 0.77f
                val tipY = size.height * 0.16f
                val arrow = Path().apply {
                    moveTo(tipX - 3.5.dp.toPx(), tipY - 1.5.dp.toPx())
                    lineTo(tipX, tipY)
                    lineTo(tipX - 1.2.dp.toPx(), tipY + 3.6.dp.toPx())
                }
                drawPath(path = arrow, color = tint, style = stroke)
            } else {
                drawArc(
                    color = tint,
                    startAngle = -125f,
                    sweepAngle = -290f,
                    useCenter = false,
                    style = stroke
                )
                val tipX = size.width * 0.23f
                val tipY = size.height * 0.16f
                val arrow = Path().apply {
                    moveTo(tipX + 3.5.dp.toPx(), tipY - 1.5.dp.toPx())
                    lineTo(tipX, tipY)
                    lineTo(tipX + 1.2.dp.toPx(), tipY + 3.6.dp.toPx())
                }
                drawPath(path = arrow, color = tint, style = stroke)
            }
        }
        Text(
            text = "15",
            color = tones.muted(Color(0xFFFFF3D1)),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )
    }
}


@Composable
fun PrayerTimesScreen(viewModel: DhikriViewModel, onBack: () -> Unit) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val nowMillis by prayerClock()
    var showCityPicker by remember { mutableStateOf(false) }
    val minute by remember { derivedStateOf(structuralEqualityPolicy()) { nowMillis / 60_000L } }
    val prayerSchedule = remember(settings, minute) {
        PrayerTimesCalculator.computeSchedule(settings.prayerCityName, minute * 60_000L, settings.prayerConfig())
    }
    Surface(modifier=Modifier.fillMaxSize(),color=tones.paper,contentColor=tones.ink) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                IconButton(onClick=onBack) {Icon(Icons.Default.Close,"رجوع",tint=tones.accent)}
                Text("مواقيت الصلاة", Modifier.weight(1f), fontWeight=FontWeight.Bold,
                    fontSize=21.sp, textAlign=TextAlign.Center)
                Spacer(Modifier.width(48.dp))
            }
            TextButton(onClick={showCityPicker=true}) {
                Icon(Icons.Default.LocationOn, null, tint=tones.accent)
                Spacer(Modifier.width(6.dp))
                Text(prayerSchedule.city.nameArabic, color=tones.accent)
                Icon(Icons.Default.ArrowDropDown, "تغيير المدينة", tint=tones.accent)
            }
            Text("مواقيت محسوبة قد تختلف عن التقويم الرسمي لمدينتك",fontSize=13.sp,textAlign=TextAlign.Center)
            Rosette()
            Box(Modifier.fillMaxWidth().clip(MasjidArch).height(255.dp),contentAlignment=Alignment.TopCenter) {
                Artwork(R.drawable.prayer_lake,Modifier.fillMaxWidth().height(155.dp).align(Alignment.BottomCenter))
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(tones.surface(Color(0xFF0C2648)),tones.surface(Color(0xFF0C2648)),Color.Transparent,Color.Transparent))))
                Column(Modifier.padding(top=42.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("باقي على صلاة ${prayerSchedule.nextPrayer.nameArabic}",color=tones.accent,fontSize=18.sp)
                    HomeCountdown(prayerSchedule.nextPrayer.timeMillis, tones.ink) { nowMillis }
                }
            }
            prayerSchedule.prayers.forEach { p ->
                val active=p.timeMillis == prayerSchedule.nextPrayer.timeMillis
                val fg=if(active) Midnight else tones.ink
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(if(active)Gilt else Brush.horizontalGradient(listOf(tones.paper,tones.surface(Color(0xFF102846)))))
                    .padding(horizontal=20.dp,vertical=13.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(p.nameArabic,Modifier.weight(1f),color=fg,fontSize=17.sp)
                    Text(p.formatted12h(),color=fg,fontWeight=FontWeight.Bold,fontSize=18.sp)
                    Spacer(Modifier.width(14.dp))
                    Icon(Icons.Default.Schedule,null,tint=if(active)Midnight else tones.accent)
                }
            }
            OutlinedButton(onClick={ viewModel.setPreAdhanReminderEnabled(context,!settings.preAdhanReminderEnabled) }) {
                Text(if(settings.preAdhanReminderEnabled)"إيقاف التذكير قبل الصلاة" else "تفعيل التذكير قبل الصلاة",color=tones.accent)
            }
            Artwork(R.drawable.filigree,Modifier.fillMaxWidth().height(64.dp))
        }
    }
    if (showCityPicker) PrayerCityPicker(viewModel) { showCityPicker = false }
}

@Composable
private fun PrayerCityPicker(viewModel: DhikriViewModel, dismiss: () -> Unit) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { dismiss() },
        title = { Text("اختر مدينتك لمواقيت الصلاة", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PrayerTimesCalculator.cities.forEach { city ->
                    val selected = city.nameArabic == settings.prayerCityName
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.setPrayerCityName(context, city.nameArabic)
                                dismiss()
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) tones.panel else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = city.nameArabic,
                            color = if (selected) tones.accent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { dismiss() }) { Text("إغلاق") }
        }
    )
}

internal fun miniDismissDirection(dx:Float,width:Float,cancel:Boolean):Int = when {
    cancel || width<=0f || abs(dx)<width*.25f -> 0
    dx>0f -> 1
    else -> -1
}

@Composable
private fun MiniTimeline(trackId:String,modifier:Modifier) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val ticks = remember(trackId) {
        PodcastPlaybackService.state.map {
            if(it.episodeId==trackId) it.currentPositionMs.coerceAtLeast(0)/1000 to it.durationMs.coerceAtLeast(0)/1000
            else 0 to 0
        }.distinctUntilChanged()
    }
    val clock by ticks.collectAsStateWithLifecycle(0 to 0)
    val (elapsed,total) = clock
    fun time(n:Int) = "${n/60}:${(n%60).toString().padStart(2,'0')}"
    Column(modifier,verticalArrangement=Arrangement.spacedBy(3.dp)) {
        LinearProgressIndicator(progress={if(total>0) (elapsed.toFloat()/total).coerceIn(0f,1f) else 0f},
            modifier=Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),color=tones.accent,trackColor=tones.ink.copy(alpha=.18f))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(time(elapsed),color=tones.ink,fontSize=10.sp,maxLines=1)
            Text(if(total>0) time(total) else "--:--",color=tones.ink.copy(alpha=.75f),fontSize=10.sp,maxLines=1)
        }
    }
}

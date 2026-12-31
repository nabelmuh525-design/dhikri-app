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
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.roundToInt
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
    val settings by viewModel.settings.collectAsState()
    val updateMessage by viewModel.updateStatusMsg.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    // The mini player has no timeline. Ignore position ticks while the same track plays.
    val miniPlayer = remember {
        PodcastPlaybackService.state.map { it.copy(currentPositionMs = 0) }.distinctUntilChanged()
    }
    val activePlayback by miniPlayer.collectAsStateWithLifecycle(com.dhikri.islamic.data.podcast.PodcastPlaybackState())
    val updateProgress by viewModel.updateProgress.collectAsState()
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
        var shortcuts by remember { mutableStateOf(Shortcut.decode(store.getString("order",null))) }
        var ramadan by remember { mutableStateOf(store.getBoolean("ramadan",false)) }
        androidx.compose.runtime.DisposableEffect(store) {
            val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
                if (key == "order") shortcuts = Shortcut.decode(prefs.getString("order",null))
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
                            Rosette()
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
                    val miniSwipeX = remember(activePlayback.episodeId) { Animatable(0f) }
                    val miniScope = rememberCoroutineScope()
                    val dismissThresholdPx = with(LocalDensity.current) { 100.dp.toPx() }
                    val offscreenTargetPx = with(LocalDensity.current) { 420.dp.toPx() }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 12.dp)
                            .offset { IntOffset(miniSwipeX.value.roundToInt(), 0) }
                            .graphicsLayer {
                                alpha = (1f - abs(miniSwipeX.value) / (dismissThresholdPx * 2.2f)).coerceIn(0.15f, 1f)
                            }
                            .pointerInput(activePlayback.episodeId) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        miniScope.launch {
                                            if (abs(miniSwipeX.value) >= dismissThresholdPx) {
                                                val dir = if (miniSwipeX.value >= 0f) 1f else -1f
                                                miniSwipeX.animateTo(dir * offscreenTargetPx, tween(180))
                                                PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_STOP)
                                            } else {
                                                miniSwipeX.animateTo(0f, tween(180))
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        miniScope.launch { miniSwipeX.animateTo(0f, tween(180)) }
                                    },
                                    onHorizontalDrag = { _, dragAmount ->
                                        miniScope.launch {
                                            miniSwipeX.snapTo(miniSwipeX.value + dragAmount)
                                        }
                                    }
                                )
                            }
                            .clickable {
                                if (activePlayback.isRadio) {
                                    onOpenRadio()
                                } else if (activePlayback.showId.startsWith("quran_")) {
                                    onOpenRecitationPlayer()
                                } else {
                                    onOpenPodcasts()
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = tones.panel.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(SoftGold)
                                    .clickable {
                                        PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_TOGGLE)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (activePlayback.isRadio) Icons.Default.Stop else if (activePlayback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (activePlayback.isRadio) "إيقاف البث" else if (activePlayback.isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = EmeraldDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activePlayback.episodeTitle,
                                    color = tones.ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        activePlayback.waitingForFocus -> "بانتظار انتهاء المقاطعة الصوتية"
                                        activePlayback.isRadio && activePlayback.isBuffering && activePlayback.reconnectAttempt > 0 ->
                                            "إعادة الاتصال • ${activePlayback.reconnectAttempt} من 3"
                                        activePlayback.isRadio && activePlayback.isBuffering -> "جارٍ الاتصال بالمحطة…"
                                        else -> activePlayback.showTitle
                                    },
                                    color = tones.accent,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!activePlayback.isRadio) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    ModernSeek15IconButton(
                                        isForward = false,
                                        onClick = {
                                            PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_REWIND)
                                        }
                                    )
                                    ModernSeek15IconButton(
                                        isForward = true,
                                        onClick = {
                                            PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_FORWARD)
                                        }
                                    )
                                }
                            }
                            if (!activePlayback.isRadio) IconButton(
                                onClick = {
                                    PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_STOP)
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "إغلاق المشغل",
                                    tint = tones.ink.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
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
            Text(
                text = "﴿ أَلَا بِذِكۡرِ ٱللَّهِ تَطۡمَئِنُّ ٱلۡقُلُوبُ ﴾",
                modifier = strip.padding(horizontal = 24.dp, vertical = 11.dp),
                fontFamily = HafsFontFamily, fontSize = 20.sp,
                color = tones.muted(Color(0xFFFFF3D1)), textAlign = TextAlign.Center
            )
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

            Text("كل ذكر لله .. يقرّبك من الله", modifier = strip.padding(horizontal = 24.dp, vertical = 12.dp),
                textAlign = TextAlign.Center, color = tones.ink, fontWeight = FontWeight.Medium)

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
            .size(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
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
    val settings by viewModel.settings.collectAsState()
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
    val settings by viewModel.settings.collectAsState()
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

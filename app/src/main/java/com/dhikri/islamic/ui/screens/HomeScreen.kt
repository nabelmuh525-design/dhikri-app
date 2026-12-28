package com.dhikri.islamic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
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
    onOpenHijri: () -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val todayTasbih by viewModel.todayTasbihTotal.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val updateMessage by viewModel.updateStatusMsg.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val activePlayback by PodcastPlaybackService.state.collectAsState()
    val updateProgress by viewModel.updateProgress.collectAsState()
    val context = LocalContext.current

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showCityPicker by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val prayerSchedule = remember(settings.prayerCityName, nowMillis / 1000L) {
        PrayerTimesCalculator.computeSchedule(settings.prayerCityName, nowMillis)
    }

    val datePillText = remember(prayerSchedule.city, nowMillis / 60_000L) {
        SimpleDateFormat("EEEE • d MMMM yyyy", Locale("ar")).apply {
            timeZone = java.util.TimeZone.getTimeZone(prayerSchedule.city.timeZoneId)
        }.format(Date(nowMillis))
    }
    val navy = tones.paper
    val next = prayerSchedule.nextPrayer

    BoxWithConstraints(Modifier.fillMaxSize().background(navy)) {
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (availableUpdate == null && updateMessage?.startsWith("تعذّر فحص") == true) {
                TextButton(onClick = { viewModel.checkForAppUpdate(context = context.applicationContext) },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("تعذّر فحص التحديثات  •  إعادة المحاولة", color = tones.accent)
                }
            }
            availableUpdate?.let { update ->
                Surface(color = SoftGold, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.SystemUpdate, null, tint = EmeraldDark)
                        Text("تحديث جديد متاح  v${update.latestVersion}", Modifier.weight(1f),
                            color = EmeraldDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Button(onClick = { viewModel.installAppUpdate(context) }, enabled = updateProgress == null,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark, contentColor = Color.White)) {
                            Text(updateProgress?.let { "$it%" } ?: "تحديث الآن")
                        }
                    }
                }
            }
        val heroHeight = (this@BoxWithConstraints.maxHeight - 420.dp).coerceIn(240.dp, 350.dp)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth().background(tones.panel)) {
                val phase = remember(settings.timedScene, prayerSchedule.city, nowMillis / 60000L) {
                    if (settings.timedScene) scenePhase(prayerSchedule.city, nowMillis) else null
                }
                Image(
                    painterResource(when (phase) {
                        "night" -> com.dhikri.islamic.R.drawable.home_night
                        null -> tones.scene
                        else -> com.dhikri.islamic.R.drawable.home_day
                    }), null, Modifier.matchParentSize(),
                    alignment = Alignment.TopEnd, contentScale = ContentScale.Crop,
                    colorFilter = sceneTint(phase)
                )
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0f to navy.copy(alpha = if (effectiveDark && phase != null && phase != "night") .77f else if (effectiveDark) .22f else .63f), .50f to navy.copy(alpha = if (effectiveDark && phase != null && phase != "night") .47f else if (effectiveDark) .08f else .42f),
                    .82f to Color.Transparent, 1f to navy
                )))
                Column(Modifier.fillMaxWidth().heightIn(min = heroHeight).padding(horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("ذِكْرِي", color = tones.accent, fontWeight = FontWeight.Bold, fontSize = 25.sp)
                        Spacer(Modifier.weight(1f))
                        Text(prayerSchedule.city.nameArabic, color = tones.ink,
                            modifier = Modifier.clickable { showCityPicker = true }.padding(12.dp))
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, "الإعدادات", tint = tones.accent)
                        }
                    }
                    Box(Modifier.fillMaxWidth().clickable { onOpenPrayerTimes() }, contentAlignment = Alignment.TopCenter) {
                        Column(Modifier.padding(top = 5.dp, bottom = 90.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Rosette()
                            Text("باقي على صلاة ${next.nameArabic}", color = tones.ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(PrayerTimesCalculator.formatCountdown(prayerSchedule.millisRemaining),
                                    color = tones.ink, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeTile("المسبحة", R.drawable.glass_tasbih, onOpenTasbih)
                    HomeTile("التلاوات", R.drawable.glass_headphones, onOpenRecitations)
                    HomeTile("البودكاست", R.drawable.glass_podcast, onOpenPodcasts)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeTile("الرقية الشرعية", R.drawable.glass_ruqyah, onOpenRuqyah)
                    HomeTile("المصحف", R.drawable.glass_quran, onOpenQuran)
                    HomeTile("الأذكار", R.drawable.glass_adhkar, onOpenAdhkarTab)
                }
            }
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
                        color = tones.panel.copy(alpha = 0.72f),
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
                                    text = if (activePlayback.isRadio && activePlayback.isBuffering) "جارٍ الاتصال بالمحطة…" else activePlayback.showTitle,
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
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .background(tones.surface(Color(0xFF0D2849)), RoundedCornerShape(14.dp)),
                verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(48.dp))
                Text(datePillText, Modifier.weight(1f).clickable(onClick = onOpenHijri).padding(vertical = 12.dp),
                    textAlign = TextAlign.Center, color = tones.ink, fontSize = 14.sp)
                IconButton(onClick = { viewModel.setDarkMode(!effectiveDark) }) {
                    Icon(if (effectiveDark) Icons.Default.DarkMode else Icons.Default.WbSunny,
                        "تبديل مظهر التطبيق", tint = tones.accent)
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth()) {
                // Clean Verse Banner
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .shadow(6.dp, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    color = navy,
                    border = BorderStroke(1.2.dp, tones.accent.copy(alpha = 0.75f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "﴿ أَلَا بِذِكۡرِ ٱللَّهِ تَطۡمَئِنُّ ٱلۡقُلُوبُ ﴾",
                            fontFamily = HafsFontFamily,
                            fontSize = 20.sp,
                            color = tones.muted(Color(0xFFFFF3D1)),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Prayer Times & Live Countdown Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .shadow(4.dp, RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                color = tones.panel,
                border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(tones.surface(Color(0xFF081A31)), tones.paper)))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الصلاة القادمة: ${prayerSchedule.nextPrayer.nameArabic} • ${prayerSchedule.nextPrayer.formatted12h()}",
                                color = tones.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "متبقي ${PrayerTimesCalculator.formatCountdown(prayerSchedule.millisRemaining)}",
                                color = tones.ink,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tones.ink.copy(alpha = 0.12f),
                                modifier = Modifier.clickable { showCityPicker = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = "المدينة", tint = tones.accent, modifier = Modifier.size(14.dp))
                                    Text(prayerSchedule.city.nameArabic, color = tones.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            IconButton(
                                onClick = { viewModel.setPreAdhanReminderEnabled(context, !settings.preAdhanReminderEnabled) },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (settings.preAdhanReminderEnabled) tones.accent.copy(alpha = 0.25f)
                                        else tones.ink.copy(alpha = 0.10f)
                                    )
                            ) {
                                Icon(
                                    imageVector = if (settings.preAdhanReminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                    contentDescription = "تنبيه قبل الأذان",
                                    tint = if (settings.preAdhanReminderEnabled) tones.accent else tones.ink.copy(alpha = 0.75f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Artwork(R.drawable.prayer_lake,Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(14.dp)))
                    prayerSchedule.prayers.forEach { p ->
                        val isNext = p.nameArabic == prayerSchedule.nextPrayer.nameArabic
                        val fg = if(isNext) Midnight else tones.ink
                        Row(Modifier.fillMaxWidth().clip(CircleShape)
                            .background(if(isNext) Gilt else Brush.horizontalGradient(listOf(tones.paper,tones.surface(Color(0xFF0B2341)))))
                            .padding(horizontal=20.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(p.nameArabic,Modifier.weight(1f),color=fg,fontSize=16.sp,fontWeight=FontWeight.Bold)
                            Text(p.formatted12h(),color=fg,fontSize=16.sp,fontWeight=FontWeight.Bold)
                            Spacer(Modifier.width(12.dp))
                            Icon(if(isNext) Icons.Default.Schedule else Icons.Default.AccessTime,null,tint=if(isNext) Midnight else tones.accent)
                        }
                    }
                    Artwork(R.drawable.filigree,Modifier.fillMaxWidth().height(45.dp))
                }
            }

            if (showCityPicker) PrayerCityPicker(viewModel) { showCityPicker = false }

            Spacer(Modifier.height(14.dp))

            // Quick links
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeTile("المفضلة", R.drawable.glass_star, onOpenFavorites)
                    HomeTile("القائمة والأدوات", R.drawable.glass_tools, onOpenMore)
                }
                if (todayTasbih > 0) Text("اليوم: $todayTasbih تسبيحة", Modifier.clickable { onOpenTasbih() }, color = tones.ink)
            }
            Spacer(Modifier.height(14.dp))

            // 3. Bottom Inspirational Pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                shape = RoundedCornerShape(18.dp),
                color = if (effectiveDark) Color(0xFF132642) else Color(0xFFF5EFE3),
                border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (effectiveDark) SoftGold else EmeraldDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "كل ذكر لله .. يقرّبك من الله",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (effectiveDark) Color.White else EmeraldDark
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.Spa,
                        contentDescription = null,
                        tint = tones.surface(Color(0xFF2E7D32)),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

@Composable
private fun RowScope.HomeTile(label: String, @androidx.annotation.DrawableRes icon: Int, action: () -> Unit) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val shape = RoundedCornerShape(22.dp)
    val glass = Brush.linearGradient(
        0f to Color.White.copy(if (tones.dark) .22f else .86f),
        .38f to Color(0xFF87CCFF).copy(.10f),
        .72f to Color(0xFF509BE1).copy(.06f),
        1f to Color(0xFF92D4FF).copy(.22f)
    )
    val rim = Brush.linearGradient(
        0f to Color.White.copy(.92f),
        .32f to Color(0xFF84C8F9).copy(.55f),
        .60f to Color(0xFF6298C7).copy(.24f),
        1f to Color(0xFFACDDFF).copy(.89f)
    )
    BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        val side = maxWidth.coerceAtMost(136.dp)
        Column(
            modifier = Modifier.width(side).heightIn(min = side).clip(shape)
                .background(glass).border(1.dp, rim, shape)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = action)
                .padding(horizontal = 3.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(painterResource(icon), contentDescription = null,
                modifier = Modifier.size((side * .57f).coerceAtMost(70.dp)))
            Spacer(Modifier.height(4.dp))
            Text(label, color = tones.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center)
        }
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
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showCityPicker by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val prayerSchedule = remember(settings.prayerCityName, nowMillis / 1000L) {
        PrayerTimesCalculator.computeSchedule(settings.prayerCityName, nowMillis)
    }
    Surface(modifier=Modifier.fillMaxSize(),color=tones.paper,contentColor=tones.ink) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                IconButton(onClick=onBack) {Icon(Icons.Default.Close,"رجوع",tint=tones.accent)}
                Text("مواقيت الصلاة",fontWeight=FontWeight.Bold,fontSize=21.sp)
                Text("مواقيت محسوبة قد تختلف عن التقويم الرسمي لمدينتك",fontSize=13.sp,textAlign=TextAlign.Center)
                TextButton(onClick={showCityPicker=true}) {Text(prayerSchedule.city.nameArabic,color=tones.accent)}
            }
            Rosette()
            Box(Modifier.fillMaxWidth().clip(MasjidArch).height(255.dp),contentAlignment=Alignment.TopCenter) {
                Artwork(R.drawable.prayer_lake,Modifier.fillMaxWidth().height(155.dp).align(Alignment.BottomCenter))
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(tones.surface(Color(0xFF0C2648)),tones.surface(Color(0xFF0C2648)),Color.Transparent,Color.Transparent))))
                Column(Modifier.padding(top=42.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("باقي على صلاة ${prayerSchedule.nextPrayer.nameArabic}",color=tones.accent,fontSize=18.sp)
                    Text(PrayerTimesCalculator.formatCountdown(prayerSchedule.millisRemaining),fontWeight=FontWeight.Bold,fontSize=34.sp)
                }
            }
            prayerSchedule.prayers.forEach { p ->
                val active=p.nameArabic==prayerSchedule.nextPrayer.nameArabic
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

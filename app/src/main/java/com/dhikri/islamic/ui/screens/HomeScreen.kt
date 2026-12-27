package com.dhikri.islamic.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.vector.ImageVector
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
    onContinueReading: (Int) -> Unit,
    onOpenQuran: () -> Unit,
    onOpenAdhkarTab: () -> Unit,
    onOpenRecitations: () -> Unit,
    onOpenRecitationPlayer: () -> Unit = onOpenRecitations,
    onOpenTasbih: () -> Unit,
    onOpenPodcasts: () -> Unit,
    onOpenRuqyah: () -> Unit,
    onOpenHadith: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenHijri: () -> Unit
) {
    val lastRead by viewModel.lastRead.collectAsState()
    val surahs by viewModel.surahs.collectAsState()
    val todayTasbih by viewModel.todayTasbihTotal.collectAsState()
    val settings by viewModel.settings.collectAsState()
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

    val lastSurahName = surahs.firstOrNull { it.id == (lastRead?.surahId ?: 1) }?.nameArabic ?: "الفاتحة"
    val lastPage = lastRead?.pageNumber ?: 1
    val lastAyah = lastRead?.ayahNumber ?: 1
    val datePillText = remember(prayerSchedule.city, nowMillis / 60_000L) {
        SimpleDateFormat("EEEE • d MMMM yyyy", Locale("ar")).apply {
            timeZone = java.util.TimeZone.getTimeZone(prayerSchedule.city.timeZoneId)
        }.format(Date(nowMillis))
    }
    val navy = Color(0xFF04162C)
    val next = prayerSchedule.nextPrayer
    val progress = (lastPage / 604f).coerceIn(0f, 1f)
    val percentage = java.text.NumberFormat.getPercentInstance(Locale("ar")).format(progress.toDouble())

    BoxWithConstraints(Modifier.fillMaxSize().background(navy)) {
        val heroHeight = (maxHeight - 370.dp).coerceIn(230.dp, 420.dp)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth().background(EmeraldDark)) {
                Image(
                    painterResource(R.drawable.home_night), null, Modifier.matchParentSize(),
                    alignment = Alignment.CenterStart, contentScale = ContentScale.Crop
                )
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0f to navy.copy(alpha = .22f), .50f to navy.copy(alpha = .08f),
                    .82f to Color.Transparent, 1f to navy
                )))
                Column(Modifier.fillMaxWidth().heightIn(min = heroHeight).statusBarsPadding().padding(horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("ذِكري", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 25.sp)
                        Spacer(Modifier.weight(1f))
                        Text(prayerSchedule.city.nameArabic, color = Color.White,
                            modifier = Modifier.clickable { showCityPicker = true }.padding(12.dp))
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, "الإعدادات", tint = SoftGold)
                        }
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Column(Modifier.padding(top = 14.dp, bottom = 80.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Mosque, null, tint = SoftGold, modifier = Modifier.size(32.dp))
                            Text("صلاة ${next.nameArabic}", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(PrayerTimesCalculator.formatCountdown(prayerSchedule.millisRemaining),
                                    color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(onClick = { onContinueReading(lastPage) }, shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF103258)) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Icon(Icons.Default.MenuBook, null, tint = SoftGold, modifier = Modifier.size(42.dp))
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                                Text("تابع القراءة", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("سورة $lastSurahName", color = Color.White, fontSize = 15.sp)
                                Text("صفحة $lastPage • آية $lastAyah", color = Color.White, fontSize = 13.sp)
                            }
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(percentage, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Box(Modifier.weight(1f).height(7.dp).clip(CircleShape).background(Color(0xFF4E739E))) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(SoftGold))
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeTile("المسبحة", Icons.Default.TouchApp, onOpenTasbih)
                    HomeTile("التلاوات", Icons.Default.Headphones, onOpenRecitations)
                    HomeTile("البودكاست", Icons.Default.Podcasts, onOpenPodcasts)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeTile("الرقية الشرعية", Icons.Default.VolunteerActivism, onOpenRuqyah)
                    HomeTile("الأحاديث", Icons.Default.MenuBook, onOpenHadith)
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth()) {
                // Translucent Floating Mini-Player (ONLY visible when Quran or Podcast is playing)
                if (activePlayback.episodeId.isNotBlank()) {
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
                                if (activePlayback.showId.startsWith("quran_")) {
                                    onOpenRecitationPlayer()
                                } else {
                                    onOpenPodcasts()
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = EmeraldDark.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.7f))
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
                                    imageVector = if (activePlayback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (activePlayback.isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = EmeraldDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activePlayback.episodeTitle,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activePlayback.showTitle,
                                    color = SoftGold,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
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
                            IconButton(
                                onClick = {
                                    PodcastPlaybackService.sendAction(context, PodcastPlaybackService.ACTION_STOP)
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "إغلاق المشغل",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .background(Color(0xFF0D2849), RoundedCornerShape(14.dp)),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenMore) { Icon(Icons.Default.Menu, "المزيد", tint = Color.White) }
                Text(datePillText, Modifier.weight(1f).clickable(onClick = onOpenHijri).padding(vertical = 12.dp),
                    textAlign = TextAlign.Center, color = Color.White, fontSize = 14.sp)
                IconButton(onClick = { viewModel.setDarkMode(!effectiveDark) }) {
                    Icon(if (effectiveDark) Icons.Default.DarkMode else Icons.Default.WbSunny,
                        "تبديل مظهر التطبيق", tint = SoftGold)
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
                    border = BorderStroke(1.2.dp, SoftGold.copy(alpha = 0.75f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "﴿ أَلَا بِذِكۡرِ ٱللَّهِ تَطۡمَئِنُّ ٱلۡقُلُوبُ ﴾",
                            fontFamily = HafsFontFamily,
                            fontSize = 20.sp,
                            color = Color(0xFFFFF3D1),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // In-App Update Notification Banner
            availableUpdate?.let { update ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFFF4D6),
                    border = BorderStroke(1.5.dp, SoftGold),
                    shadowElevation = 4.dp
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = EmeraldDark)
                                Column {
                                    Text(
                                        "تحديث جديد متاح (v${update.latestVersion})",
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldDark
                                    )
                                    Text(
                                        "اضغط للتحديث المباشر دون حذف بياناتك",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF5A4519)
                                    )
                                }
                            }
                            Button(
                                onClick = { viewModel.installAppUpdate(context) },
                                enabled = updateProgress == null,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark, contentColor = SoftGold)
                            ) {
                                Text(if (updateProgress != null) "${updateProgress}%" else "تحديث الآن")
                            }
                        }
                        updateProgress?.let { pct ->
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = EmeraldDark
                            )
                        }
                    }
                }
            }

            // Prayer Times & Live Countdown Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .shadow(4.dp, RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                color = EmeraldDark,
                border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xFF14345E), EmeraldDark)))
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
                                color = SoftGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "متبقي ${PrayerTimesCalculator.formatCountdown(prayerSchedule.millisRemaining)}",
                                color = Color.White,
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
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.clickable { showCityPicker = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = "المدينة", tint = SoftGold, modifier = Modifier.size(14.dp))
                                    Text(prayerSchedule.city.nameArabic, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            IconButton(
                                onClick = { viewModel.setPreAdhanReminderEnabled(context, !settings.preAdhanReminderEnabled) },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (settings.preAdhanReminderEnabled) SoftGold.copy(alpha = 0.25f)
                                        else Color.White.copy(alpha = 0.10f)
                                    )
                            ) {
                                Icon(
                                    imageVector = if (settings.preAdhanReminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                    contentDescription = "تنبيه قبل الأذان",
                                    tint = if (settings.preAdhanReminderEnabled) SoftGold else Color.White.copy(alpha = 0.75f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        prayerSchedule.prayers.forEach { p ->
                            val isNext = p.nameArabic == prayerSchedule.nextPrayer.nameArabic
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isNext) SoftGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f),
                                border = if (isNext) BorderStroke(1.dp, SoftGold) else null
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = p.nameArabic,
                                        fontSize = 10.sp,
                                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isNext) SoftGold else Color.White.copy(alpha = 0.85f),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = p.formatted12h().replace(" ص", "").replace(" م", ""),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showCityPicker) {
                AlertDialog(
                    onDismissRequest = { showCityPicker = false },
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
                                            showCityPicker = false
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) EmeraldDark else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = city.nameArabic,
                                        color = if (selected) SoftGold else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showCityPicker = false }) { Text("إغلاق") }
                    }
                )
            }

            Spacer(Modifier.height(14.dp))

            // 2. 2x3 Feature Grid (All Adhkar consolidated under one "الأذكار" button)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeTile("المصحف", Icons.Default.MenuBook, onOpenQuran)
                    HomeTile("الأذكار", Icons.Default.VolunteerActivism, onOpenAdhkarTab)
                    HomeTile("المفضلة", Icons.Default.Star, onOpenFavorites)
                }
                if (todayTasbih > 0) Text("اليوم: $todayTasbih تسبيحة", Modifier.clickable { onOpenTasbih() }, color = Color.White)
            }
            Spacer(Modifier.height(14.dp))

            // 3. Bottom Inspirational Pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                shape = RoundedCornerShape(18.dp),
                color = if (effectiveDark) Color(0xFF132642) else Color(0xFFF5EFE3),
                border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.45f))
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
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RowScope.HomeTile(label: String, icon: ImageVector, action: () -> Unit) {
    Surface(onClick = action, modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp),
        color = Color(0xFF103258)) {
        Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = SoftGold, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ModernSeek15IconButton(
    isForward: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
            val tint = Color(0xFFFFF3D1)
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
            color = Color(0xFFFFF3D1),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

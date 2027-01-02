package com.dhikri.islamic.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.dhikri.islamic.R
import com.dhikri.islamic.ui.theme.CairoTitle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhikri.islamic.ui.components.WhatsNewTracker
import com.dhikri.islamic.BuildConfig
import com.dhikri.islamic.data.update.DailyQuranReminders
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.EmeraldPrimary
import com.dhikri.islamic.ui.theme.ReadingThemes
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoreScreen(
    onDaily: (DailyPage) -> Unit,
    onOpenQuran: () -> Unit,
    onPodcasts: () -> Unit,
    onOpenRadio: () -> Unit,
    onAchievements: () -> Unit,
    onOpenKhatmah: () -> Unit,
    onOpenRecitations: () -> Unit,
    onOpenRuqyah: () -> Unit,
    onStories: () -> Unit,
    onOpenAsmaUlHusna: () -> Unit,
    onOpenTasbih: () -> Unit,
    onOpenHisnAlMuslim: () -> Unit,
    onOpenQibla: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSources: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val tabs = listOf("الكل", "القرآن", "العبادات", "أدوات")
    var selected by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    fun daily(page: DailyPage, tab: Int, icon: ImageVector) =
        MenuTool(page.label, tab, 0, 0, { onDaily(page) }, icon)
    val tools = listOf(
        MenuTool("الاستماع للقرآن", 1, R.drawable.glass_headphones, R.drawable.glass_day_headphones, onOpenRecitations),
        MenuTool("ختمة القرآن", 1, R.drawable.glass_quran, R.drawable.glass_day_quran, onOpenKhatmah),
        MenuTool("قصص الأنبياء", 1, R.drawable.glass_moon, R.drawable.glass_day_sun, onStories),
        MenuTool("المصحف", 1, R.drawable.glass_quran, R.drawable.glass_day_quran, onOpenQuran),
        daily(DailyPage.TAJWEED, 1, Icons.Default.RecordVoiceOver),
        MenuTool("المسبحة", 2, R.drawable.glass_tasbih, R.drawable.glass_day_tasbih, onOpenTasbih),
        MenuTool("الرقية الشرعية", 2, R.drawable.glass_ruqyah, R.drawable.glass_day_ruqyah, onOpenRuqyah),
        MenuTool("الأذكار وحصن المسلم", 2, R.drawable.glass_adhkar, R.drawable.glass_day_adhkar, onOpenHisnAlMuslim),
        MenuTool("أسماء الله الحسنى", 2, 0, 0, onOpenAsmaUlHusna, Icons.Default.AutoAwesome),
        MenuTool("اتجاه القبلة", 2, R.drawable.glass_qibla, R.drawable.glass_day_qibla, onOpenQibla),
        daily(DailyPage.PILGRIM, 2, Icons.Default.Mosque),
        daily(DailyPage.RAMADAN, 2, Icons.Default.NightsStay),
        MenuTool("البودكاست", 3, R.drawable.glass_podcast, R.drawable.glass_day_podcast, onPodcasts),
        MenuTool("الإذاعات الإسلامية", 3, 0, 0, onOpenRadio, Icons.Default.Radio),
        MenuTool("إنجازاتي", 3, 0, 0, onAchievements, Icons.Default.Insights),
        MenuTool("المفضلة", 3, R.drawable.glass_star, R.drawable.glass_day_star, onOpenFavorites),
        daily(DailyPage.FLOATING, 3, Icons.Default.ChatBubbleOutline),
        daily(DailyPage.WIDGET, 3, Icons.Default.Widgets),
        MenuTool("مركز التنزيلات", 3, 0, 0, onOpenDownloads, Icons.Default.CloudDownload),
        MenuTool("الإعدادات", 3, 0, 0, onOpenSettings, Icons.Default.Settings),
    )
    Scaffold(
        topBar = { DhikriCompactTopBar(title = "القائمة والأدوات", onBack = onBack) }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().background(tones.paper)) {
            Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { index, name ->
                    val active = selected == index
                    Box(Modifier.weight(1f).heightIn(min = 48.dp)
                        .selectable(active, role = Role.Tab, onClick = { selected = index }),
                        contentAlignment = Alignment.Center) {
                        Text(name, Modifier.fillMaxWidth().background(
                            if (active) tones.accent else tones.panel, RoundedCornerShape(22.dp)
                        ).padding(vertical = 8.dp), color = if (active) tones.paper else tones.ink,
                            fontFamily = CairoTitle, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            LazyColumn(
                state = androidx.compose.runtime.key(selected) { androidx.compose.foundation.lazy.rememberLazyListState() },
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp, 4.dp, 14.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(tools.filter { selected == 0 || it.tab == selected }.chunked(3)) { group ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally)) {
                        group.forEach { tool -> ToolCell(tool, Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
                if (selected == 0 || selected == 3) {
                    item {
                        ModernGroupedCard {
                            ModernMenuRow("المصادر والتراخيص والخصوصية", "تطبيق ذِكري v${BuildConfig.VERSION_NAME}", Icons.Default.Info, onOpenSources)
                            ModernDivider()
                            ModernMenuRow("مشاركة تطبيق ذِكري", "شارك الأجر مع أهلك وأصدقائك", Icons.Default.Share) {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "تطبيق ذِكري | DHIKRI — مصحف شريف، أذكار، مواقيت الصلاة، بوصلة القبلة، ومسبحة إلكترونية بدون إنترنت وبدون إعلانات:\nhttps://github.com/nabelmuh525-design/dhikri-app/releases/latest"
                                    )
                                }
                                context.startActivity(Intent.createChooser(share, "مشاركة تطبيق ذِكري"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernSectionHeader(title: String) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SoftGold)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = tones.accent
        )
    }
}

private data class MenuTool(
    val title: String, val tab: Int, val night: Int, val day: Int,
    val open: () -> Unit, val symbol: ImageVector? = null
)

@Composable
private fun ToolCell(tool: MenuTool, modifier: Modifier) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Surface(modifier = modifier, shape = RoundedCornerShape(17.dp),
        color = tones.panel, border = BorderStroke(1.dp, tones.ink.copy(alpha = .08f))) {
        Column(Modifier.clickable(role = Role.Button, onClick = tool.open)
            .heightIn(min = 96.dp).padding(horizontal = 3.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
            if (tool.symbol != null) {
                GlassSymbol(tool.symbol,46)
            } else {
                Image(painterResource(if (tones.dark) tool.night else tool.day), null,
                    Modifier.size(46.dp).clip(CircleShape))
            }
            Text(tool.title, color = tones.ink, fontFamily = CairoTitle,
                fontSize = 12.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ModernGroupedCard(content: @Composable ColumnScope.() -> Unit) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.68f)),
        shadowElevation = 3.dp
    ) {
        Column(content = content)
    }
}

@Composable
private fun ModernDivider() {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    HorizontalDivider(
        color = tones.accent.copy(alpha = 0.18f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun ModernMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tones.panel),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tones.accent, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = tones.accent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadCenterScreen(viewModel: DhikriViewModel, onBack: () -> Unit) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val allPackages by viewModel.downloadPackages.collectAsStateWithLifecycle()
    // Hide removed Stories package cleanly
    val packages = allPackages.filterNot { it.packageKey.contains("stories", ignoreCase = true) || it.titleArabic.contains("الحكايات") }
    val installedCount = packages.count { it.status == "INSTALLED" }
    val installedMb = packages.filter { it.status == "INSTALLED" }.sumOf { it.sizeBytes } / 1_048_576.0

    Scaffold(
        topBar = { DhikriCompactTopBar(title = "مركز التنزيلات", onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Modern Royal Navy & Gold Summary Hero Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.2.dp, tones.accent.copy(alpha = 0.7f)),
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(tones.surface(Color(0xFF163A69)), tones.panel)))
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(SoftGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CloudDone, contentDescription = null, tint = tones.accent, modifier = Modifier.size(26.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("المحتوى المحمّل دون إنترنت", color = tones.accent, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text(
                                "الحزم المثبّتة: $installedCount من ${packages.size}  •  الحجم: ${String.format(java.util.Locale.ROOT, "%.2f MB", installedMb)}",
                                color = tones.ink.copy(alpha = 0.92f),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            items(packages, key = { it.packageKey }) { pkg ->
                val sizeMb = String.format(java.util.Locale.ROOT, "%.2f MB", pkg.sizeBytes / 1_048_576.0)
                val isInstalled = pkg.status == "INSTALLED"
                val statusArabic = when (pkg.status) {
                    "INSTALLED" -> "محمّل"
                    "DOWNLOADING" -> "جاري التنزيل (${pkg.progressPercent}%)"
                    "PAUSED" -> "متوقف مؤقتاً"
                    "FAILED" -> "فشل التنزيل"
                    else -> "متاح للتنزيل"
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isInstalled) tones.muted(Color(0xFF4ADE80)).copy(alpha = 0.45f) else tones.accent.copy(alpha = 0.35f)
                    ),
                    shadowElevation = 3.dp
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(tones.panel),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (pkg.isCore == 1) Icons.Default.Verified else Icons.AutoMirrored.Filled.LibraryBooks,
                                        contentDescription = null,
                                        tint = tones.accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Text(pkg.titleArabic, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isInstalled) tones.surface(Color(0xFF14532D)).copy(alpha = 0.35f) else tones.accent.copy(alpha = 0.2f),
                                border = BorderStroke(0.8.dp, if (isInstalled) tones.muted(Color(0xFF4ADE80)) else tones.accent)
                            ) {
                                Text(
                                    text = statusArabic,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isInstalled) tones.muted(Color(0xFF4ADE80)) else tones.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(pkg.descriptionArabic, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("الإصدار ${pkg.version} • $sizeMb", fontSize = 12.sp, color = tones.accent, fontWeight = FontWeight.SemiBold)

                            if (pkg.isCore == 1) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = tones.panel.copy(alpha = 0.65f),
                                    border = BorderStroke(0.8.dp, tones.accent.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        "مدمج أساسي",
                                        color = tones.ink.copy(alpha = 0.9f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    when (pkg.status) {
                                        "INSTALLED" -> OutlinedButton(
                                            onClick = { viewModel.deleteOptionalPackage(pkg.packageKey) },
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, tones.accent.copy(alpha = 0.5f))
                                        ) {
                                            Text("حذف الحزمة", fontSize = 12.sp)
                                        }
                                        "DOWNLOADING", "PAUSED", "FAILED" -> {
                                            OutlinedButton(
                                                onClick = { viewModel.pauseOrCancelDownload(pkg.packageKey) },
                                                enabled = pkg.status == "DOWNLOADING",
                                                shape = RoundedCornerShape(12.dp)
                                            ) { Text("إيقاف", fontSize = 12.sp) }
                                            Button(
                                                onClick = { viewModel.startPackageDownload(pkg.packageKey) },
                                                enabled = pkg.status != "DOWNLOADING",
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = SoftGold, contentColor = Color(0xFF1F1604))
                                            ) { Text("إكمال", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                        }
                                        else -> Button(
                                            onClick = { viewModel.startPackageDownload(pkg.packageKey) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SoftGold, contentColor = Color(0xFF1F1604))
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("تنزيل أوفلاين", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        if (pkg.status == "DOWNLOADING" || pkg.status == "PAUSED") {
                            LinearProgressIndicator(
                                progress = { pkg.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                color = tones.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    viewModel: DhikriViewModel,
    onTrack: (String,Int) -> Unit,
    onBack: () -> Unit,
    onOpenPage: (Int, Int, Int) -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val favAdhkar by viewModel.favoriteAdhkar.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()

    val verses by viewModel.savedVerses.collectAsState(initial = emptyList())
    val chapters by viewModel.surahs.collectAsStateWithLifecycle()
    val prefs = LocalContext.current.getSharedPreferences("saved_audio",0)
    var stars by remember { mutableStateOf(prefs.getStringSet("tracks",emptySet()).orEmpty().toSet()) }
    val tracks = remember(stars) { savedTracks(stars) }
    var tab by rememberSaveable { mutableStateOf(-1) }
    val counts = listOf(bookmarks.size, verses.size, favAdhkar.size,tracks.size)
    val labels = listOf("العلامات","الآيات","الأذكار","التلاوات")
    val symbols = listOf(Icons.Default.Bookmark,Icons.AutoMirrored.Filled.MenuBook,Icons.Default.Spa,Icons.Default.Headphones)
    val back:()->Unit = { if(tab>=0) tab=-1 else onBack() }
    androidx.activity.compose.BackHandler(enabled=tab>=0) { tab=-1 }
    Scaffold(topBar = { DhikriCompactTopBar(title = labels.getOrNull(tab) ?: "المفضلة", onBack = back) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val folder = tab
            if(folder !in labels.indices) {
                LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    items(listOf(listOf(1,0),listOf(2,3))) { row ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                            row.forEach { i ->
                                val rim = if(tones.dark) Color(0xFF608CB8) else Color(0xFF9CBBD9)
                                val shape = RoundedCornerShape(26.dp)
                                Surface(modifier=Modifier.weight(1f),shape=shape,color=tones.panel,
                                    border=BorderStroke(1.dp,Brush.linearGradient(listOf(Color.White,rim,rim.copy(alpha=.25f),rim)))) {
                                    Column(Modifier.clickable { tab=i }
                                        .background(Brush.linearGradient(listOf(rim.copy(alpha=.55f),tones.panel,tones.panel,rim.copy(alpha=.38f))))
                                        .padding(vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally,
                                        verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                        if(i==2) Image(painterResource(if(tones.dark) R.drawable.glass_tasbih else R.drawable.glass_day_tasbih),null,Modifier.size(62.dp))
                                        else Icon(symbols[i],null,Modifier.size(62.dp),tint=tones.accent)
                                        Text(labels[i],fontFamily=CairoTitle,fontWeight=FontWeight.Bold,fontSize=19.sp,color=tones.ink)
                                        Text(counts[i].toString(),Modifier.background(rim.copy(alpha=.26f),CircleShape).padding(horizontal=18.dp,vertical=3.dp),color=tones.ink)
                                    }
                                }
                            }
                        }
                    }
                }
                return@Column
            }
            androidx.compose.runtime.key(folder) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding=PaddingValues(16.dp),
                    verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    if(counts[folder]==0) item {
                        Text(listOf("احفظ علامة من المصحف لتظهر هنا","أضف آية من صفحة القراءة","اضغط القلب بجانب الذكر لحفظه","اضغط النجمة بجانب السورة في مكتبة التلاوات")[folder],
                            Modifier.fillMaxWidth().padding(vertical=40.dp),textAlign=TextAlign.Center,color=tones.ink)
                    }
                    when(folder) {
                        0 -> items(bookmarks,key={"bm${it.id}"}) { b ->
                            SavedCard(b.label,"صفحة ${b.pageNumber}",{viewModel.deleteBookmark(b)}) {
                                onOpenPage(b.pageNumber,b.surahId,b.ayahNumber)
                            }
                        }
                        1 -> items(verses,key={"v${it.id}"}) { a ->
                            SavedCard("صفحة ${a.pageNumber}  •  الآية ${a.ayahNumber}",a.textHafsV20,{viewModel.toggleFavoriteAyah(a,true)}) {
                                onOpenPage(a.pageNumber,a.surahId,a.ayahNumber)
                            }
                        }
                        3 -> items(tracks,key={"track${it.first}"}) { (key,reader,chapter) ->
                            val name = chapters.firstOrNull { it.id==chapter }?.nameArabic ?: chapter.toString()
                            SavedCard("سورة $name",reader,{
                                stars=stars-key
                                prefs.edit().putStringSet("tracks",stars).apply()
                            }) { onTrack(key.substringBefore(':'),chapter) }
                        }
                        else -> items(favAdhkar,key={"d${it.id}"}) { d ->
                            SavedCard("ذِكر",d.textArabic,{viewModel.toggleAdhkarFavorite(d.id,true)})
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedCard(title:String, body:String, remove:()->Unit, open:(()->Unit)?=null) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    var expanded by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Surface(shape=RoundedCornerShape(18.dp),color=tones.panel) {
        Row(Modifier.fillMaxWidth().clickable { if(open!=null) open() else expanded=!expanded }.padding(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title,color=tones.accent,fontWeight=FontWeight.Bold,fontSize=14.sp)
                Text(body,color=tones.ink,lineHeight=29.sp,maxLines=if(expanded) Int.MAX_VALUE else 3,
                    overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            IconButton(onClick={confirm=true}) { Icon(Icons.Default.Star,"إزالة من المفضلة",tint=tones.accent) }
        }
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("إزالة من المفضلة؟")},
        confirmButton={TextButton(onClick={confirm=false;remove()}){Text("إزالة")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("إلغاء")}})
}

@Composable
internal fun GlassSymbol(symbol:ImageVector, size:Int, highlighted:Boolean=true) {
    val t = com.dhikri.islamic.ui.theme.LocalTones.current
    val shine = if(t.dark) Color(0xFF466589) else Color.White
    val shape=RoundedCornerShape(30)
    Surface(shape=shape, color=t.panel, border=BorderStroke(.8.dp,t.accent.copy(alpha=if(highlighted) .64f else .22f))) {
        Box(Modifier.size(size.dp).background(Brush.verticalGradient(listOf(shine,t.panel,t.panel,shine.copy(alpha=.45f)))),
            contentAlignment=Alignment.Center) {
            Icon(symbol,null,Modifier.fillMaxSize(.68f),tint=if(highlighted) t.accent else t.ink)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    onGuide: () -> Unit,
    onDaily: (DailyPage) -> Unit,
    viewModel: DhikriViewModel,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSources: () -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val updateProgress by viewModel.updateProgress.collectAsStateWithLifecycle()
    val updateStatusMsg by viewModel.updateStatusMsg.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var wirdEnabled by remember { mutableStateOf(DailyQuranReminders.isWirdEnabled(context)) }
    var kahfEnabled by remember { mutableStateOf(DailyQuranReminders.isKahfEnabled(context)) }
    var mulkEnabled by remember { mutableStateOf(DailyQuranReminders.isMulkEnabled(context)) }

    var activeGroup by rememberSaveable { mutableStateOf("") }
    val group = activeGroup
    val back: () -> Unit = { if (group.isEmpty()) onBack() else activeGroup = "" }
    androidx.activity.compose.BackHandler(enabled = group.isNotEmpty(), onBack = back)

    // Keep the parent list mounted in memory even when a shorter section is visible.
    val settingsList = androidx.compose.foundation.lazy.rememberLazyListState()
    val list = if (group.isEmpty()) settingsList else {
        androidx.compose.runtime.key(group) { androidx.compose.foundation.lazy.rememberLazyListState() }
    }
    Scaffold(topBar={DhikriCompactTopBar(title=group.ifEmpty{"الإعدادات"},onBack=back)}) { padding ->
        LazyColumn(state=list,modifier=Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            if(group.isEmpty()) {
                item {Rosette()}
                if(BuildConfig.DEBUG) context.getSharedPreferences("diagnostics",0).getString("last",null)?.let { report -> item { Text("آخر توقف مسجّل • $report") } }
                item {ModernSectionHeader("عام")}
                item {
                    ModernGroupedCard {
                        ModernMenuRow("دليل المستخدم","جولة في ميزات ذِكري وطريقة استخدامها",Icons.AutoMirrored.Filled.HelpOutline,onGuide)
                        ModernDivider()
                        ModernMenuRow("وضع رمضان","مواقيت الصيام وخطة الختمة",Icons.Default.NightsStay){onDaily(DailyPage.RAMADAN)}
                        ModernDivider()
                        ModernMenuRow("ويدجت الصلاة","العدّ التنازلي على شاشة الهاتف",Icons.Default.Widgets){onDaily(DailyPage.WIDGET)}
                        ModernDivider()
                        ModernMenuRow("المظهر","ليلي، نهاري أو تلقائي",Icons.Default.DarkMode){activeGroup="المظهر"}
                        ModernDivider()
                        ModernMenuRow("الخط","حجم خط المصحف وألوان القراءة",Icons.Default.TextFields){activeGroup="الخط"}
                        ModernDivider()
                        ModernMenuRow("المدينة",settings.prayerCityName,Icons.Default.LocationOn){activeGroup="المدينة"}
                    }
                }
                item {ModernSectionHeader("التنبيهات")}
                item {
                    ModernGroupedCard {
                        ModernMenuRow("الأذكار العائمة","تذكير صامت اختياري فوق التطبيقات",Icons.Default.ChatBubbleOutline){onDaily(DailyPage.FLOATING)}
                        ModernDivider()
                        ModernMenuRow("تجربة الإشعارات الآن","اختبار فوري على هذا الهاتف", Icons.Default.NotificationsActive) {
                            com.dhikri.islamic.data.update.PreAdhanReminderWorker.testNotification(context)
                        }
                        ModernDivider()
                        ModernMenuRow("إعدادات إشعارات الهاتف","السماح بالإشعارات والتحكم بالصوت",Icons.Default.Settings) {
                            openReminderSettings(context, false)
                        }
                        if (android.os.Build.VERSION.SDK_INT >= 31 && context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() == false) {
                            ModernDivider()
                            ModernMenuRow("السماح بالمنبهات الدقيقة","قد تتأخر التنبيهات بدون هذا الإذن",Icons.Default.Settings) {
                                openReminderSettings(context, true)
                            }
                        }
                        ModernDivider()
                        ModernMenuRow("الصلاة","تذكير قبل الصلاة",Icons.Default.Mosque){activeGroup="الصلاة"}
                        ModernDivider()
                        ModernMenuRow("الأذكار والورد","تذكيرات الصباح والمساء والسور",Icons.Default.NotificationsActive){activeGroup="الأذكار والورد"}
                        ModernDivider()
                        ModernMenuRow("الصوت والاهتزاز","المسبحة والأذكار",Icons.AutoMirrored.Filled.VolumeUp){activeGroup="الصوت والاهتزاز"}
                    }
                }
                item {
                    ModernGroupedCard {
                        ModernMenuRow("تحديث التطبيق",availableUpdate?.let{"متاح v${it.latestVersion}"} ?: BuildConfig.VERSION_NAME,Icons.Default.SystemUpdate){activeGroup="تحديث التطبيق"}
                        ModernDivider()
                        ModernMenuRow("التخزين والمعلومات","التنزيلات والمصادر والخصوصية",Icons.Default.Storage){activeGroup="التخزين والمعلومات"}
                    }
                }
                item {Artwork(com.dhikri.islamic.R.drawable.filigree,Modifier.fillMaxWidth().height(55.dp))}
            } else if(group=="تحديث التطبيق") {
                val next = availableUpdate
                val official = com.dhikri.islamic.data.update.AppUpdater.updatesEnabled
                item {
                    val busy = updateProgress != null || updateStatusMsg == "جارٍ البحث عن تحديث…"
                    val status = when {
                        !official -> "نسخة تجريبية مستقلة عن التحديثات الرسمية"
                        else -> updateStatusMsg ?: "تحقّق من توفر إصدار أحدث"
                    }
                    Surface(shape=RoundedCornerShape(26.dp),color=tones.panel,
                        border=BorderStroke(1.dp,tones.accent.copy(alpha=.36f))) {
                        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                            tones.accent.copy(alpha=.09f),Color.Transparent))).padding(20.dp),
                            horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(58.dp).background(tones.accent.copy(alpha=.12f),CircleShape),
                                contentAlignment=Alignment.Center) {
                                if(busy) CircularProgressIndicator(Modifier.size(28.dp),color=tones.accent,strokeWidth=2.dp)
                                else Icon(if(next!=null) Icons.Default.SystemUpdate else Icons.Default.PhoneAndroid,
                                    null,Modifier.size(30.dp),tint=tones.accent)
                            }
                            Text("الإصدار المثبّت",color=tones.ink.copy(alpha=.78f),fontSize=13.sp)
                            Text(BuildConfig.VERSION_NAME,style=androidx.compose.ui.text.TextStyle(
                                textDirection=androidx.compose.ui.text.style.TextDirection.Ltr),
                                fontSize=26.sp,fontWeight=FontWeight.Bold,color=tones.accent,maxLines=1,softWrap=false)
                            Text(status,Modifier.fillMaxWidth(),color=tones.ink,fontSize=14.sp,
                                lineHeight=24.sp,textAlign=TextAlign.Center)
                            updateProgress?.let { pct ->
                                LinearProgressIndicator(progress={pct.coerceIn(0,100)/100f},
                                    modifier=Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                    color=tones.accent,trackColor=tones.ink.copy(alpha=.12f))
                                Text("$pct%",color=tones.ink)
                            }
                            if(official) {
                                Button(onClick={
                                    if(next==null) viewModel.checkForAppUpdate(silent=false)
                                    else viewModel.installAppUpdate(context)
                                },enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),
                                    shape=RoundedCornerShape(16.dp),
                                    colors=ButtonDefaults.buttonColors(containerColor=SoftGold,contentColor=Color(0xFF07182C))) {
                                    Icon(if(next==null) Icons.Default.Refresh else Icons.Default.Download,null,Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if(next==null) "فحص التحديثات" else "تنزيل التحديث",fontFamily=CairoTitle,fontWeight=FontWeight.Bold)
                                }
                                if(next!=null) TextButton(enabled=!busy,onClick={viewModel.checkForAppUpdate(silent=false)}) {
                                    Text("إعادة الفحص",color=tones.accent)
                                }
                            }
                        }
                    }
                }
                item {
                    val notes = remember(next,context) {
                        if(next==null) WhatsNewTracker.highlightsForCurrentVersion(context)
                        else WhatsNewTracker.parseBullets(next.releaseNotes).ifEmpty {
                            listOf("لم تُرفق تفاصيل بهذا التحديث.")
                        }
                    }
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AutoAwesome,null,tint=tones.accent,modifier=Modifier.size(21.dp))
                            Text("ما الجديد؟",fontFamily=CairoTitle,fontSize=19.sp,color=tones.ink,fontWeight=FontWeight.Bold)
                        }
                        Text(if(next==null) "في الإصدار المثبّت" else "في التحديث المتاح  ${android.text.BidiFormatter.getInstance(true).unicodeWrap(next.latestVersion, android.text.TextDirectionHeuristics.LTR)}",
                            color=tones.accent,fontSize=13.sp)
                        Surface(shape=RoundedCornerShape(20.dp),color=tones.panel) {
                            Column(Modifier.fillMaxWidth().padding(horizontal=16.dp)) {
                                notes.forEachIndexed { index, note ->
                                    if(index>0) HorizontalDivider(color=tones.ink.copy(alpha=.09f))
                                    Row(Modifier.fillMaxWidth().padding(vertical=14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                        Box(Modifier.padding(top=8.dp).size(8.dp).background(tones.accent,CircleShape))
                                        Text(note,Modifier.weight(1f),color=tones.ink,fontSize=15.sp,lineHeight=26.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if(group=="التخزين والمعلومات") {
            item { ModernSectionHeader("التخزين والمعلومات") }

            item {
                ModernGroupedCard {
                    ModernMenuRow("إدارة التنزيلات والتخزين", "حذف أو تنزيل حزم التفسير دون المساس ببياناتك", Icons.Default.Storage, onOpenDownloads)
                    ModernDivider()
                    ModernMenuRow("المصادر والتراخيص والخصوصية", "حول تطبيق ذِكري v${BuildConfig.VERSION_NAME}", Icons.Default.Info, onOpenSources)
                }
            }
            } else if(group=="المدينة") {
                items(com.dhikri.islamic.domain.util.PrayerTimesCalculator.cities) { city ->
                    OutlinedButton(onClick={viewModel.setPrayerCityName(context,city.nameArabic);activeGroup=""},modifier=Modifier.fillMaxWidth()) {
                        Text(city.nameArabic+if(settings.prayerCityName==city.nameArabic)"  ✓" else "")
                    }
                }
            } else item {
                ModernGroupedCard {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                        when(group) {
                            "المظهر" -> {
                        ModernSettingToggleRow("تغيير الخلفية حسب الوقت", "الفجر والنهار والغروب والليل حسب مدينتك", Icons.Default.WbSunny, settings.timedScene) { viewModel.setTimedScene(it) }
                        ModernDivider()
                        Text("مظهر التطبيق (الوضع الليلي)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val options = listOf(
                                Triple("system", "تلقائي (النظام)", Icons.Default.BrightnessAuto),
                                Triple("light", "فاتح", Icons.Default.WbSunny),
                                Triple("dark", "داكن", Icons.Default.DarkMode)
                            )
                            options.forEach { (key, label, icon) ->
                                val selected = settings.themeMode == key
                                Surface(
                                    modifier = Modifier.weight(1f).clickable { viewModel.setThemeMode(key) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) tones.panel else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 0.8.dp,
                                        if (selected) tones.accent else tones.accent.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (selected) tones.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) tones.ink else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                            }
                            "الخط" -> {
                        Text("لون القراءة في المصحف (لراحة العين)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReadingThemes, key = { it.key }) { theme ->
                                val preferred = com.dhikri.islamic.ui.theme.readingThemeByKey(settings.readingThemeKey)
                                val selected = theme.key == (if (preferred.isDark == tones.dark) preferred.key else if (tones.dark) "amoled_dark" else "parchment")
                                Surface(
                                    modifier = Modifier.clickable { viewModel.setReadingTheme(theme.key) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = theme.background,
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) tones.accent else theme.dividerColor)
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(Modifier.size(16.dp).clip(CircleShape).background(theme.accentColor))
                                        Text(theme.labelArabic, color = theme.textColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = tones.accent.copy(alpha = 0.18f))

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("حجم خط المصحف", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = tones.accent.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    "${settings.mushafFontSizeSp.toInt()} sp",
                                    color = tones.accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Slider(
                            value = settings.mushafFontSizeSp,
                            onValueChange = { viewModel.setMushafFontSize(it) },
                            valueRange = 18f..42f,
                            colors = SliderDefaults.colors(thumbColor = tones.accent, activeTrackColor = tones.accent)
                        )
                            }
                            "الصوت والاهتزاز" -> {
                    ModernSettingToggleRow(
                        title = "الاهتزاز في السبحة والأذكار",
                        subtitle = "اهتزاز خفيف عند كل نقرة تسبيح أو ذكر",
                        icon = Icons.Default.Vibration,
                        checked = settings.vibrationEnabled,
                        onCheckedChange = { viewModel.setVibrationEnabled(it) }
                    )
                    ModernDivider()
                    ModernSettingToggleRow(
                        title = "صوت خرز السبحة الإلكترونية",
                        subtitle = "صوت نقر خشبي طبيعي أثناء التسبيح",
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        checked = settings.soundEnabled,
                        onCheckedChange = { viewModel.setSoundEnabled(it) }
                    )
                            }
                            "الأذكار والورد" -> {
                    ModernSettingToggleRow(
                        title = "تنبيهات الأذكار اليومية",
                        subtitle = "بعد الفجر والعشاء بربع ساعة",
                        icon = Icons.Default.NotificationsActive,
                        checked = settings.morningEveningAdhkarReminderEnabled,
                        onCheckedChange = { viewModel.setDhikrReminder(context, false, it) }
                    )
                    ModernDivider()
                    ModernSettingToggleRow(
                        title = "الاستغفار بعد الصلاة",
                        subtitle = "بعد كل صلاة بربع ساعة",
                        icon = Icons.Default.NotificationsActive,
                        checked = settings.postPrayerIstighfarEnabled,
                        onCheckedChange = { viewModel.setDhikrReminder(context, true, it) }
                    )
                    ModernDivider()
                    ModernSettingToggleRow(
                        title = "تذكير الورد اليومي",
                        subtitle = "يومياً الساعة 8:30 مساءً لمتابعة ختمتك",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        checked = wirdEnabled,
                        onCheckedChange = {
                            wirdEnabled = it
                            DailyQuranReminders.setWirdEnabled(context, it)
                        }
                    )
                    ModernDivider()
                    ModernSettingToggleRow(
                        title = "تنبيه سورة الكهف يوم الجمعة",
                        subtitle = "الجمعة 9:00 صباحاً — يفتح السورة مباشرة",
                        icon = Icons.Default.WbSunny,
                        checked = kahfEnabled,
                        onCheckedChange = {
                            kahfEnabled = it
                            DailyQuranReminders.setKahfEnabled(context, it)
                        }
                    )
                    ModernDivider()
                    ModernSettingToggleRow(
                        title = "تنبيه سورة الملك قبل النوم",
                        subtitle = "يومياً 10:00 مساءً — يفتح السورة مباشرة",
                        icon = Icons.Default.Bedtime,
                        checked = mulkEnabled,
                        onCheckedChange = {
                            mulkEnabled = it
                            DailyQuranReminders.setMulkEnabled(context, it)
                        }
                    )
                            }
                            "الصلاة" -> ModernSettingToggleRow("تذكير قبل الصلاة","قبل الأذان بعشر دقائق",Icons.Default.Mosque,
                                settings.preAdhanReminderEnabled){viewModel.setPreAdhanReminderEnabled(context,it)}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernSettingToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(tones.panel),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tones.accent, modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF1F1604),
                checkedTrackColor = SoftGold
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesAndLicensesScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = { DhikriCompactTopBar(title = "المصادر والتراخيص والخصوصية", onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SourceCard(
                    title = "1. مشروع تنزيل (Tanzil Project)",
                    body = "بيانات المصحف الشريف (quran-data.xml v1.0) والنص العثماني (quran-uthmani.txt v1.1) دون أي تعديل.\nحقوق النشر: © 2007-2026 Tanzil Project — رخصة Creative Commons Attribution 3.0.\nالموقع الرسمي: https://tanzil.net"
                )
            }
            item {
                SourceCard(
                    title = "2. موسوعة القرآن الكريم (QuranEnc.com)",
                    body = "حزمة خط حفص العثماني والنص المتوافق معه (Hafs_20.zip — مجمع الملك فهد لطباعة المصحف الشريف)، والمختصر (arabic_mokhtasar)، والتفسير الميسر (arabic_moyassar)، ومعاني الكلمات — السراج في بيان غريب القرآن (arabic_seraj) دون تعديل.\nالموقع الرسمي: https://quranenc.com"
                )
            }
            item {
                SourceCard(
                    title = "3. الأذكار والأدعية — كتاب حصن المسلم",
                    body = "أذكار الكتاب والسنة — الشيخ سعيد بن علي بن وهف القحطاني رحمه الله، عن طريق نسخة رقمية من YousefAsalya/Islamic-Pro-azkar-API على GitHub. الأدعية القرآنية من نص المصحف."
                )
            }
            item {
                SourceCard(
                    title = "4. صحيح البخاري وصحيح مسلم",
                    body = "نسخة رقمية من AhmedBaset/hadith-json على GitHub، إصدار v1.2.0. أرقام الأحاديث تتبع هذه النسخة وقد تختلف عن الطبعات الأخرى."
                )
            }
            item {
                SourceCard(
                    title = "5. قصص الأنبياء والتلاوات",
                    body = "سرد بالمعنى مستند إلى القرآن الكريم والتفسير الميسّر الصادر عن مجمع الملك فهد. الآيات في تبويب مستقل، ورابط التفسير يفتح موسوعة القرآن الكريم عند أول آية. تلاوات الآيات والرقية من EveryAyah وQuran Foundation وIslamic Network. تلاوات الإذاعة من MP3Quran وQuran University. تشمل محطات الدول بثّ الإذاعات ونسخ أوّاب زمان للمدن وبدائل دولية مبيّنة في القائمة."
                )
            }
            item {
                SourceCard(
                    title = "6. المواقيت وشروح الأسماء",
                    body = "مواقيت الصلاة محسوبة فلكياً وقد تختلف عن التقويم الرسمي لمدينتك. معاني الأسماء شروح مختصرة وليست اقتباسات حرفية."
                )
            }
            item {
                SourceCard(
                    title = "7. مناسك الحج والعمرة",
                    body = "السرد والتوجيهات صياغة مبسّطة للمعنى. لكلّ فقرة مرجع من القرآن أو الصحيحين أو فتاوى الشيخ ابن باز المنشورة على binbaz.org.sa. أرقام الأحاديث في هذه الأقسام بحسب ترقيم الصحيحين المتداول وقد تختلف عن ترقيم مكتبة الأحاديث. دليل الحج خاص بالتمتّع."
                )
            }
            item {
                SourceCard(
                    title = "8. التجويد والتاريخ",
                    body = "أمثلة حفص من مصحف التطبيق. مواضع الأحكام في الشرح مكتوبة إملائيًا للتعليم. المراجع تشمل منهج جمعية خيركم، وبغية المريد، ومواد جامعة أم القرى. التواريخ بحسب تقويم أم القرى، وتاريخ بدر بحسب المشهور كما أوردته وكالة الأنباء السعودية في الخبر 1772327."
                )
            }
            item {
                SourceCard(
                    title = "9. الخصوصية والاتصال",
                    body = "الأذكار العائمة اختيارية وتتطلب إذن الظهور فوق التطبيقات. لا تقرأ الشاشة أو اللمسات. تُحفظ العلامات والختمات والإعدادات وسجل الإنجازات والمحطات المفضلة على جهازك. يحتاج تشغيل الصوت عبر الشبكة وتنزيل الكتب وفحص التحديثات التلقائي إلى الإنترنت. قد ترى خدمات الاستضافة عنوان الإنترنت والملف المطلوب."
                )
            }
        }
    }
}

@Composable
private fun SourceCard(title: String, body: String) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.9.dp, tones.accent.copy(alpha = 0.4f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = tones.accent, fontSize = 15.sp)
            Text(body, fontSize = 13.5.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private fun openReminderSettings(context: android.content.Context, exact: Boolean) {
    val details = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        android.net.Uri.parse("package:" + context.packageName))
    val target = when {
        exact && android.os.Build.VERSION.SDK_INT >= 31 ->
            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, details.data)
        android.os.Build.VERSION.SDK_INT >= 26 ->
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        else -> details
    }
    runCatching { context.startActivity(target) }.recoverCatching { context.startActivity(details) }
        .onFailure { android.widget.Toast.makeText(context, "افتح إعدادات الهاتف ثم تطبيق ذِكري", android.widget.Toast.LENGTH_LONG).show() }
}

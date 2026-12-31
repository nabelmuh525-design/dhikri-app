package com.dhikri.islamic.ui.navigation

import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dhikri.islamic.ui.components.WhatsNewDialog
import com.dhikri.islamic.ui.components.WhatsNewTracker
import com.dhikri.islamic.ui.screens.*
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel

sealed class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    data object Home : BottomTab("home", "الرئيسية", Icons.Default.Home)
    data object Quran : BottomTab("quran", "القرآن", Icons.AutoMirrored.Filled.MenuBook)
    data object Khatmah : BottomTab("khatmah_tab", "الختمة", Icons.Default.AutoStories)
    data object Adhkar : BottomTab("adhkar", "الأذكار", Icons.Default.VolunteerActivism)
    data object Hadith : BottomTab(Routes.HADITH, "الأحاديث", Icons.AutoMirrored.Filled.MenuBook)
    data object Prayer : BottomTab("prayer_times", "المواقيت", Icons.Default.Schedule)
    data object Qibla : BottomTab("qibla_tab", "القبلة", Icons.Default.Explore)
}

object Routes {
    const val MUSHAF_PAGE = "mushaf/{page}?surahId={surahId}&ayahNumber={ayahNumber}"
    const val QURAN_SEARCH = "quran_search"
    const val ADHKAR_DETAIL = "adhkar_detail/{categoryId}/{mode}"
    const val MORE = "more"
    const val TASBIH = "tasbih"
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val SOURCES = "sources"
    const val FAVORITES = "favorites"
    const val KHATMAH = "khatmah"
    const val RECITATIONS = "recitations?openPlayer={openPlayer}&listen={listen}"
    const val HADITH = "hadith"
    const val RUQYAH = "ruqyah"
    const val ASMA_UL_HUSNA = "asma_ul_husna"
    const val QIBLA = "qibla"
    const val HIJRI = "hijri"
    const val PODCASTS = "podcasts"

    fun mushafPage(page: Int, surahId: Int = 0, ayahNumber: Int = 0) =
        "mushaf/${page.coerceIn(1, 604)}?surahId=$surahId&ayahNumber=$ayahNumber"
    fun recitations(openPlayer: Boolean = false, listen: Int = 0) = "recitations?openPlayer=$openPlayer&listen=$listen"
    fun adhkarDetail(categoryId: Int, mode: String = "all") = "adhkar_detail/$categoryId/$mode"
}

// Keep the outgoing tab at its original height while the bottom bar disappears.
@Composable
private fun TabViewport(insets: PaddingValues, content: @Composable () -> Unit) {
    var previousHeight by remember { mutableStateOf(0.dp) }
    val height = insets.calculateBottomPadding()
    if (height > 0.dp) SideEffect { previousHeight = height }
    Box(Modifier.fillMaxSize().padding(bottom = if (height > 0.dp) height else previousHeight)) {
        content()
    }
}

@Composable
fun DhikriAppShell(
    viewModel: DhikriViewModel,
    deepLinkTarget: Triple<Int, Int, Int>? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onReady: () -> Unit = {}
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val navController = rememberNavController()
    val context = LocalContext.current
    var showWhatsNew by remember { mutableStateOf(WhatsNewTracker.shouldShowForCurrentVersion(context)) }
    val tabs = listOf(BottomTab.Home, BottomTab.Hadith, BottomTab.Khatmah, BottomTab.Prayer, BottomTab.Qibla)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var guiding by rememberSaveable { mutableStateOf(WhatsNewTracker.needsGuide(context)) }
    val tourVisible = guiding && currentDestination?.route == BottomTab.Home.route
    val homeReady = !guiding && !showWhatsNew && currentDestination?.route == BottomTab.Home.route
    LaunchedEffect(homeReady) {
        if (homeReady) onReady()
    }
    val citySettings by viewModel.settings.collectAsState()
    val updateProgress by viewModel.updateProgress.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()

    val showBottomBar = tabs.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    val isOnSecondaryTab = currentDestination?.route in listOf(
        BottomTab.Hadith.route,
        BottomTab.Prayer.route,
        BottomTab.Quran.route,
        BottomTab.Khatmah.route,
        BottomTab.Adhkar.route,
        BottomTab.Qibla.route
    )

    fun navigateToTab(tab: BottomTab) {
        if (tab == BottomTab.Home) {
            val popped = navController.popBackStack(BottomTab.Home.route, inclusive = false)
            if (!popped) {
                navController.navigate(BottomTab.Home.route) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        } else {
            navController.navigate(tab.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(deepLinkTarget) {
        val target = deepLinkTarget ?: return@LaunchedEffect
        navController.navigate(Routes.mushafPage(target.first, target.second, target.third)) {
            launchSingleTop = true
        }
        onDeepLinkConsumed()
    }

    BackHandler(enabled = isOnSecondaryTab) {
        navigateToTab(BottomTab.Home)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Box(if (tourVisible) Modifier.clearAndSetSemantics {} else Modifier) {
                    DhikriElegantBottomBar(
                        tabs = tabs,
                        currentRoute = currentDestination?.route,
                        onSelect = { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            if (tab == BottomTab.Home || !selected) {
                                navigateToTab(tab)
                            }
                        }
                    )
                    if (tourVisible) Box(Modifier.matchParentSize().background(Color.Black.copy(.62f))
                        .pointerInput(Unit) { detectTapGestures {} })
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            NavHost(
                navController = navController,
                startDestination = BottomTab.Home.route,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(tween(120)) },
                exitTransition = { fadeOut(tween(100)) },
                popEnterTransition = { fadeIn(tween(120)) },
                popExitTransition = { fadeOut(tween(100)) }
            ) {
                composable(BottomTab.Home.route) {
                    TabViewport(innerPadding) {
                        HomeScreen(
                            guiding = tourVisible,
                            onGuideFinished = { openTools ->
                                WhatsNewTracker.markCurrentVersionSeen(context)
                                guiding = false
                                if (openTools) navController.navigate(Routes.MORE) { launchSingleTop = true }
                            },
                            viewModel = viewModel,
                            onOpenQuran = { navigateToTab(BottomTab.Quran) },
                            onOpenAdhkarTab = { navigateToTab(BottomTab.Adhkar) },
                            onOpenRecitations = { navController.navigate(Routes.recitations(false)) },
                            onOpenRecitationPlayer = { navController.navigate(Routes.recitations(true)) },
                            onOpenTasbih = { navController.navigate(Routes.TASBIH) },
                            onOpenRuqyah = { navController.navigate(Routes.RUQYAH) },
                            onOpenPrayerTimes = { navigateToTab(BottomTab.Prayer) },
                            onOpenPodcasts = { navController.navigate(Routes.PODCASTS) },
                            onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenMore = { navController.navigate(Routes.MORE) },
                            onOpenRadio = { navController.navigate("radio") },
                            onRamadan = { navController.navigate(DailyPage.RAMADAN.route) },
                            onOpenHijri = { navController.navigate(Routes.HIJRI) }
                        )
                    }
                }
                composable(BottomTab.Quran.route) {
                    QuranIndexScreen(
                        onStudy = { navController.navigate("study") },
                        onListen = { navController.navigate(Routes.recitations(false)) },
                        onSaved = { navController.navigate(Routes.FAVORITES) },
                        viewModel = viewModel,
                        onOpenPage = { page, surahId, ayahNumber ->
                            navController.navigate(Routes.mushafPage(page, surahId, ayahNumber))
                        },
                        onOpenSearch = { navController.navigate(Routes.QURAN_SEARCH) },
                        onBack = { navigateToTab(BottomTab.Home) }
                    )
                }
                composable(
                    route = Routes.MUSHAF_PAGE,
                    arguments = listOf(
                        navArgument("page") { type = NavType.IntType },
                        navArgument("surahId") { type = NavType.IntType; defaultValue = 0 },
                        navArgument("ayahNumber") { type = NavType.IntType; defaultValue = 0 }
                    )
                ) { entry ->
                    val page = entry.arguments?.getInt("page") ?: 1
                    val surahId = entry.arguments?.getInt("surahId") ?: 0
                    val ayahNumber = entry.arguments?.getInt("ayahNumber") ?: 0
                    MushafReaderScreen(
                        onListen = { navController.navigate(Routes.recitations(listen = it)) },
                        onIndex = { navigateToTab(BottomTab.Quran) },
                        initialPage = page,
                        initialSurahId = surahId,
                        initialAyahNumber = ayahNumber,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) }
                    )
                }
                composable(Routes.QURAN_SEARCH) {
                    QuranSearchScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenPage = { page, surahId, ayahNumber ->
                            navController.navigate(Routes.mushafPage(page, surahId, ayahNumber))
                        }
                    )
                }
                composable(BottomTab.Adhkar.route) {
                    AdhkarListScreen(
                        viewModel = viewModel,
                        onOpenCategory = { id, mode -> navController.navigate(Routes.adhkarDetail(id, mode)) },
                        onBack = { navigateToTab(BottomTab.Home) }
                    )
                }
                composable(
                    route = Routes.ADHKAR_DETAIL,
                    arguments = listOf(
                        navArgument("categoryId") { type = NavType.IntType },
                        navArgument("mode") { type = NavType.StringType }
                    )
                ) { entry ->
                    val catId = entry.arguments?.getInt("categoryId") ?: 27
                    val mode = entry.arguments?.getString("mode") ?: "all"
                    AdhkarDetailScreen(
                        categoryId = catId,
                        mode = mode,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(BottomTab.Khatmah.route) {
                    TabViewport(innerPadding) {
                        KhatmahScreen(
                            viewModel = viewModel,
                            onBack = { navigateToTab(BottomTab.Home) },
                            onOpenPage = { page -> navController.navigate(Routes.mushafPage(page)) }
                        )
                    }
                }
                composable(BottomTab.Qibla.route) {
                    TabViewport(innerPadding) {
                        QiblaCompassScreen(cityName=citySettings.prayerCityName,onCity={viewModel.setPrayerCityName(context,it)},onBack = { navigateToTab(BottomTab.Home) })
                    }
                }
                DailyPage.entries.forEach { page ->
                    composable(page.route) {
                        DailyScreen(page, viewModel, { navController.navigate(Routes.mushafPage(it)) },
                            { navController.popBackStack() })
                    }
                }
                composable(Routes.MORE) {
                    MoreScreen(
                        onDaily = { navController.navigate(it.route) },
                        onOpenQuran = { navigateToTab(BottomTab.Quran) },
                        onPodcasts = { navController.navigate(Routes.PODCASTS) },
                        onOpenRadio = { navController.navigate("radio") },
                        onAchievements = { navController.navigate("achievements") },
                        onStudy = { navController.navigate("study") },
                        onStories = { navController.navigate("prophets") },
                        onOpenKhatmah = { navController.navigate(Routes.KHATMAH) },
                        onOpenRecitations = { navController.navigate(Routes.recitations(false)) },
                        onOpenRuqyah = { navController.navigate(Routes.RUQYAH) },
                        onOpenAsmaUlHusna = { navController.navigate(Routes.ASMA_UL_HUSNA) },
                        onOpenTasbih = { navController.navigate(Routes.TASBIH) },
                        onOpenHisnAlMuslim = { navigateToTab(BottomTab.Adhkar) },
                        onOpenQibla = { navController.navigate(Routes.QIBLA) },
                        onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                        onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenSources = { navController.navigate(Routes.SOURCES) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.KHATMAH) {
                    KhatmahScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenPage = { page -> navController.navigate(Routes.mushafPage(page)) }
                    )
                }
                composable(
                    route = Routes.RECITATIONS,
                    arguments = listOf(
                        navArgument("listen") { type = NavType.IntType; defaultValue = 0 },
                        navArgument("openPlayer") { type = NavType.BoolType; defaultValue = false }
                    )
                ) { entry ->
                    val openPlayer = entry.arguments?.getBoolean("openPlayer") ?: false
                    RecitationsHubScreen(
                        viewModel = viewModel,
                        openActivePlayer = openPlayer,
                        initialSurah = entry.arguments?.getInt("listen") ?: 0,
                        onRead = { page, sid -> navController.navigate(Routes.mushafPage(page,sid,1)) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(BottomTab.Prayer.route) {
                    TabViewport(innerPadding) {
                        PrayerTimesScreen(viewModel) { navigateToTab(BottomTab.Home) }
                    }
                }
                composable(Routes.HADITH) {
                    TabViewport(innerPadding) {
                        HadithLibraryScreen(onBack = { navController.popBackStack() })
                    }
                }
                composable("radio") { RadioScreen { navController.popBackStack() } }
                composable("achievements") { AchievementsScreen(viewModel) { navController.popBackStack() } }
                composable("study") { StudyScreen(viewModel) { navController.popBackStack() } }
                composable("prophets") { ProphetsScreen(viewModel) { navController.popBackStack() } }
                composable(Routes.RUQYAH) {
                    RuqyahScreen(viewModel, onBack = { navController.popBackStack() })
                }
                composable(Routes.ASMA_UL_HUSNA) {
                    AsmaUlHusnaScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.QIBLA) {
                    QiblaCompassScreen(cityName=citySettings.prayerCityName,onCity={viewModel.setPrayerCityName(context,it)},onBack = { navController.popBackStack() })
                }
                composable(Routes.HIJRI) {
                    HijriCalendarModernScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.TASBIH) {
                    TasbihScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(Routes.PODCASTS) {
                    IslamicPodcastScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.DOWNLOADS) {
                    DownloadCenterScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                }
                composable(Routes.FAVORITES) {
                    FavoritesScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenPage = { page, surahId, ayahNumber ->
                            navController.navigate(Routes.mushafPage(page, surahId, ayahNumber))
                        }
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onGuide = {
                            guiding = true
                            navigateToTab(BottomTab.Home)
                        },
                        onDaily = { navController.navigate(it.route) },
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                        onOpenSources = { navController.navigate(Routes.SOURCES) }
                    )
                }
                composable(Routes.SOURCES) {
                    SourcesAndLicensesScreen(onBack = { navController.popBackStack() })
                }
            }

            if (showWhatsNew) {
                WhatsNewDialog(
                    onDismiss = {
                        WhatsNewTracker.markCurrentVersionSeen(context)
                        showWhatsNew = false
                    }
                )
            }

            // Floating Auto-Update Download Overlay
            updateProgress?.let { pct ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = innerPadding.calculateBottomPadding())
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = tones.panel.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, tones.accent),
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = tones.accent)
                            Text(
                                text = "جاري تنزيل تحديث ذِكري (${availableUpdate?.latestVersion ?: ""})... $pct%",
                                color = tones.ink,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        LinearProgressIndicator(
                            progress = { pct / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = tones.accent,
                            trackColor = tones.ink.copy(alpha = 0.2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DhikriElegantBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onSelect: (BottomTab) -> Unit
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Surface(color = tones.paper) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .royalGlass(tones.dark)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = currentRoute == tab.route
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(tab) }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (tab == BottomTab.Qibla) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(
                                    if (tones.dark) com.dhikri.islamic.R.drawable.glass_qibla
                                    else com.dhikri.islamic.R.drawable.glass_day_qibla
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(if (selected) 25.dp else 22.dp)
                            )
                        } else Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) tones.accent else tones.ink.copy(alpha = 0.78f),
                            modifier = Modifier.size(if (selected) 25.dp else 22.dp)
                        )
                        Text(
                            text = tab.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) tones.accent else tones.ink.copy(alpha = 0.80f),
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .width(if (selected) 26.dp else 0.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(SoftGold)
                        )
                    }
                    if (index < tabs.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(tones.ink.copy(alpha = 0.16f))
                        )
                    }
                }
            }
        }
    }
}

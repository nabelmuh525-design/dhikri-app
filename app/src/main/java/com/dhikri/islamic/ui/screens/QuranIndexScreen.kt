package com.dhikri.islamic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhikri.islamic.domain.util.ArabicTextNormalizer
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranIndexScreen(
    onListen: () -> Unit,
    onSaved: () -> Unit,
    viewModel: DhikriViewModel,
    onOpenPage: (Int, Int, Int) -> Unit,
    onOpenSearch: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    val juzs by viewModel.juzs.collectAsStateWithLifecycle()
    val hizbs by viewModel.hizbQuarters.collectAsStateWithLifecycle()
    val sajdahs by viewModel.sajdahs.collectAsStateWithLifecycle()
    val lastRead by viewModel.lastRead.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInput by remember { mutableStateOf("") }
    var surahFilter by rememberSaveable { mutableStateOf("") }

    val tabTitles = listOf("السور", "الأجزاء", "الأحزاب", "السجدات")
    val pageQuery = mushafPageQuery(surahFilter)
    val searchNames = remember(surahs) {
        surahs.associate { it.id to ArabicTextNormalizer.normalizeForSearch(it.nameArabic) }
    }
    val filteredSurahs = remember(surahs, surahFilter) {
        val q = ArabicTextNormalizer.normalizeForSearch(surahFilter).removePrefix("سوره ")
        if (q.isBlank()) surahs
        else surahs.filter {
            searchNames[it.id].orEmpty().contains(q) || it.id == q.toIntOrNull() || it.startPage == pageQuery
        }
    }

    BackHandler(enabled = showJumpDialog) { showJumpDialog = false }

    val ink=tones.surface(Color(0xFF06172B))
    val lr=lastRead
    val page=lr?.pageNumber ?: 1
    val sid=lr?.surahId ?: 1
    val title=surahs.firstOrNull { it.id==sid }?.nameArabic ?: "الفاتحة"
    val resume = { onOpenPage(page,sid,lr?.ayahNumber ?: 1) }
    Scaffold(containerColor=ink,contentColor=tones.ink,topBar={
        Row(Modifier.fillMaxWidth().statusBarsPadding(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            IconButton(onClick=resume) { Icon(Icons.Default.Bookmark,"متابعة القراءة",tint=tones.accent) }
            Text("القرآن الكريم",Modifier.weight(1f),fontFamily=com.dhikri.islamic.ui.theme.CairoTitle,textAlign=TextAlign.Center,fontSize=20.sp)
            IconButton(onClick=onListen) { Icon(Icons.Default.Headphones,"التلاوات",tint=tones.accent) }
        }
    },bottomBar={
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            TextButton(onClick={showJumpDialog=true}) {Text("رقم الصفحة",color=tones.accent)}
            TextButton(onClick=onSaved) {Text("المحفوظ",color=tones.accent)}
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (selectedTab == 0) {
                OutlinedTextField(
                    value = surahFilter,
                    onValueChange = { surahFilter = it },
                    placeholder = { Text("اسم السورة أو رقم الصفحة",fontSize=13.sp,maxLines=1) }, textStyle=androidx.compose.ui.text.TextStyle(fontSize=14.sp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor=tones.ink,unfocusedTextColor=tones.ink,
                        focusedBorderColor=tones.accent,unfocusedBorderColor=Color(0xFF40536B),unfocusedPlaceholderColor=tones.muted(Color.LightGray),focusedPlaceholderColor=tones.muted(Color.LightGray)),
                    leadingIcon = { IconButton(onClick=onOpenSearch) { Icon(Icons.Default.Search,"بحث في الآيات",tint=tones.accent) } },
                    trailingIcon = {
                        if (surahFilter.isNotBlank()) {
                            IconButton(onClick = { surahFilter = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "مسح")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp).heightIn(min=52.dp)
                )
            }
            if(surahFilter.isBlank()) Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp).background(tones.panel,RoundedCornerShape(14.dp)).clickable(onClick=resume).heightIn(min=50.dp).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Default.Bookmark,null,tint=tones.accent,modifier=Modifier.size(19.dp))
                Text("متابعة القراءة",Modifier.padding(horizontal=6.dp),color=tones.accent,fontSize=13.sp)
                Text("سورة $title",Modifier.weight(1f),color=tones.ink,fontSize=13.sp)
                Text("ص $page",Modifier.background(tones.accent.copy(alpha=.13f),RoundedCornerShape(10.dp)).padding(horizontal=8.dp,vertical=3.dp),color=tones.accent,fontSize=12.sp)
            }

            // Sleek Pill Tabs
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabTitles.indices.toList()) { idx ->
                    val active = selectedTab == idx
                    Surface(
                        modifier = Modifier.clickable { selectedTab = idx; surahFilter = "" },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) SoftGold else ink,
                        border = BorderStroke(1.dp, if (active) tones.accent else tones.accent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = tabTitles[idx],
                            color = if (active) EmeraldDark else tones.ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            when (selectedTab) {
                0 -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pageQuery != null) item(key="page-$pageQuery") {
                        Surface(Modifier.fillMaxWidth(), shape=RoundedCornerShape(14.dp),color=tones.panel) {
                            Text("الانتقال إلى صفحة $pageQuery", Modifier.fillMaxWidth()
                                .clickable { onOpenPage(pageQuery,0,0) }.padding(14.dp),color=tones.accent)
                        }
                    }
                    if (filteredSurahs.isEmpty() && pageQuery==null) {
                        item {
                            Text(
                                text = "لا توجد سورة مطابقة لبحثك.",
                                color = tones.muted(Color.LightGray),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        items(filteredSurahs, key = { it.id }) { surah ->
                            Row(Modifier.fillMaxWidth().clickable { onOpenPage(surah.startPage,surah.id,1) }.padding(vertical=7.dp),
                                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                                Box(Modifier.size(42.dp),contentAlignment=Alignment.Center) {
                                    for (angle in listOf(0f,45f)) Box(Modifier.size(32.dp).rotate(angle).border(1.dp,tones.accent.copy(.7f),RoundedCornerShape(6.dp)))
                                    Text("${surah.id}",color=tones.accent,fontSize=12.sp)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(surah.nameArabic,fontFamily=com.dhikri.islamic.ui.theme.HafsFontFamily,fontSize=23.sp)
                                    Text("${surah.revelationType}  •  ${surah.ayahCount} آية",color=tones.muted(Color.LightGray),fontSize=12.sp)
                                }
                                Text("ص ${surah.startPage}",color=tones.accent)
                            }
                            HorizontalDivider(color=tones.ink.copy(.12f))
                        }
                    }
                }
                1 -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(juzs, key = { it.juzNumber }) { juz ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPage(juz.startPage, juz.startSurahId, juz.startAyahNumber) },
                            shape = RoundedCornerShape(16.dp),
                            color = ink, contentColor = tones.ink,
                            border = BorderStroke(0.8.dp, tones.accent.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("الجزء ${juz.juzNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("صفحة ${juz.startPage}", color = tones.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                2 -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(hizbs, key = { "${it.hizbNumber}_${it.quarterInHizb}" }) { q ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPage(q.startPage, q.startSurahId, q.startAyahNumber) },
                            shape = RoundedCornerShape(14.dp),
                            color = ink, contentColor = tones.ink,
                            border = BorderStroke(0.8.dp, tones.accent.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("الحزب ${q.hizbNumber} — الربع ${q.quarterInHizb}", fontWeight = FontWeight.SemiBold)
                                Text("صفحة ${q.startPage}", color = tones.accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                3 -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sajdahs, key = { it.id }) { ayah ->
                        val sName = surahs.firstOrNull { it.id == ayah.surahId }?.nameArabic ?: ""
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPage(ayah.pageNumber, ayah.surahId, ayah.ayahNumber) },
                            shape = RoundedCornerShape(14.dp),
                            color = ink, contentColor = tones.ink,
                            border = BorderStroke(0.8.dp, tones.accent.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("سورة $sName — آية ${ayah.ayahNumber} ۩", fontWeight = FontWeight.Bold)
                                Text("صفحة ${ayah.pageNumber}", color = tones.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("الانتقال إلى صفحة (1 - 604)", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { jumpInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("رقم الصفحة") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val p = jumpInput.toIntOrNull()
                    if (p != null && p in 1..604) {
                        showJumpDialog = false
                        jumpInput = ""
                        onOpenPage(p, 0, 0)
                    }
                }) { Text("انتقال") }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) { Text("إلغاء") }
            }
        )
    }
}


internal fun mushafPageQuery(value:String):Int? =
    value.trim().toIntOrNull()?.takeIf { it in 1..604 }

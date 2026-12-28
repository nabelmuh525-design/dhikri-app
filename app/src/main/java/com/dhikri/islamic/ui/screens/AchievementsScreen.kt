package com.dhikri.islamic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.dhikri.islamic.R
import com.dhikri.islamic.domain.util.ActivityDay
import com.dhikri.islamic.domain.util.ActivityWeek
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.LocalTones
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.delay

private fun Int.asTotal(): String = NumberFormat.getIntegerInstance(Locale("ar")).format(this)

@Composable
internal fun AchievementsScreen(vm: DhikriViewModel, onBack: () -> Unit) {
    val tones = LocalTones.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var dates by remember { mutableStateOf(ActivityWeek.dates()) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                dates = ActivityWeek.dates()
                delay(30_000)
            }
        }
    }
    val week by remember(dates) { vm.activityFor(dates) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var weekly by rememberSaveable { mutableStateOf(false) }
    Scaffold(containerColor = tones.paper,
        topBar = { DhikriCompactTopBar(title = "إنجازاتي", onBack = onBack) }
    ) { inset ->
        if (week.firstOrNull()?.iso != dates.first()) {
            Box(Modifier.fillMaxSize().padding(inset), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tones.accent)
            }
            return@Scaffold
        }
        val activeDays = week.count { it.cards > 0 || it.pages > 0 || it.beads > 0 }
        val period = if (weekly) week else week.take(1)
        val goal = settings.dailyTasbihGoal.coerceAtLeast(1)
        val beads = week.first().beads
        LazyColumn(Modifier.fillMaxSize().padding(inset), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                ReadingBanner(if (tones.dark) R.drawable.valley else R.drawable.dawn,
                    "هدف المسبحة اليومي", "${beads.asTotal()} من ${goal.asTotal()}",
                    if (beads >= goal) "أتممت هدف اليوم" else "بقي ${(goal - beads).asTotal()} للوصول إلى هدفك")
                LinearProgressIndicator(
                    progress = { (beads.toFloat() / goal).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp),
                    color = tones.accent, trackColor = tones.panel
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(selected = !weekly, onClick = { weekly = false }, label = { Text("اليوم") })
                    FilterChip(selected = weekly, onClick = { weekly = true }, label = { Text("آخر ٧ أيام") })
                }
                Surface(color = tones.panel, shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ActivityMetric(Icons.Default.AutoStories, "صفحات تصفّحتها", period.sumOf { it.pages })
                        ActivityMetric(Icons.Default.DoneAll, "بطاقات أذكار أكملتها", period.sumOf { it.cards })
                        ActivityMetric(Icons.Default.TouchApp, "التسبيح والاستغفار", period.sumOf { it.beads })
                    }
                }
            }
            item {
                Text("نشاطك خلال آخر ٧ أيام", fontSize = 19.sp, color = tones.accent, fontWeight = FontWeight.Bold)
                Text("أيام النشاط  •  ${activeDays.asTotal()} من ٧", color = tones.ink, fontSize = 14.sp)
            }
            item { WeekTable(week) }
            item {
                Text("تُحسب صفحة المصحف مرة في اليوم بعد ظهورها ٥ ثوانٍ، وتُحسب بطاقة الذكر عند إتمام كل تكراراتها. يبدأ تسجيل الصفحات والبطاقات والاستغفار من هذا التحديث، ويُعرض سجل التسبيح السابق إن وُجد.",
                    color = tones.ink.copy(alpha = .8f), fontSize = 14.sp, lineHeight = 23.sp)
                Text("سجلّك محفوظ على جهازك فقط.", Modifier.padding(top = 10.dp), color = tones.accent)
            }
        }
    }
}

@Composable
private fun ActivityMetric(icon: ImageVector, label: String, count: Int) {
    val tones = LocalTones.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tones.accent)
        Text(label, Modifier.weight(1f).padding(horizontal = 12.dp), color = tones.ink, fontSize = 16.sp)
        Text(count.asTotal(), color = tones.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WeekTable(week: List<ActivityDay>) {
    val tones = LocalTones.current
    Surface(color = tones.panel, shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, tones.accent.copy(alpha = .3f))) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row {
                listOf("اليوم", "صفحات", "أذكار", "المسبحة").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = tones.accent, fontSize = 14.sp)
                }
            }
            week.forEachIndexed { index, day ->
                HorizontalDivider(Modifier.padding(vertical = 9.dp), color = tones.ink.copy(.12f))
                val date = when (index) {
                    0 -> "اليوم"
                    1 -> "أمس"
                    else -> day.iso.substring(8).toInt().asTotal() + "/" + day.iso.substring(5, 7).toInt().asTotal()
                }
                Row {
                    listOf(date, day.pages.asTotal(), day.cards.asTotal(), day.beads.asTotal()).forEach {
                        Text(it, Modifier.weight(1f), color = if (index == 0) tones.accent else tones.ink,
                            textAlign = TextAlign.Center, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

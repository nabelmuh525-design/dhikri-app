package com.dhikri.islamic.ui.screens

import android.content.Context
import android.content.SharedPreferences
import android.icu.util.Calendar
import android.icu.util.ULocale
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.dhikri.islamic.data.preferences.prayerConfig
import com.dhikri.islamic.domain.util.*
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.*
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import kotlinx.coroutines.delay

internal enum class DailyPage(val label: String) {
    SUNNAH("السنن اليومية"), COMPANIONS("قصص الصحابة"), PILGRIM("الحج والعمرة"),
    WIDGET("ويدجت الصلاة"), FLOATING("الأذكار العائمة"), SHORTCUTS("ترتيب الرئيسية"),
    HISTORY("في مثل هذا اليوم"), TAJWEED("تعلّم التجويد"), RAMADAN("وضع رمضان");
    val route get() = "daily/$name"
}

internal fun Context.dailyPrefs() = getSharedPreferences("daily_tools", Context.MODE_PRIVATE)

@Composable
internal fun ToolCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val tones = LocalTones.current
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = tones.panel,
        contentColor = tones.ink, border = BorderStroke(1.dp, tones.accent.copy(.37f))) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable
internal fun ToolTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = LocalTones.current.accent, fontFamily = CairoTitle, fontSize = 17.sp, lineHeight = 27.sp)
}

@Composable
private fun Source(text: String) {
    Text(text, fontSize = 13.sp, lineHeight = 21.sp, color = LocalTones.current.ink.copy(.76f))
}

@Composable
private fun Body(reading: Reading) {
    Text(reading.text, fontSize = 17.sp, lineHeight = 31.sp)
    Source(reading.source)
}

@Composable
internal fun DailyScreen(page: DailyPage, vm: DhikriViewModel, openPage: (Int) -> Unit, back: () -> Unit) {
    val store = LocalContext.current.dailyPrefs()
    var selection by rememberSaveable { mutableIntStateOf(-1) }
    val detail = selection >= 0
    val leave = { if (detail) selection = -1 else back() }
    BackHandler(enabled = detail) { selection = -1 }
    val tones = LocalTones.current
    val indexState = rememberLazyListState()
    val detailState = key(selection) { rememberLazyListState() }
    Scaffold(containerColor = tones.paper, contentColor = tones.ink,
        topBar = { DhikriCompactTopBar(title = page.label, onBack = leave) }) { padding ->
        val now = if (page in listOf(DailyPage.SUNNAH, DailyPage.HISTORY, DailyPage.RAMADAN)) minuteNow() else 0L
        var tamattu by rememberSaveable { mutableStateOf(false) }
        val date = remember(now) { java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date(now)) }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), state = if (detail) detailState else indexState,
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (page) {
                DailyPage.SUNNAH -> checklist(practices, store, "sunnah", date, "متابعة اليوم", false)
                DailyPage.PILGRIM -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("العمرة", "حجّ التمتّع").forEachIndexed { i, label ->
                                FilterChip(tamattu == (i == 1), { tamattu = i == 1 }, { Text(label) })
                            }
                        }
                        Source("دليل مختصر للمراجعة. للحالات الخاصة اسأل مرشد المناسك واتّبع تعليمات حملتك.")
                    }
                    checklist(if (tamattu) hajj else umrah, store, if (tamattu) "hajj" else "umrah",
                        "v1", "خطوات النسك", true)
                }
                DailyPage.COMPANIONS -> {
                    if (detail) {
                        val story = companions[selection]
                        item { ToolTitle(story.title) }
                        items(story.text.split("\n\n")) { paragraph ->
                            Text(paragraph, fontSize = 19.sp, lineHeight = 36.sp)
                        }
                        item { Source(story.source) }
                        item { OutlinedButton({ selection = -1 }) { Text("العودة إلى القصص") } }
                    } else {
                        item { Source("مواقف من حياة الصحابة رضي الله عنهم، بصياغة مبسّطة مع مصادرها.") }
                        itemsIndexed(companions) { i, story ->
                            ToolCard(Modifier.clickable { selection = i }) {
                                ToolTitle(story.title)
                                Text(story.text.substringBefore(".") + ".")
                                Source("اقرأ القصة  •  " + story.source)
                            }
                        }
                    }
                }
                DailyPage.TAJWEED -> {
                    if (detail) {
                        val lesson = lessons[selection]
                        item {
                            ToolCard {
                                ToolTitle(lesson.name)
                                Text(lesson.hint, lineHeight = 28.sp)
                                Source("${lesson.chapter}  •  الآية ${lesson.verse}")
                                Source(lesson.reference)
                                val verse = verses(vm, lesson.surah).firstOrNull { it.ayahNumber == lesson.verse }
                                if (verse != null) Session(listOf(verse)) else CircularProgressIndicator()
                            }
                        }
                        item { OutlinedButton({ selection = -1 }) { Text("كل الدروس") } }
                    } else {
                        item { Source("رواية حفص عن عاصم • استمع للآية كاملة وركّز على موضع الحكم. يحتاج الصوت إلى الإنترنت.") }
                        itemsIndexed(lessons) { i, lesson ->
                            ToolCard(Modifier.clickable { selection = i }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ToolTitle("${i+1}   ${lesson.name}", Modifier.weight(1f))
                                    Icon(Icons.Default.Headphones, null, tint = tones.accent)
                                }
                                Text(lesson.hint, lineHeight = 26.sp)
                            }
                        }
                        item { Source("للمراجعة • منهج التجويد، جمعية خيركم بجدة، وكتاب بغية المريد من أحكام التجويد. تصحيح التلاوة يكون بالمشافهة مع معلّم.") }
                    }
                }
                DailyPage.HISTORY -> {
                    val cal = Calendar.getInstance(ULocale("ar@calendar=islamic-umalqura")).apply { timeInMillis = now }
                    val month = cal.get(Calendar.MONTH) + 1
                    val day = cal.get(Calendar.DAY_OF_MONTH)
                    val today = events.find { it.month == month && it.day == day }
                    item {
                        ToolCard {
                            ToolTitle("اليوم  •  $day / $month / ${cal.get(Calendar.YEAR)} هـ")
                            if (today == null) Text("لا توجد واقعة مسجّلة لهذا اليوم في المختارات.")
                            else { ToolTitle(today.reading.title); Body(today.reading) }
                            Source("تقويم أم القرى • قد تختلف الرؤية المحليّة")
                        }
                    }
                    item { ToolTitle("محطّات قادمة حسب التقويم الهجري") }
                    items(events.filter { it != today }.sortedBy { ((it.month-month)*31+it.day-day+372)%372 }) { e ->
                        ToolCard {
                            Source(e.date)
                            ToolTitle(e.reading.title)
                            Body(e.reading)
                        }
                    }
                }
                DailyPage.SHORTCUTS -> item { ShortcutOptions(store) }
                DailyPage.FLOATING -> item { FloatingOptions() }
                DailyPage.WIDGET -> item { WidgetOptions(vm) }
                DailyPage.RAMADAN -> item { RamadanOptions(vm, now, openPage) }
            }
        }
    }
}

@Composable
internal fun minuteNow(): Long {
    val owner = LocalLifecycleOwner.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(60000 - now % 60000)
            }
        }
    }
    return now
}

private fun LazyListScope.checklist(entries: List<Reading>, store: SharedPreferences, id: String,
                                     period: String, label: String, resettable: Boolean) {
    // The checklist is small. Keep its state together so recycled rows never lose progress.
    item(key = id + period) {
        var done by remember(id, period) {
            mutableIntStateOf(if (store.getString(id + "_period", null) == period) store.getInt(id, 0) else 0)
        }
        fun save(mask: Int) {
            done = mask
            store.edit().putString(id + "_period", period).putInt(id, mask).apply()
        }
        val count = Integer.bitCount(done)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToolTitle("$label  •  $count من ${entries.size}", Modifier.weight(1f))
                if (resettable && count > 0) {
                    var ask by remember { mutableStateOf(false) }
                    TextButton({ ask = true }) { Text("بدء من جديد") }
                    if (ask) AlertDialog(onDismissRequest = { ask = false }, title = { Text("مسح علامات هذا النسك؟") },
                        confirmButton = { TextButton({ save(0); ask = false }) { Text("مسح") } },
                        dismissButton = { TextButton({ ask = false }) { Text("رجوع") } })
                }
            }
            LinearProgressIndicator(progress = { count.toFloat()/entries.size }, modifier = Modifier.fillMaxWidth(), color = LocalTones.current.accent)
            entries.forEachIndexed { i, row ->
                val bit = 1 shl i
                val checked = done and bit != 0
                ToolCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ToolTitle(if (resettable) "${i+1}. ${row.title}" else row.title, Modifier.weight(1f))
                        Checkbox(checked, { save(done xor bit) }, colors = CheckboxDefaults.colors(checkedColor = LocalTones.current.accent))
                    }
                    Body(row)
                }
            }
        }
    }
}

@Composable
internal fun RamadanTimes(schedule: DailyPrayerSchedule) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("الفجر" to "نهاية السحور", "المغرب" to "الإفطار").forEach { (prayer, title) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, textAlign = TextAlign.Center, color = LocalTones.current.ink)
                ToolTitle(schedule.prayers.first { it.nameArabic == prayer }.formatted12h())
            }
        }
    }
}

@Composable
private fun RamadanOptions(vm: DhikriViewModel, now: Long, openPage: (Int) -> Unit) {
    val settings by vm.settings.collectAsState()
    val schedule = remember(now, settings) {
        PrayerTimesCalculator.computeSchedule(settings.prayerCityName, now, settings.prayerConfig())
    }
    val store = LocalContext.current.dailyPrefs()
    var enabled by remember { mutableStateOf(store.getBoolean("ramadan",false)) }
    var days by remember { mutableIntStateOf(store.getInt("length",30).coerceIn(29,30)) }
    var completed by remember { mutableIntStateOf(store.getInt("completed",0).coerceIn(0,604)) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ToolCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToolTitle("إظهار مواقيت الصيام على الرئيسية", Modifier.weight(1f))
                Switch(enabled, { enabled = it; store.edit().putBoolean("ramadan",it).apply() })
            }
            Text("مواقيت اليوم في ${schedule.city.nameArabic}")
            RamadanTimes(schedule)
            Source("المواقيت محسوبة بحسب إعدادات الصلاة. تحقّق من التقويم الرسمي لبلدك.")
            Source("البقرة 187 • فتاوى ابن باز 11959 و22799")
        }
        ToolCard {
            ToolTitle("ختمة رمضان")
            Source("خطة مستقلة تبدأ من أول المصحف. سجّل الورد بعد قراءته، ويمكنك تغيير عدد الأيام دون فقد الصفحات المنجزة.")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(29,30).forEach { n ->
                    FilterChip(days == n,{ days = n; store.edit().putInt("length",n).apply() }, { Text("$n يومًا") })
                }
            }
            LinearProgressIndicator(progress = { completed / 604f }, modifier = Modifier.fillMaxWidth(), color = LocalTones.current.accent)
            Text("قرأت $completed من 604 صفحات")
            val day = (1..days).firstOrNull { portion(it, days).last > completed }
            fun mark(page:Int) { completed = page; store.edit().putInt("completed", page).apply() }
            if (day != null) {
                val end = portion(day, days).last
                ToolTitle("الورد $day  •  من صفحة ${completed+1} إلى $end")
                Gilded("اقرأ الورد", Modifier.fillMaxWidth()) { openPage(completed+1) }
                OutlinedButton({ mark(end) }, Modifier.fillMaxWidth()) { Text("أتممت القراءة حتى صفحة $end") }
            } else ToolTitle("أتممت الختمة، تقبّل الله منك")
            if (completed > 0) {
                var ask by remember { mutableStateOf(false) }
                TextButton({ ask = true }) { Text("إعادة الخطة") }
                if (ask) AlertDialog(onDismissRequest = { ask = false }, title = { Text("بدء ختمة رمضان من الصفحة الأولى؟") },
                    confirmButton = { TextButton({ mark(0); ask = false }) { Text("بدء") } },
                    dismissButton = { TextButton({ ask = false }) { Text("رجوع") } })
            }
        }
    }
}

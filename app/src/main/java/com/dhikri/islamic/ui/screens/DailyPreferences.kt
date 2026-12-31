package com.dhikri.islamic.ui.screens

import android.app.AlarmManager
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import com.dhikri.islamic.widget.prayerStrip
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dhikri.islamic.data.preferences.prayerConfig
import com.dhikri.islamic.data.update.FloatingDhikr
import com.dhikri.islamic.domain.util.PrayerTimesCalculator
import com.dhikri.islamic.ui.theme.LocalTones
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import com.dhikri.islamic.widget.DhikriPrayerWidgetProvider
import kotlinx.coroutines.launch

@Composable
internal fun ShortcutOptions(store: SharedPreferences) {
    var list by remember { mutableStateOf(Shortcut.decode(store.getString("order",null))) }
    fun save(next: List<Shortcut>) {
        list = next
        store.edit().putString("order",next.joinToString(",") { it.name }).apply()
    }
    ToolCard {
        ToolTitle("بطاقات الشاشة الرئيسية")
        Text("حرّك البطاقة بالسهمين أو أخفها. تبقى القائمة والأدوات متاحة دائمًا. تُحفظ التغييرات فورًا على هاتفك.")
        (list + Shortcut.entries.filterNot { it in list }).forEach { tile ->
            val pos = list.indexOf(tile)
            fun move(delta: Int) = save(list.moveCard(tile, delta))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tile.label, Modifier.weight(1f), fontSize = 14.sp)
                if (pos >= 0) {
                    IconButton({ move(-1) }, enabled = pos > 0) {
                        Icon(Icons.Default.KeyboardArrowUp, "تقديم ${tile.label}")
                    }
                    IconButton({ move(1) }, enabled = pos < list.lastIndex) {
                        Icon(Icons.Default.KeyboardArrowDown, "تأخير ${tile.label}")
                    }
                }
                if (tile != Shortcut.MORE) {
                    IconButton({ save(if (tile in list) list - tile else list + tile) }) {
                        Icon(if (pos >= 0) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            (if (pos >= 0) "إخفاء " else "إظهار ") + tile.label,
                            tint = if (pos >= 0) LocalTones.current.accent else LocalTones.current.ink)
                    }
                } else Spacer(Modifier.size(48.dp))
            }
        }
        OutlinedButton({ save(Shortcut.entries.toList()) }) { Text("استعادة الترتيب الأصلي") }
    }
}

@Composable
internal fun FloatingOptions() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var active by remember { mutableStateOf(FloatingDhikr.enabled(context)) }
    var interval by remember { mutableIntStateOf(FloatingDhikr.interval(context)) }
    var message by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf(false) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allowed = Settings.canDrawOverlays(context)
                if (allowed) message = ""
                if (!allowed && active) {
                    active = false
                    FloatingDhikr.configure(context, false, interval)
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    ToolCard {
        ToolTitle("تذكير صامت أثناء استخدام الهاتف")
        Text("يظهر ذكر قصير من الحافة اليمنى فوق التطبيقات ثم يختفي بعد نحو ٤ ثوانٍ. لا يقرأ الشاشة ولا يستقبل اللمس. لا يظهر عند قفل الهاتف. قد يؤخّر النظام الموعد توفيرًا للبطارية.")
        Text("الأذكار الأربعة من صحيح مسلم 2695. تختار أنت الفترة بين التذكيرات.", fontSize = 14.sp)
        if (!allowed) {
            Text("هذه الميزة اختيارية وتحتاج إلى إذن الظهور فوق التطبيقات. بعد منح الإذن ارجع إلى هنا وشغّل التذكير.")
            Gilded("إعداد إذن الظهور") {
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                runCatching { context.startActivity(intent) }.onFailure {
                    message = "افتح إعدادات الهاتف ثم الوصول الخاص للتطبيقات ثم الظهور فوق التطبيقات."
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("الأذكار العائمة", Modifier.weight(1f))
                Switch(active, { requested ->
                    active = FloatingDhikr.configure(context, requested, interval)
                    allowed = Settings.canDrawOverlays(context)
                    message = ""
                })
            }
            Text("الفترة التقريبية بالدقائق")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FloatingDhikr.intervals.forEach { n ->
                    FilterChip(interval == n, {
                        interval = n
                        active = FloatingDhikr.configure(context, active, n)
                        allowed = Settings.canDrawOverlays(context)
                    }, { Text(n.toString()) })
                }
            }
            OutlinedButton({
                preview = true
                scope.launch {
                    try {
                        message = ""
                        if (!FloatingDhikr.display(context, preview = true)) {
                            allowed = Settings.canDrawOverlays(context)
                            message = if (allowed) "تعذّر العرض الآن. حاول مجددًا بعد لحظات." else "تحقّق من إذن الظهور."
                        }
                    } finally { preview = false }
                }
            }, enabled = !preview) { Text("جرّب الآن") }
        }
        if (message.isNotEmpty()) Text(message)
    }
}

@Composable
internal fun WidgetOptions(vm: DhikriViewModel) {
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    val now = minuteNow()
    val schedule = remember(now, settings) {
        PrayerTimesCalculator.computeSchedule(settings.prayerCityName, now, settings.prayerConfig())
    }
    val manager = AppWidgetManager.getInstance(context)
    var message by remember { mutableStateOf("") }
    fun exactAllowed() = Build.VERSION.SDK_INT < 31 ||
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    var precise by remember { mutableStateOf(exactAllowed()) }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        precise = exactAllowed()
        DhikriPrayerWidgetProvider.refresh(context)
        onPauseOrDispose { }
    }
    ToolCard {
        ToolTitle("معاينة الويدجت")
        val preview = remember(schedule.nextPrayer, schedule.city, precise) { prayerStrip(context, schedule, precise) }
        Box(Modifier.fillMaxWidth().background(Color(0xFF07192D), RoundedCornerShape(18.dp)).padding(6.dp)) {
            AndroidView(factory = { ctx -> preview.apply(ctx, null) },
                modifier = Modifier.fillMaxWidth().height(66.dp),
                update = { view -> preview.reapply(context, view) })
        }
        Text("شريط شفاف بارتفاع صف واحد. يتبع المدينة وطريقة الحساب في ذِكري. اضغط عليه من شاشة الهاتف لفتح التطبيق.")
        if (Build.VERSION.SDK_INT >= 31 && !precise) {
            Text("لإظهار العدّ التنازلي وتبديله عند دخول الصلاة، اسمح بالمنبّهات الدقيقة. يبقى موعد الصلاة ظاهرًا بدون الإذن.")
            OutlinedButton({
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${context.packageName}")))
                }.onFailure { message = "افتح إعدادات الهاتف ثم التطبيقات، واختر وصولاً خاصًا ثم المنبّهات والتذكيرات." }
            }) { Text("إعداد المنبّهات الدقيقة") }
        }
        if (Build.VERSION.SDK_INT >= 26 && manager?.isRequestPinAppWidgetSupported == true) {
            Gilded("إضافة إلى شاشة الهاتف") {
                val provider = ComponentName(context, DhikriPrayerWidgetProvider::class.java)
                if (!runCatching { manager.requestPinAppWidget(provider, null, null) }.getOrDefault(false))
                    message = "تعذّر فتح نافذة الإضافة. استخدم الطريقة اليدوية أدناه."
            }
        }
        if (message.isNotEmpty()) Text(message)
        Text("للإضافة يدويًا، اضغط مطوّلًا على مكان فارغ في شاشة الهاتف، ثم اختر الأدوات وابحث عن ذِكري.")
    }
}

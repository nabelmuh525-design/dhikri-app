package com.dhikri.islamic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.dhikri.islamic.ui.theme.LocalTones
import kotlin.math.roundToInt

internal data class TourStep(val key: String, val title: String, val body: String)

internal fun tourSteps(shortcuts: List<Shortcut>) = buildList {
    add(TourStep("city", "أهلًا بك في ذِكري", "اضغط على اسم المدينة لضبط مواقيت الصلاة، أو تابع الجولة بالمدينة الحالية."))
    shortcuts.forEachIndexed { index, tile ->
        if (index == 6) add(themeStep)
        val hint = when (tile) {
            Shortcut.AUDIO -> "اختر قارئك واستمع إلى السور، أو نزّلها لتستمع إليها دون إنترنت."
            Shortcut.QURAN -> "تابع القراءة من حيث توقفت، واضغط على آية للاستماع إليها أو قراءة تفسيرها."
            Shortcut.ADHKAR -> "اختر أذكار الصباح أو المساء. مع كل ضغطة ينقص العدّاد حتى يكتمل الذكر ويظهر ما يليه."
            else -> null
        }
        if (hint != null) add(TourStep(tile.name, tile.label, hint))
    }
    if (shortcuts.size <= 6) add(themeStep)
    add(TourStep(Shortcut.MORE.name, Shortcut.MORE.label,
        "افتح هذه البطاقة لتجد قصص الأنبياء والحفظ والتكرار والإذاعات الإسلامية وباقي الأدوات."))
}

private val themeStep = TourStep("theme", "الوضع الليلي والنهاري",
    "جرّب تبديل المظهر بلمس القمر أو الشمس. بعد الجولة، اضغط على التاريخ لعرض التقويم الهجري.")

internal fun Modifier.tourAnchor(key: String, anchors: MutableMap<String, Rect>?, scroll: ScrollState): Modifier {
    if (anchors == null) return this
    return onGloballyPositioned {
        anchors[key] = Rect(it.positionInRoot() + Offset(0f, scroll.value.toFloat()), it.size.toSize())
    }
}

internal fun tourScroll(center: Float, height: Int, current: Int, max: Int, cardHeight: Float = 0f): Int {
    if (height <= 0) return current
    val edge = (cardHeight / 2f).coerceIn(0f, height / 2f)
    val safe = maxOf(height * .19f, edge)
    val y = center - current
    if (y in safe..(height - safe)) return current
    val desired = maxOf(height * .22f, edge)
    return (center - if (y < safe) desired else height - desired).roundToInt().coerceIn(0, max)
}

internal enum class TourAction { CITY, THEME, TOOLS, NEXT }
internal fun tourAction(key: String) = when (key) {
    "city" -> TourAction.CITY
    "theme" -> TourAction.THEME
    Shortcut.MORE.name -> TourAction.TOOLS
    else -> TourAction.NEXT
}

@Composable
internal fun HomeTour(shortcuts: List<Shortcut>, anchors: Map<String, Rect>, scroll: ScrollState,
                      onCity: () -> Unit, onTheme: () -> Unit, onFinish: (Boolean) -> Unit) {
    val steps = remember(shortcuts) { tourSteps(shortcuts) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val current = index.coerceIn(steps.indices)
    val step = steps[current]
    val last = current == steps.lastIndex
    val advance = { if (last) onFinish(true) else index = current + 1 }
    val action = tourAction(step.key)
    val onTarget by rememberUpdatedState<() -> Unit> {
        when (action) {
            TourAction.CITY -> onCity()
            TourAction.THEME -> onTheme()
            TourAction.TOOLS -> onFinish(true)
            TourAction.NEXT -> advance()
        }
    }
    BackHandler { if (current > 0) index = current - 1 else onFinish(false) }
    val tones = LocalTones.current
    val gold = Color(0xFFF4CD68)
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()
        .onGloballyPositioned { origin = it.positionInRoot() }) {
        val height = constraints.maxHeight
        val compact = maxWidth < 300.dp * density.fontScale
        val frame = anchors[step.key]?.translate(-origin)
        val outline = with(density) { 4.dp.toPx() }
        LaunchedEffect(frame, height, scroll.maxValue, step.key, outline) {
            if (frame == null) return@LaunchedEffect
            val dest = tourScroll(frame.center.y, height, scroll.value, scroll.maxValue, frame.height + 2 * outline)
            if (dest != scroll.value) scroll.animateScrollTo(dest, tween(220))
        }
        val target = frame?.translate(Offset(0f, -scroll.value.toFloat()))
            ?.inflate(with(density) { 3.dp.toPx() })
        val below = target == null || target.center.y <= height / 2f
        val gap = with(density) { 14.dp.toPx() }
        val free = when {
            target == null -> 0f
            below -> height - target.bottom - gap
            else -> target.top - gap
        }
        val inset = (height - free).coerceIn(0f, height * .68f)
        val margin = with(density) { inset.toDp() }
        Canvas(Modifier.matchParentSize().pointerInput(target, current) {
            detectTapGestures { if (target != null && it in target) onTarget() }
        }) {
            val shape = Path()
            if (target != null) shape.addRoundRect(RoundRect(target, CornerRadius(17.dp.toPx())))
            clipPath(shape, ClipOp.Difference) { drawRect(Color.Black.copy(.62f)) }
            if (target != null) {
                drawPath(shape, gold, style = Stroke(1.6.dp.toPx()))
                val x = target.center.x
                val y = if (below) target.bottom else target.top
                val dy = if (below) gap else -gap
                drawPath(Path().apply {
                    moveTo(x, y + dy * .32f)
                    lineTo(x - 8.dp.toPx(), y + dy)
                    lineTo(x + 8.dp.toPx(), y + dy)
                    close()
                }, gold)
            }
        }
        val visible = target != null && target.bottom > 0 && target.top < height
        var offerExit by remember(step.key) { mutableStateOf(false) }
        LaunchedEffect(visible, step.key) {
            if (!visible) kotlinx.coroutines.delay(500L)
            offerExit = !visible
        }
        if (!visible && offerExit) {
            Button(onClick = { onFinish(false) }, modifier = Modifier.align(Alignment.Center)) { Text("تخطّي الجولة") }
        }
        if (visible) {
            Box(Modifier.fillMaxSize().padding(horizontal = 14.dp)
                .then(if (below) Modifier.padding(top = margin) else Modifier.padding(bottom = margin)),
                contentAlignment = if (below) Alignment.TopCenter else Alignment.BottomCenter) {
                Surface(Modifier.widthIn(max = 480.dp).fillMaxWidth().semantics {
                    liveRegion = LiveRegionMode.Polite
                    paneTitle = step.title
                }, shape = RoundedCornerShape(21.dp),
                    color = (if (tones.dark) Color(0xFF09243F) else Color(0xFFFFFCF6)).copy(.93f),
                    border = BorderStroke(1.dp, tones.accent.copy(.65f))) {
                    key(step.key) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(step.title, Modifier.weight(1f).semantics { heading() },
                                    fontSize = 18.sp, fontWeight = FontWeight.Bold, color = tones.accent)
                                Text("${current + 1} من ${steps.size}", color = tones.ink, fontSize = 13.sp)
                            }
                            Text(step.body, Modifier.padding(vertical = 6.dp), color = tones.ink,
                                fontSize = 15.sp, lineHeight = 24.sp)
                            if (action == TourAction.CITY || action == TourAction.THEME) {
                                TextButton(onClick = onTarget, contentPadding = PaddingValues(2.dp)) {
                                    Text(if (action == TourAction.CITY) "اختيار المدينة" else "تبديل المظهر", color = tones.accent)
                                }
                            }
                            @Composable fun nextButton(modifier: Modifier) {
                                Button(onClick = advance, modifier = modifier, contentPadding = PaddingValues(horizontal = 15.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = gold,
                                        contentColor = Color(0xFF061B32))) {
                                    Text(if (last) "افتح الأدوات" else "التالي", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (compact) nextButton(Modifier.fillMaxWidth())
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (!compact) nextButton(Modifier)
                                if (current > 0) TextButton(onClick = { index = current - 1 },
                                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) {
                                    Text("السابق", color = tones.ink)
                                } else Spacer(Modifier.weight(1f))
                                TextButton(onClick = { onFinish(false) }, contentPadding = PaddingValues(2.dp)) {
                                    Text(if (last) "إنهاء" else "تخطّي", color = tones.ink)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

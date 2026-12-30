package com.dhikri.islamic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.dhikri.islamic.R
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.*

private data class KidsTopic(val title: String, val color: Color, val x: Int, val y: Int, val lessons: List<Pair<String,String>>)

private val topics = listOf(
    KidsTopic("القصص", Color(0xFF52288A), 780, 160, listOf(
        "يونس عليه السلام" to "ابتلع الحوت يونس عليه السلام، فدعا ربّه في الظلمات واعترف بخطئه. فاستجاب الله له ونجّاه من الغم. ماذا تفعل عندما تخطئ؟\n\nسورة الأنبياء، الآيتان ٨٧ و٨٨.",
        "سليمان والنملة" to "سمع سليمان عليه السلام نملة تحذّر النمل ليدخل مساكنه، حتى لا يؤذيه الجيش دون أن يشعر. فتبسّم ودعا الله أن يعينه على شكر نعمه.\n\nسورة النمل، الآيتان ١٨ و١٩."
    )),
    KidsTopic("الصلاة", Color(0xFF006963), 521, 160, listOf(
        "أستعد للصلاة" to "عندما يدخل وقت الصلاة، أتوضأ وألبس ثيابًا طاهرة تستر عورتي، وأختار مكانًا طاهرًا وأستقبل القبلة. أنوي الصلاة بقلبي وأبدأ بتكبيرة الإحرام.",
        "كم ركعة أصلّي؟" to "الفجر ركعتان.\nالظهر أربع ركعات.\nالعصر أربع ركعات.\nالمغرب ثلاث ركعات.\nالعشاء أربع ركعات.\n\nتدرّب على الصلاة مع أحد والديك."
    )),
    KidsTopic("الوضوء", Color(0xFF075886), 780, 436, listOf(
        "١ · أبدأ الوضوء" to "أنوي الوضوء بقلبي وأقول بسم الله. أغسل كفّيّ، ثم أتمضمض وأستنشق الماء برفق وأستنثره. أغسل وجهي كاملًا.",
        "٢ · أُكمل الوضوء" to "أغسل يديّ مع المرفقين، وأبدأ باليمنى ثم اليسرى. أمسح رأسي وأذنيّ، ثم أغسل قدميّ مع الكعبين، اليمنى ثم اليسرى. أتأكد أن الماء وصل بين أصابعي، وأغلق الصنبور."
    )),
    KidsTopic("الأخلاق", Color(0xFF972C56), 521, 436, listOf(
        "الأمانة" to "وجدت ليلى علبة ألوان تحت مقعدها. أعطتها للمعلّمة، فعادت إلى صاحبتها قبل درس الرسم. ماذا تفعل لو وجدت لعبة في ساحة المدرسة؟",
        "الرفق" to "رأى عمر قطّة عطشى في الحر. طلب من أبيه مساعدته ووضعا لها وعاء ماء في الظل. وقفا بعيدًا حتى تشرب بأمان."
    )),
    KidsTopic("الكرتون", Color(0xFF00634F), 780, 705, listOf(
        "جزرة لصديقي" to "فرح الأرنب بجزرتين، وحين رأى صديقه الجائع أعطاه واحدة. صارت الوجبة أحلى معًا!"
    )),
    KidsTopic("الأناشيد", Color(0xFF612A87), 521, 705, listOf(
        "صباح الخير" to "صباحُ الخيرِ يا داري\nصباحُ النورِ يا جاري\nأُحيّي كلَّ مَن ألقى\nوأرعى زهرَ أشجاري",
        "يدٌ بيد" to "يدي في كفِّ صاحبي\nنرتّبُ كلَّ مكتبي\nكتابٌ هنا وقلمٌ هناك\nوأحلى الوقتِ يجمعنا"
    ))
)

@Composable
internal fun KidsScreen(onBack: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val topic = topics.getOrNull(selected)
    val tones = LocalTones.current
    val back: () -> Unit = { if (topic == null) onBack() else selected = -1 }
    BackHandler(enabled = topic != null, onBack = back)
    Scaffold(containerColor = tones.paper, topBar = {
        DhikriCompactTopBar(title = topic?.title ?: "عالم الأطفال", onBack = back)
    }) { inset ->
        val gridScroll = rememberScrollState()
        Column(Modifier.padding(inset).fillMaxSize()
            .verticalScroll(if (topic == null) gridScroll else rememberScrollState())
            .padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (topic == null) {
                val atlas = ImageBitmap.imageResource(R.drawable.kids_atlas)
                topics.chunked(2).forEachIndexed { row, pair ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEachIndexed { col, entry ->
                            Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                                .background(entry.color).clickable(role = Role.Button) { selected = row * 2 + col }
                                .padding(bottom = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (entry.title == "الأناشيد") {
                                    Box(Modifier.fillMaxWidth().aspectRatio(1.27f), contentAlignment = Alignment.Center) {
                                        Image(painterResource(R.drawable.glass_podcast), null, Modifier.fillMaxHeight(.84f).aspectRatio(1f).clip(RoundedCornerShape(38)))
                                    }
                                } else {
                                    Canvas(Modifier.fillMaxWidth().aspectRatio(1.27f)) {
                                        drawImage(atlas, srcOffset = IntOffset(entry.x + 8, entry.y + 6), srcSize = IntSize(226,178),
                                            dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High)
                                        drawRect(Brush.verticalGradient(listOf(Color.Transparent,entry.color), startY = size.height * .85f))
                                    }
                                }
                                Text(entry.title, fontFamily = CairoTitle, color = Color.White, fontSize = 21.sp, lineHeight = 32.sp)
                            }
                        }
                    }
                }
            } else {
                if (topic.title == "الأناشيد") Text("كلمات للإنشاد بصوتك", color = tones.accent)
                topic.lessons.forEach { (title, story) ->
                    Column(Modifier.fillMaxWidth().background(tones.panel, RoundedCornerShape(20.dp)).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(title, fontFamily = CairoTitle, color = tones.accent, fontSize = 21.sp)
                        if (topic.title == "الكرتون") SharingCartoon()
                        Text(story, fontFamily = ReadingFont, color = tones.ink, fontSize = 23.sp, lineHeight = 38.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SharingCartoon() {
    var progress by rememberSaveable { mutableFloatStateOf(0f) }
    var running by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(running) {
        if (running) {
            androidx.compose.animation.core.animate(progress, 1f, animationSpec = androidx.compose.animation.core.tween(
                ((1f-progress)*12000).toInt().coerceAtLeast(1), easing = androidx.compose.animation.core.LinearEasing
            )) { value, _ -> progress = value }
            running = false
        }
    }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.65f).clip(RoundedCornerShape(16.dp))) {
        val w = size.width

        val u = w/330f
        fun spot(x:Float,y:Float) = androidx.compose.ui.geometry.Offset(x*u,y*u)
        fun dot(x:Float,y:Float,r:Float,c:Color) = drawCircle(c,r*u,spot(x,y))
        drawRect(Brush.verticalGradient(listOf(Color(0xFF75D5EF),Color(0xFFFFF1BF))))
        dot(275f,37f,21f,Color(0xFFFFCA52))
        dot(80f,327f,224f,Color(0xFF69B771))
        dot(255f,352f,231f,Color(0xFF459F70))
        val t = progress
        fun step(start:Float, length:Float) = ((t-start)/length).coerceIn(0f,1f)
        fun bunny(x:Float,y:Float,c:Color) {
            dot(x,y+33,28f,c)
            for (d in listOf(-1,1)) {
                drawLine(c,spot(x+d*13,y-15),spot(x+d*19,y-52),18*u,StrokeCap.Round)
                drawLine(Color(0xFFFFACAD),spot(x+d*15,y-26),spot(x+d*19,y-50),7*u,StrokeCap.Round)
            }
            dot(x,y,32f,c)
            for (d in listOf(-1,1)) {
                dot(x+d*12,y-2,4f,Color(0xFF382336))
                dot(x+d*12+1,y-3,1.4f,Color.White)
                dot(x+d*20,y+7,4f,Color(0xFFFFA8A5))
            }
            dot(x,y+6,3.5f,Color(0xFFE67583))
        }
        val enter = step(.08f,.34f)
        val jump = kotlin.math.abs(kotlin.math.sin(enter*3*Math.PI)).toFloat()*18
        val cheer = kotlin.math.abs(kotlin.math.sin(step(.79f,.21f)*2*Math.PI)).toFloat()*14
        bunny(86f,107f-cheer,Color.White)
        bunny(370f-126*enter,107f-jump-cheer,Color(0xFFFDD1A4))
        fun carrot(x:Float,y:Float) {
            for (d in -1..1) drawLine(Color(0xFF26753B),spot(x,y),spot(x+d*7,y-13),5*u,StrokeCap.Round)
            drawPath(Path().apply { moveTo((x-10)*u,y*u);lineTo((x+10)*u,y*u);lineTo(x*u,(y+30)*u);close() },Color(0xFFFF8727))
            dot(x,y,10f,Color(0xFFFF8727))
        }
        val pass = step(.45f,.32f)
        carrot(70f,147f-cheer)
        carrot(105f+132*pass,147f-75*4*pass*(1-pass)-cheer)
    }
    Button(onClick = { if (progress >= 1f) progress = 0f; running = !running }, modifier = Modifier.fillMaxWidth()) {
        Text(when { running -> "إيقاف مؤقت"; progress >= 1f -> "إعادة المشاهدة"; progress > 0 -> "متابعة"; else -> "شاهد القصة" })
    }
}

package com.dhikri.islamic.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.dhikri.islamic.R
import com.dhikri.islamic.ui.theme.SoftGold

internal fun Modifier.illumination(ink: Color = SoftGold) = drawWithContent {
    drawContent()
    val d = 9.dp.toPx()
    val line = Stroke(1.dp.toPx())
    for (x in listOf(d * 1.6f, size.width - d * 1.6f)) {
        for (y in listOf(d * 1.6f, size.height - d * 1.6f)) {
            val c = Offset(x,y)
            for (a in listOf(0f,45f)) rotate(a, c) {
                drawRect(ink, c - Offset(d/2,d/2), androidx.compose.ui.geometry.Size(d,d), style = line)
            }
            drawCircle(ink, d * .17f, c)
        }
    }
}

@Composable
internal fun NightPanel(label: String, caption: String) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    val panelShape = RoundedCornerShape(22.dp)
    Box(Modifier.fillMaxWidth().border(1.dp,tones.accent,panelShape)
        .then(Modifier.graphicsLayer { this.shape = panelShape; clip = true }).illumination()) {
        Image(painterResource(tones.scene),null, Modifier.matchParentSize(),contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(
            tones.surface(Color(0x33021429)), tones.surface(Color(0xF0021429))))).padding(horizontal=26.dp,vertical=20.dp)) {
            Text(label, color=tones.accent, fontWeight=FontWeight.Bold, fontSize=22.sp)
            Text(caption, color=tones.ink, fontSize=14.sp)
        }
    }
}

@Composable
internal fun ReadingDial(progress: Float, label: String, detail: String) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment=Alignment.Center) {
        Canvas(Modifier.size(176.dp)) {
            drawCircle(Brush.radialGradient(listOf(tones.surface(Color(0xFF12335B)),tones.surface(Color(0xFF031326)))))
            drawCircle(tones.accent.copy(alpha=.3f), style=Stroke(3.dp.toPx()))
            drawArc(tones.accent,-90f,360f * progress.coerceIn(0f,1f),false,style=Stroke(4.dp.toPx(),cap=StrokeCap.Round))
            repeat(60) { i -> rotate(i*6f) {
                drawLine(tones.accent.copy(alpha=if (i%5==0) 1f else .5f),Offset(center.x,7.dp.toPx()),
                    Offset(center.x, if(i%5==0) 16.dp.toPx() else 11.dp.toPx()),1.dp.toPx())
            } }
        }
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Text(label,color=tones.accent,fontSize=28.sp,fontWeight=FontWeight.Bold)
            Text(detail,color=tones.ink,fontSize=14.sp)
        }
    }
}

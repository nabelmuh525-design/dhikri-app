package com.dhikri.islamic.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.dhikri.islamic.R
import com.dhikri.islamic.ui.theme.SoftGold
import kotlin.math.*

internal val Midnight = Color(0xFF021326)
internal val Gilt = Brush.verticalGradient(listOf(Color(0xFFFFEFB4),Color(0xFFF8CE5D),Color(0xFFE7A324)))
internal val MasjidArch = GenericShape { size,_ ->
    val w=size.width
    val h=size.height
    moveTo(0f,h)
    lineTo(0f,h*.33f)
    cubicTo(0f,h*.14f,w*.34f,h*.12f,w*.5f,0f)
    cubicTo(w*.66f,h*.12f,w,h*.14f,w,h*.33f)
    lineTo(w,h)
    close()
}

@Composable
internal fun Artwork(id:Int,modifier:Modifier=Modifier) {
    Image(painterResource(id),null,modifier,contentScale=ContentScale.Crop)
}

@Composable
internal fun Gilded(label:String,modifier:Modifier=Modifier,action:()->Unit) {
    Box(modifier.heightIn(min=48.dp).clip(CircleShape).background(Gilt)
        .border(1.dp,Color(0xFFFFEDA3),CircleShape).clickable(onClick=action)
        .padding(horizontal=16.dp,vertical=9.dp),contentAlignment=Alignment.Center) {
        Text(label,color=Midnight,fontSize=17.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
    }
}

@Composable
internal fun Rosette() {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Row(Modifier.fillMaxWidth().padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(tones.accent,Color.Transparent))))
        Text("  ۞  ",color=tones.accent,fontSize=16.sp)
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent,tones.accent))))
    }
}

@Composable
internal fun ArchScene(id:Int,title:String,button:String,action:()->Unit) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(tones.paper)
        .border(1.dp,tones.accent.copy(.8f),RoundedCornerShape(26.dp)).clickable(onClick=action)) {
        Column(Modifier.fillMaxWidth().padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(236.dp).clip(MasjidArch).border(1.dp,tones.accent,MasjidArch)) {
                Artwork(id,Modifier.matchParentSize())
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(tones.paper,tones.paper.copy(.65f),Color.Transparent,Color.Transparent,tones.paper.copy(.65f)))))
                Text(title,Modifier.align(Alignment.TopCenter).padding(top=47.dp),textAlign=TextAlign.Center,color=tones.ink,fontWeight=FontWeight.Bold,fontSize=24.sp)
            }
            Spacer(Modifier.height(8.dp))
            Gilded(button,Modifier.fillMaxWidth(.8f),action)
        }
    }
}

@Composable
internal fun Medallion(progress:Float,label:String,detail:String) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Box(Modifier.fillMaxWidth().padding(vertical=9.dp),contentAlignment=Alignment.Center) {
        Canvas(Modifier.size(255.dp)) {
            val radius=size.minDimension*.39f
            repeat(24) { i -> rotate(i*15f) {
                val petal=Path().apply {
                    moveTo(center.x-radius*.15f,center.y-radius*.97f)
                    lineTo(center.x-radius*.10f,center.y-radius*1.16f)
                    lineTo(center.x,center.y-radius*1.27f)
                    lineTo(center.x+radius*.10f,center.y-radius*1.16f)
                    lineTo(center.x+radius*.15f,center.y-radius*.97f)
                }
                drawPath(petal,tones.accent.copy(.33f),style=Stroke(1.dp.toPx()))
            } }
            drawCircle(Brush.radialGradient(listOf(tones.surface(Color(0xFF102948)),tones.paper)),radius)
            drawCircle(tones.accent.copy(.62f),radius,style=Stroke(2.dp.toPx()))
            val sweep=360f*progress.coerceIn(0f,1f)
            for (width in listOf(16,9,5)) drawArc(tones.accent.copy(if(width==5)1f else .18f),-90f,sweep,false,
                Offset(center.x-radius,center.y-radius),androidx.compose.ui.geometry.Size(radius*2,radius*2),style=Stroke(width.dp.toPx(),cap=StrokeCap.Round))
            val a=Math.toRadians((sweep-90).toDouble())
            drawCircle(Color(0xFFFFF3B8),4.dp.toPx(),center+Offset(cos(a).toFloat()*radius,sin(a).toFloat()*radius))
        }
        Column(Modifier.width(166.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Text(label,color=Color(0xFFFFEBC4),fontSize=39.sp,fontWeight=FontWeight.Bold)
            Rosette()
            Text(detail,color=tones.ink,fontSize=15.sp)
        }
    }
}

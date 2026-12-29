package com.dhikri.islamic.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp

// The crown, glass and filigree share the same measured outline at every screen density.
internal fun Modifier.royalGlass(dark: Boolean, crown: Boolean = false) = drawWithCache {
    val w = size.width
    val h = size.height
    val x = w / 2
    val top = if (crown) 9.dp.toPx() else 2.dp.toPx()
    val r = minOf(15.dp.toPx(), w / 6, h / 4)
    val edge = 1.dp.toPx()
    val bottom = h - edge
    val shoulder = minOf(w * .25f, 28.dp.toPx())
    val shape = Path().apply {
        moveTo(edge + r, top)
        if (crown) {
            lineTo(x - shoulder, top)
            cubicTo(x - shoulder * .38f, top, x - shoulder * .14f, top * .55f, x, edge)
            cubicTo(x + shoulder * .14f, top * .55f, x + shoulder * .38f, top, x + shoulder, top)
        }
        lineTo(w - edge - r, top)
        quadraticTo(w-edge, top, w-edge, top+r)
        lineTo(w-edge, bottom-r)
        quadraticTo(w-edge, bottom, w-edge-r, bottom)
        lineTo(edge+r, bottom)
        quadraticTo(edge, bottom, edge, bottom-r)
        lineTo(edge, top+r)
        quadraticTo(edge, top, edge+r, top)
        close()
    }
    val panel = Brush.verticalGradient(if (dark) listOf(Color(0xE31B395C),Color(0xC9081C38),Color(0xED06172C))
        else listOf(Color(0xF7FFFBF2),Color(0xDCEEF7FF),Color(0xF2FFF8E8)))
    val gold = if (dark) Color(0xFFFFD174) else Color(0xFFA06615)
    val rim = Brush.linearGradient(listOf(gold,if (dark) Color(0xFFFFEFB0) else Color(0xFFE4AE4B), gold))
    val detail = Stroke(.86.dp.toPx(), cap = StrokeCap.Round)
    val u = minOf(1.dp.toPx(),h/52f,w/82f)
    val ornament = Path().apply {
        moveTo(4*u, 21*u)
        cubicTo(4*u, 9*u, 16*u, 16*u, 13*u, 8*u)
        cubicTo(11*u, 3*u, 3*u, 11*u, 8*u, 13*u)
        cubicTo(16*u, 16*u, 9*u, 4*u, 21*u, 4*u)
        moveTo(5*u, 13*u)
        quadraticTo(5*u, 5*u, 13*u, 5*u)
        moveTo(13*u, 13*u)
        lineTo(16*u, 15*u)
        lineTo(17*u, 17*u)
        lineTo(15*u, 16*u)
        close()
    }
    onDrawBehind {
        drawPath(shape,panel)
        drawPath(shape,rim,style=Stroke(1.2.dp.toPx()))
        for (sx in listOf(1f,-1f)) for (sy in listOf(1f,-1f)) {
            scale(sx,sy,Offset(x,(top+bottom)/2)) {
                translate(edge,top) { drawPath(ornament,gold,style=detail) }
            }
        }
    }
}

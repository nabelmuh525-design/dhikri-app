package com.dhikri.islamic.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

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
    val rim = Brush.linearGradient(listOf(gold, if (dark) Color(0xFFFFEFB0) else Color(0xFFE4AE4B), gold))
    onDrawBehind {
        drawPath(shape,panel)
        drawPath(shape,rim,style=Stroke(1.2.dp.toPx()))
    }
}

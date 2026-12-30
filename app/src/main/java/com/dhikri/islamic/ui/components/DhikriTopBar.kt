package com.dhikri.islamic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.SoftGold

@Composable
fun DhikriCompactTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val tones = com.dhikri.islamic.ui.theme.LocalTones.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tones.surface(Color(0xFF020D1D)),
                        tones.surface(Color(0xFF0A213D))
                    )
                )
            )
            .statusBarsPadding()
    ) {
        Layout(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
            content = {
                Box {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع", tint = tones.accent)
                        }
                    }
                }
                Column(
                    Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        title, Modifier.fillMaxWidth().semantics { heading() }, fontFamily = com.dhikri.islamic.ui.theme.CairoTitle,
                        color = tones.accent, fontSize = 23.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            subtitle, Modifier.fillMaxWidth(), color = tones.ink.copy(alpha = .92f),
                            fontSize = 14.sp, textAlign = TextAlign.Center,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                CompositionLocalProvider(LocalContentColor provides tones.accent) {
                    Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            }
        ) { children, constraints ->
            val width = constraints.maxWidth
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val back = children[0].measure(loose)
            val tools = children[2].measure(loose.copy(maxWidth = width - back.width))
            // Reserve the larger side on both edges, regardless of the layout direction.
            val available = width - 2 * maxOf(back.width, tools.width)
            val stacked = available < 132.dp.roundToPx() && (back.width + tools.width > 0)
            val buttonsHeight = maxOf(back.height, tools.height)
            val labels = children[1].measure(loose.copy(
                maxWidth = if (stacked) width else available,
                maxHeight = if (stacked) loose.maxHeight - buttonsHeight else loose.maxHeight
            ))
            val height = maxOf(constraints.minHeight,
                if (stacked) buttonsHeight + labels.height else maxOf(buttonsHeight, labels.height))
            layout(width, height) {
                val rail = if (stacked) buttonsHeight else height
                back.placeRelative(0, (rail - back.height) / 2)
                tools.placeRelative(width - tools.width, (rail - tools.height) / 2)
                labels.placeRelative((width - labels.width) / 2,
                    if (stacked) buttonsHeight else (height - labels.height) / 2)
            }
        }
        com.dhikri.islamic.ui.screens.Rosette()
    }
}

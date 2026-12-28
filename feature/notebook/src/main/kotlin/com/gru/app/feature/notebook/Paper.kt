package com.gru.app.feature.notebook

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.gru.app.core.model.PageTemplate
import kotlin.math.ceil

private val SPACING = 32.dp
private val DOT = 1.2.dp

/** Where the red line down the side of lined paper is; writing starts to the right of it. */
internal val RED_LINE = 20.dp
private const val MARGIN_STRENGTH = 0.5f
private const val DOT_STRENGTH = 0.7f

/**
 * The distance between rulings. It grows with the text, so that a line of writing always fits between two, and is a
 * whole number of pixels, as a line of writing is, so that the two do not drift apart down a long page.
 */
@Composable
internal fun ruling(): Dp = with(LocalDensity.current) { ceil((SPACING * fontScale.coerceAtLeast(1f)).toPx()).toDp() }

/** Draws the ruling of the page behind what is on it. Put inside what scrolls, so that it moves with the writing. */
@Composable
internal fun Modifier.paper(template: PageTemplate): Modifier {
    val step = ruling()
    val line = MaterialTheme.colorScheme.outlineVariant
    val dot = MaterialTheme.colorScheme.outline.copy(alpha = DOT_STRENGTH)
    val margin = MaterialTheme.colorScheme.primary.copy(alpha = MARGIN_STRENGTH)
    return drawBehind {
        val gap = step.toPx()
        when (template) {
            PageTemplate.BLANK -> {
            }

            PageTemplate.LINED -> {
                across(gap, line)
                drawLine(margin, Offset(RED_LINE.toPx(), 0f), Offset(RED_LINE.toPx(), size.height))
            }

            PageTemplate.DOTTED -> {
                dots(gap, dot)
            }

            PageTemplate.GRID -> {
                across(gap, line)
                down(gap, line)
            }
        }
    }
}

private fun DrawScope.across(
    gap: Float,
    colour: Color,
) {
    var y = gap
    while (y <= size.height) {
        drawLine(colour, Offset(0f, y), Offset(size.width, y))
        y += gap
    }
}

private fun DrawScope.down(
    gap: Float,
    colour: Color,
) {
    var x = gap
    while (x < size.width) {
        drawLine(colour, Offset(x, 0f), Offset(x, size.height))
        x += gap
    }
}

private fun DrawScope.dots(
    gap: Float,
    colour: Color,
) {
    var y = gap
    while (y <= size.height) {
        var x = gap
        while (x < size.width) {
            drawCircle(colour, DOT.toPx(), Offset(x, y))
            x += gap
        }
        y += gap
    }
}

/** Makes a part of the page a whole number of rulings tall, so that the next one starts on a line too. */
@Composable
internal fun Modifier.onTheLines(): Modifier {
    val step = ruling()
    return layout { measurable, constraints ->
        val placed = measurable.measure(constraints)
        val gap = step.roundToPx()
        val height = (placed.height + gap - 1) / gap * gap
        layout(placed.width, height) { placed.place(0, 0) }
    }
}

/** Typing straight onto the paper: no box, and every line of writing sits on a ruled one. */
@Suppress("DEPRECATION")
@Composable
internal fun PaperText(
    value: String,
    onValue: (String) -> Unit,
    hint: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
) {
    val step = ruling()
    // Given as a multiple of the font's size: a height in sp would miss the lines where large text is scaled unevenly.
    val height = with(LocalDensity.current) { (step.toPx() / style.fontSize.toPx()).em }
    val written =
        style.copy(
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = height,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
    // The same kind of field as the app's others. The newer kind keeps its own copy of the words,
    // and keeping that in step with what is saved lost letters typed quickly.
    BasicTextField(
        value,
        onValue,
        // Two rulings at least: room for a finger.
        modifier.fillMaxWidth().heightIn(min = step * 2),
        textStyle = written,
        singleLine = singleLine,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { field ->
            // A title rests on the line below it; other writing starts at the top.
            Box(contentAlignment = if (singleLine) Alignment.BottomStart else Alignment.TopStart) {
                if (value.isEmpty()) Text(hint, style = written.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
                field()
            }
        },
    )
}

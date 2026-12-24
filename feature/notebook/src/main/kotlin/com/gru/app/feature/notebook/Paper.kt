package com.gru.app.feature.notebook

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.PageTemplate

private val SPACING = 32.dp

/** Draws the ruling of the page behind what is on it. */
@Composable
internal fun Modifier.paper(template: PageTemplate): Modifier {
    if (template == PageTemplate.BLANK) return this
    val colour = MaterialTheme.colorScheme.outlineVariant
    return drawBehind {
        val step = SPACING.toPx()
        var y = step
        while (y < size.height) {
            drawLine(colour, Offset(0f, y), Offset(size.width, y))
            y += step
        }
        if (template == PageTemplate.GRID) {
            var x = step
            while (x < size.width) {
                drawLine(colour, Offset(x, 0f), Offset(x, size.height))
                x += step
            }
        }
    }
}

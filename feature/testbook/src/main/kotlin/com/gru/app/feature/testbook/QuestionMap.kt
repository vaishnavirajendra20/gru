package com.gru.app.feature.testbook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.gru.app.ui.common.Space

private val MARK = 48.dp

/**
 * How far through the test the student is, and every question to go to: filled once answered, ringed where the student
 * is. Going to one is the same as stepping there with Previous and Next.
 */
@Composable
internal fun QuestionMap(
    answered: List<Boolean>,
    at: Int,
    onGo: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
        LinearProgressIndicator({ answered.count { it }.toFloat() / answered.size.coerceAtLeast(1) }, Modifier.fillMaxWidth())
        // One line that slides, so that a long test does not push the question off the screen.
        val scroll = rememberScrollState()
        val stride = with(LocalDensity.current) { (MARK + Space.small).roundToPx() }
        LaunchedEffect(at) { scroll.animateScrollTo((at - 1).coerceAtLeast(0) * stride) }
        Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(Space.small)) {
            answered.forEachIndexed { index, done ->
                val said =
                    stringResource(if (done) R.string.test_map_answered else R.string.test_map_blank, index + 1)
                Surface(
                    onClick = { onGo(index) },
                    modifier =
                        Modifier.clearAndSetSemantics {
                            contentDescription = said
                            selected = index == at
                            onClick {
                                onGo(index)
                                true
                            }
                        },
                    shape = MaterialTheme.shapes.small,
                    color = if (done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    border =
                        BorderStroke(
                            if (index == at) 3.dp else 1.dp,
                            if (index == at) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                ) {
                    Box(Modifier.sizeIn(minWidth = MARK, minHeight = MARK), contentAlignment = Alignment.Center) {
                        // A tick as well as the fill, for anyone who cannot tell the fills apart.
                        Text(if (done) "${index + 1} ✓" else "${index + 1}", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

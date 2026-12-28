package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gru.app.ui.common.GruCard
import com.gru.app.ui.common.Space

/** One entry on these screens: a topic, a goal, a mistake. */
@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    GruCard(
        Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Space.medium), verticalArrangement = Arrangement.spacedBy(Space.small), content = content)
    }
}

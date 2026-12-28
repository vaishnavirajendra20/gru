package com.gru.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.modelmanager.CloudAccess

/** While a cloud model is switched on, every screen says so: answers, tests and diagrams may all use it. */
@Composable
fun WithCloudNotice(
    cloud: CloudAccess,
    content: @Composable () -> Unit,
) {
    val state by cloud.state.collectAsStateWithLifecycle()
    Column {
        val provider = state.provider?.takeIf { state.enabled }
        if (provider != null) {
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiaryContainer) {
                Text(
                    stringResource(
                        if (state.problem == null) R.string.cloud_on else R.string.cloud_failed,
                        provider.label,
                    ),
                    Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        // The notice already sits under the status bar.
        Box(
            Modifier.weight(1f).then(if (provider != null) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier),
        ) { content() }
    }
}

package com.gru.app.ui.hello

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.window.core.layout.WindowSizeClass
import com.gru.app.R
import com.gru.app.di.GreetingKey

@Composable
fun HelloScreen(
    onOpenModels: () -> Unit,
    onAsk: () -> Unit,
    onOpenLibrary: () -> Unit,
    viewModel: HelloViewModel = hiltViewModel(),
) {
    val windowClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val windowLabel =
        when {
            windowClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> {
                R.string.window_class_expanded
            }

            windowClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> {
                R.string.window_class_medium
            }

            else -> {
                R.string.window_class_compact
            }
        }
    val title =
        when (viewModel.greetingKey) {
            GreetingKey.HELLO -> R.string.hello_title
        }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = stringResource(title), style = MaterialTheme.typography.displayMedium)
            Text(text = stringResource(R.string.hello_subtitle), style = MaterialTheme.typography.bodyLarge)
            Text(text = stringResource(windowLabel), style = MaterialTheme.typography.labelLarge)
            Button(onClick = onOpenLibrary) { Text(stringResource(R.string.open_library)) }
            Button(onClick = onOpenModels) { Text(stringResource(R.string.open_models)) }
            Button(onClick = onAsk) { Text(stringResource(R.string.open_ask)) }
        }
    }
}

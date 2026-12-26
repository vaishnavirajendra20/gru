package com.gru.app.navigation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gru.app.R
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.device.isHot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DeviceStrainViewModel
    @Inject
    constructor(
        device: DeviceMonitor,
    ) : ViewModel() {
        val hot =
            device.thermalStatus
                .map(::isHot)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)
    }

/** Says why answers are shorter and indexing waits, on whatever screen the student is (plan T11.5.3). */
@Composable
internal fun HotNotice(viewModel: DeviceStrainViewModel = hiltViewModel()) {
    val hot by viewModel.hot.collectAsStateWithLifecycle()
    if (hot) HotBanner()
}

@Composable
internal fun HotBanner() {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(
            stringResource(R.string.device_hot),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

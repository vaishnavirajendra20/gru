package com.gru.app.ui.common

import android.os.SystemClock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

/** Long enough that the two taps of a double tap are not taken for a tap and then its confirmation. */
private const val AT_LEAST_MILLIS = 500

/** A button for what cannot be undone: the first tap asks, a second one does it. */
@Composable
fun SureButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSure: () -> Unit,
) {
    var askedAt by remember(label) { mutableLongStateOf(0L) }
    TextButton(
        onClick = {
            val now = SystemClock.elapsedRealtime()
            if (askedAt == 0L) {
                askedAt = now
            } else if (now - askedAt >= AT_LEAST_MILLIS) {
                askedAt = 0L
                onSure()
            }
        },
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { Text(if (askedAt == 0L) label else stringResource(R.string.sure_again, label)) }
}

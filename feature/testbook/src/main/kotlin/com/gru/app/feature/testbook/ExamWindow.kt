package com.gru.app.feature.testbook

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gru.app.core.model.IntegrityEvent

private tailrec fun Context.activity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }

/**
 * While a watched attempt is open (T7.7.4): the system is told to keep this window out of screenshots and recordings,
 * and leaving the app or splitting the screen is noted. Android cannot tell the app about another device, a printed
 * book or a second person, so none of this proves that no help was had.
 */
@Composable
fun ExamWindow(
    watched: Boolean,
    onNoticed: (IntegrityEvent) -> Unit,
) {
    if (!watched) return
    val activity = LocalContext.current.activity() ?: return
    val owner = LocalLifecycleOwner.current
    DisposableEffect(activity, owner) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val observer =
            LifecycleEventObserver { _, event ->
                // Turning the device also stops the screen for a moment; that is not leaving.
                if (event == Lifecycle.Event.ON_STOP && !activity.isChangingConfigurations) onNoticed(IntegrityEvent.LEFT_APP)
            }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration) { if (activity.isInMultiWindowMode) onNoticed(IntegrityEvent.SPLIT_SCREEN) }
}

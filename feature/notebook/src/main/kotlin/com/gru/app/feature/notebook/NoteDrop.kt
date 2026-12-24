package com.gru.app.feature.notebook

import android.content.ClipData
import android.content.ClipDescription
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import com.gru.app.core.model.NoteDrag
import com.gru.app.core.model.SourceLink

/** Takes words dragged here, from the reader or from another app. */
@Composable
internal fun Modifier.takesWords(onDrop: (String, SourceLink?) -> Unit): Modifier {
    val drop by rememberUpdatedState(onDrop)
    val target =
        remember {
            object : DragAndDropTarget {
                override fun onDrop(event: DragAndDropEvent): Boolean {
                    val (words, link) = dropped(event.toAndroidDragEvent().clipData) ?: return false
                    drop(words, link)
                    return true
                }
            }
        }
    return dragAndDropTarget({ ClipDescription.MIMETYPE_TEXT_PLAIN in it.mimeTypes() }, target)
}

/** The words in [clip] and where they are from, if it says; null when there are no words. */
internal fun dropped(clip: ClipData): Pair<String, SourceLink?>? {
    val words =
        clip
            .takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.text
            ?.toString()
    if (words.isNullOrBlank()) return null
    val extras = clip.description.extras
    val link = extras?.getString(NoteDrag.DOCUMENT)?.let { SourceLink(it, extras.getInt(NoteDrag.PAGE)) }
    return words to link
}

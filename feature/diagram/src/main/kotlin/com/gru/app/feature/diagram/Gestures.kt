package com.gru.app.feature.diagram

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import com.gru.app.core.diagram.Box
import com.gru.app.core.model.Point

/**
 * A tap picks a box; a drag that starts on a box moves it, and elsewhere moves the diagram; two fingers zoom.
 * [unit] is how many pixels a diagram unit takes. [onDrag] ends with true when the finger lifts.
 */
internal suspend fun PointerInputScope.gestures(
    boxAt: (Offset) -> Box?,
    unit: () -> Float,
    onPick: (String?) -> Unit,
    onDrag: (String, Point, Boolean) -> Unit,
    onView: (Offset, Float) -> Unit,
) {
    awaitEachGesture {
        val hit = boxAt(awaitFirstDown().position)
        var moving = false
        var zooming = false
        var travelled = Offset.Zero
        var held = hit?.center?.let { Offset(it.x, it.y) }
        do {
            val event = awaitPointerEvent()
            val fingers = event.changes.count { it.pressed }
            travelled += event.calculatePan()
            moving = moving || fingers > 1 || travelled.getDistance() > viewConfiguration.touchSlop
            // A second finger turns the gesture into moving and zooming the whole diagram; a box stays where it got to.
            zooming = zooming || fingers > 1
            // The last finger lifting is an event too, with nothing left to move.
            if (moving && fingers > 0) {
                val box = held
                if (!zooming && box != null) {
                    val to = box + event.calculatePan() / unit()
                    held = to
                    onDrag(hit!!.node.id, Point(to.x, to.y), false)
                } else {
                    onView(event.calculatePan(), event.calculateZoom())
                }
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
        val box = held
        if (!moving) {
            onPick(hit?.node?.id)
        } else if (box != null && hit != null) {
            onDrag(hit.node.id, Point(box.x, box.y), true)
        }
    }
}

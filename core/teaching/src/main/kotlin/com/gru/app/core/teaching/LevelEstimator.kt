package com.gru.app.core.teaching

import com.gru.app.core.model.Depth

private const val CLEAR_LEAN = 2

/**
 * The level to explain at (plan T5.3.3): what the student chose, otherwise what their "simpler" and "deeper" requests
 * show. [lean] counts deeper requests less simpler ones. Nothing about who the student is goes into it.
 */
fun estimatedLevel(
    chosen: Depth?,
    lean: Int,
): Depth =
    chosen ?: when {
        lean <= -CLEAR_LEAN -> Depth.BEGINNER
        lean >= CLEAR_LEAN -> Depth.ADVANCED
        else -> Depth.INTERMEDIATE
    }

/** The level one step simpler or deeper than [from]; exam and revision are not on that line and count as the middle. */
fun stepped(
    from: Depth,
    deeper: Boolean,
): Depth =
    when (from) {
        Depth.BEGINNER -> if (deeper) Depth.INTERMEDIATE else Depth.BEGINNER
        Depth.ADVANCED -> if (deeper) Depth.ADVANCED else Depth.INTERMEDIATE
        else -> if (deeper) Depth.ADVANCED else Depth.BEGINNER
    }

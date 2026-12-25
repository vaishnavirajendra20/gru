package com.gru.app.core.handwriting

import com.gru.app.core.model.InkSheet

/** Every stroke of each line that [chosen] touches, so that a stroke or two is enough to pick a line. */
fun wholeLines(
    sheet: InkSheet,
    chosen: Set<Int>,
): Set<Int> =
    layout(sheet)
        .segments
        .filter { segment -> segment.strokes.any { it in chosen } }
        .flatMapTo(mutableSetOf()) { it.strokes }
        .ifEmpty { chosen }

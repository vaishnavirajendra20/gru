package com.gru.app.ui.common

import androidx.compose.ui.graphics.Color

/** Deep cloth colours, all dark enough for the cream lettering. */
val COVERS =
    listOf(
        Color(0xFF8A3B12),
        Color(0xFF1F5C57),
        Color(0xFF2C4570),
        Color(0xFF6B3358),
        Color(0xFF4F5B22),
        Color(0xFF5A4030),
    )
val LETTERING = Color(0xFFFFF4E6)

/** The same notebook always has the same colour; it is worked out, not stored. */
fun coverOf(id: String): Color = COVERS[id.hashCode().mod(COVERS.size)]

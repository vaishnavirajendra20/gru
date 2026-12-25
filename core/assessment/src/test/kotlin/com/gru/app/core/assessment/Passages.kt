package com.gru.app.core.assessment

import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.Level
import com.gru.app.core.model.SearchHit

internal const val INERTIA =
    "Inertia is the tendency of a body to resist any change in its state of rest or of uniform motion. " +
        "Mass is a measure of the inertia of a body. " +
        "A body with a larger mass needs a larger force to change its velocity."
internal const val ACIDS =
    "An acid is a proton donor and a base is a proton acceptor. " +
        "A strong acid ionises completely in water, whereas a weak acid ionises only partly."
internal const val FORCE =
    "The formula F = m * a gives the resultant force on a body. Here F is the force in newtons, m is the mass in " +
        "kilograms and a is the acceleration in metres per second squared."

internal fun hit(
    text: String,
    page: Int = 1,
) = SearchHit("Book", DocumentChunk("doc", page, page, null, text), "", 0.0)

internal fun slot(
    text: String,
    seed: Int = 0,
    others: List<String> = listOf(INERTIA, ACIDS),
) = Slot(hit(text), others.map { hit(it) }, Level.RECALL, seed)

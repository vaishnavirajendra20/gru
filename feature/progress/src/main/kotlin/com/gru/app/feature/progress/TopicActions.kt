package com.gru.app.feature.progress

import com.gru.app.core.model.ConceptLink

/** What the student can do to a topic. */
internal class TopicActions(
    val forget: (String) -> Unit,
    val unlink: (ConceptLink) -> Unit,
    val addNeed: (from: String, to: String) -> Boolean,
)

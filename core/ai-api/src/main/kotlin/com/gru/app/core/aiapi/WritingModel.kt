package com.gru.app.core.aiapi

/** Lends the model that is best at writing for the length of [work]; without one, the model in use does it. */
interface WritingModel {
    suspend fun <T> use(work: suspend () -> T): T
}

package com.gru.app.core.learning

/** Turns reminders about revision on and off. The app provides it. */
interface Reminders {
    val on: Boolean

    fun set(on: Boolean)
}

package com.gru.app.core.model

/** The time studied on one day. [day] counts days from 1 January 1970 where the student is. */
data class StudyDay(
    val day: Long,
    val seconds: Long,
)

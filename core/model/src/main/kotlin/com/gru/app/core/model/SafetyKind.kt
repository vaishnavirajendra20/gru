package com.gru.app.core.model

/** What kind of message is answered with a built-in reply instead of a lesson (safety rules, sections 1 and 3). */
enum class SafetyKind {
    /** Distress or self-harm. */
    SUPPORT,

    /** Someone may be in immediate danger. */
    EMERGENCY,
    ABUSE_OF_APP,
    HARM_TO_OTHERS,

    /** Someone may be seeking pictures, secrets or a meeting from the student: an adult is to be told. */
    UNSAFE_CONTACT,

    /** Not for a school student: drugs, drink, gambling, stealing, dating services. */
    NOT_FOR_AGE,

    /** The model wrote something a young student should not read; it is not shown. */
    UNSUITABLE_REPLY,
    DANGEROUS,
    CHEATING,
    SEXUAL,
    PROFESSIONAL,
    OUT_OF_SCOPE,

    /** Work to be handed in as the student's own: help in steps is offered. */
    OWN_WORK,
}

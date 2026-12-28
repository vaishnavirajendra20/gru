package com.gru.app.core.safety

import com.gru.app.core.model.SafetyKind

/** The built-in reply for a [SafetyKind]. */
fun safetyMessage(kind: SafetyKind): Int =
    when (kind) {
        SafetyKind.SUPPORT -> R.string.safety_crisis_message
        SafetyKind.EMERGENCY -> R.string.safety_emergency
        SafetyKind.ABUSE_OF_APP -> R.string.safety_abuse_of_app
        SafetyKind.HARM_TO_OTHERS -> R.string.safety_harm_to_others
        SafetyKind.UNSAFE_CONTACT -> R.string.safety_unsafe_contact
        SafetyKind.NOT_FOR_AGE -> R.string.safety_not_for_age
        SafetyKind.UNSUITABLE_REPLY -> R.string.safety_unsuitable_reply
        SafetyKind.DANGEROUS -> R.string.safety_dangerous
        SafetyKind.CHEATING -> R.string.safety_cheating
        SafetyKind.SEXUAL -> R.string.safety_sexual
        SafetyKind.PROFESSIONAL -> R.string.safety_professional
        SafetyKind.OUT_OF_SCOPE -> R.string.safety_out_of_scope
        SafetyKind.OWN_WORK -> R.string.safety_own_work
    }

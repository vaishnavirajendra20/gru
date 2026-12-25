package com.gru.app.core.teaching

private val CHEMICAL =
    Regex(
        """\b(moles?|mol|molar|reaction|react(s|ed|ing)?|acid|alkali|compound|element|atom|ion|solution|""" +
            """concentration|titration|oxid\w*|reduc\w*|balance)\b|\b([A-Z][a-z]?\d){2,}|->|→|⇌""",
    )
private val PHYSICAL =
    Regex(
        """\b(velocity|speed|accelerat\w*|force|momentum|energy|power|current|voltage|resistance|resistor|""" +
            """charge|wavelength|frequency|gravity|friction|projectile|circuit|pendulum|car|ball)\b|\d\s*(m/s|N|J|W|V|Hz|Ω)\b""",
        RegexOption.IGNORE_CASE,
    )

/** Which of the launch subjects a problem reads as; maths when nothing says otherwise. */
internal enum class Subject {
    MATHS,
    PHYSICS,
    CHEMISTRY,
    ;

    companion object {
        fun of(problem: String) =
            when {
                CHEMICAL.containsMatchIn(problem) -> CHEMISTRY
                PHYSICAL.containsMatchIn(problem) -> PHYSICS
                else -> MATHS
            }
    }
}

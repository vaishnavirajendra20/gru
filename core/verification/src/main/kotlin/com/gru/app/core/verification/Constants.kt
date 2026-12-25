package com.gru.app.core.verification

private const val NIST = "NIST, 2022 CODATA recommended values (physics.nist.gov/cuu/Constants), read 2026-12-25"

/** A physical constant; [exact] ones are fixed by definition. */
data class Constant(
    val symbol: String,
    val name: String,
    val value: Double,
    val unit: String,
    val exact: Boolean,
) {
    val source = NIST
}

object Constants {
    val all =
        listOf(
            Constant("c", "speed of light in vacuum", 299_792_458.0, "m/s", true),
            Constant("h", "Planck constant", 6.62607015e-34, "J s", true),
            Constant("e", "elementary charge", 1.602176634e-19, "C", true),
            Constant("k_B", "Boltzmann constant", 1.380649e-23, "J/K", true),
            Constant("N_A", "Avogadro constant", 6.02214076e23, "mol^-1", true),
            Constant("R", "molar gas constant", 8.314462618, "J/(mol K)", true),
            Constant("G", "gravitational constant", 6.67430e-11, "m^3 kg^-1 s^-2", false),
            Constant("g", "standard gravity", 9.80665, "m/s^2", true),
            Constant("ε0", "vacuum permittivity", 8.8541878188e-12, "F/m", false),
            Constant("m_e", "electron mass", 9.1093837139e-31, "kg", false),
            Constant("m_p", "proton mass", 1.67262192595e-27, "kg", false),
            Constant("m_n", "neutron mass", 1.67492750056e-27, "kg", false),
            Constant("F", "Faraday constant", 96_485.33212, "C/mol", true),
            Constant("σ", "Stefan-Boltzmann constant", 5.670374419e-8, "W m^-2 K^-4", true),
        )

    fun named(text: String): Constant? = all.firstOrNull { it.symbol == text || it.name.equals(text.trim(), ignoreCase = true) }
}

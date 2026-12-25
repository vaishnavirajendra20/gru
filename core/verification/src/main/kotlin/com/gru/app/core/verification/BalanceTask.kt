package com.gru.app.core.verification

import com.gru.app.core.model.ErrorType

/** A reaction to balance: each line is held against the atoms and charge on both sides. */
internal class BalanceTask(
    private val wanted: List<Species>,
) : Task {
    override var complete = false
        private set

    override fun judge(line: String): Judged {
        val species = reaction(line) ?: return Judged.Skip
        val same = species.map { it.key to it.product }.toSet() == wanted.map { it.key to it.product }.toSet()
        val uneven = uneven(species)
        return when {
            !same -> {
                Judged.Bad(ErrorType.BALANCING, "The substances are not the ones in the reaction; only the numbers in front may change.")
            }

            uneven.isNotEmpty() -> {
                Judged.Bad(ErrorType.BALANCING, "The two sides do not hold the same ${uneven.joinToString(" and ")}.")
            }

            else -> {
                val smallest = balance(species)
                complete = smallest == null || species.map { it.coefficient } == smallest
                Judged.Fine(complete)
            }
        }
    }
}

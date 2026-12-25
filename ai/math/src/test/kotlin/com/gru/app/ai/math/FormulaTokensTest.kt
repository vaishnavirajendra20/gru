package com.gru.app.ai.math

import org.junit.Assert.assertEquals
import org.junit.Test

class FormulaTokensTest {
    @Test
    fun tokensBecomeLatexWithoutSpecialsOrSpacing() {
        // "Ġ" is how the tokenizer writes a space.
        val tokens = FormulaTokens(listOf("<pad>", "<s>", "</s>", "<unk>", "<mask>", "v", "Ġ=", "Ġ\\!", "Ġu", "Ï", "Ģ"))
        assertEquals("v = u", tokens.latex(listOf(1, 5, 6, 7, 8, 2, 99)))
        // Two byte characters join into one letter: π is the bytes CF 80.
        assertEquals("π", tokens.latex(listOf(9, 10)))
    }
}

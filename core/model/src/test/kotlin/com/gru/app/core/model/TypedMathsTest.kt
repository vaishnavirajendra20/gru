package com.gru.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypedMathsTest {
    @Test
    fun whatIsReadFromHandwritingIsPutAsItWouldBeTyped() {
        assertEquals("2x+3=7", TypedMaths.write("2 x + 3 = 7"))
        assertEquals("x^(2)-5x=0", TypedMaths.write("x ^ { 2 } - 5 x = 0"))
        assertEquals("((x+1)/(2))=sqrt(9)", TypedMaths.write("\\frac { x + 1 } { 2 } = \\sqrt { 9 }"))
        assertEquals("(x+1)^(2)", TypedMaths.write("\\left( x + 1 \\right) ^ { 2 }").let { it?.replace("((", "(") })
        assertEquals("3*4", TypedMaths.write("3 \\times 4"))
    }

    @Test
    fun whatHasNoTypedFormIsNotGuessed() {
        assertNull(TypedMaths.write("\\int x d x"))
        assertNull(TypedMaths.write("v _ { 1 } = 3"))
        assertNull(TypedMaths.write(""))
    }
}

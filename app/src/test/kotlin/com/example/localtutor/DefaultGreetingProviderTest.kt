package com.example.localtutor

import com.example.localtutor.di.DefaultGreetingProvider
import com.example.localtutor.di.GreetingKey
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultGreetingProviderTest {
    @Test
    fun greetsWithHello() {
        assertEquals(GreetingKey.HELLO, DefaultGreetingProvider().greetingKey())
    }
}

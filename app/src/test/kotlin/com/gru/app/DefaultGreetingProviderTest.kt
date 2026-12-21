package com.gru.app

import com.gru.app.di.DefaultGreetingProvider
import com.gru.app.di.GreetingKey
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultGreetingProviderTest {
    @Test
    fun greetsWithHello() {
        assertEquals(GreetingKey.HELLO, DefaultGreetingProvider().greetingKey())
    }
}

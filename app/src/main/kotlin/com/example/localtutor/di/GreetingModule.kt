package com.example.localtutor.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

/** Placeholder dependency that proves Hilt is wired end to end. Replaced by real bindings in Stage 2. */
interface GreetingProvider {
    fun greetingKey(): GreetingKey
}

enum class GreetingKey { HELLO }

class DefaultGreetingProvider
    @Inject
    constructor() : GreetingProvider {
        override fun greetingKey(): GreetingKey = GreetingKey.HELLO
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class GreetingModule {
    @Binds
    abstract fun bindGreetingProvider(impl: DefaultGreetingProvider): GreetingProvider
}

package com.gru.app.ui.hello

import androidx.lifecycle.ViewModel
import com.gru.app.di.GreetingKey
import com.gru.app.di.GreetingProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class HelloViewModel
    @Inject
    constructor(
        private val greetingProvider: GreetingProvider,
    ) : ViewModel() {
        val greetingKey: GreetingKey get() = greetingProvider.greetingKey()
    }

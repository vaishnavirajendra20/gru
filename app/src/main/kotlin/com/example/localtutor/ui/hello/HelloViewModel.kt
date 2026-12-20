package com.example.localtutor.ui.hello

import androidx.lifecycle.ViewModel
import com.example.localtutor.di.GreetingKey
import com.example.localtutor.di.GreetingProvider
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

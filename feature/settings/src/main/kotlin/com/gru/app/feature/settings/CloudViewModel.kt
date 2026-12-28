package com.gru.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.modelmanager.CloudAccess
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What is being typed. The key is held here only, never in saved screen state. */
data class CloudForm(
    val provider: CloudProvider = CloudProvider.ANTHROPIC,
    val key: String = "",
    val models: List<String> = emptyList(),
    val model: String = "",
    val agreed: Boolean = false,
    val busy: Boolean = false,
    val error: AppError? = null,
) {
    val canList get() = !busy && key.isNotBlank()

    val canConnect get() = canList && model.isNotBlank() && agreed
}

@HiltViewModel
class CloudViewModel
    @Inject
    constructor(
        private val access: CloudAccess,
    ) : ViewModel() {
        val state = access.state

        private val mutable = MutableStateFlow(CloudForm())
        val form: StateFlow<CloudForm> = mutable.asStateFlow()

        fun choose(provider: CloudProvider) = mutable.update { CloudForm(provider = provider, agreed = false) }

        fun typeKey(key: String) = mutable.update { it.copy(key = key, models = emptyList(), model = "", error = null) }

        fun chooseModel(model: String) = mutable.update { it.copy(model = model, error = null) }

        fun agree(agreed: Boolean) = mutable.update { it.copy(agreed = agreed) }

        /** Listing the models sends the key and nothing else. */
        fun listModels() {
            val asked = mutable.value
            if (!asked.canList) return
            mutable.update { it.copy(busy = true, error = null) }
            viewModelScope.launch {
                val result = access.models(asked.provider, asked.key)
                mutable.update {
                    // Changed while waiting: the answer is for something else.
                    if (it.provider != asked.provider || it.key != asked.key) {
                        it.copy(busy = false)
                    } else {
                        when (result) {
                            is AppResult.Ok -> it.copy(busy = false, models = result.value, model = result.value.firstOrNull().orEmpty())
                            is AppResult.Err -> it.copy(busy = false, error = result.error)
                        }
                    }
                }
            }
        }

        fun connect() {
            val asked = mutable.value
            if (!asked.canConnect) return
            mutable.update { it.copy(busy = true, error = null) }
            viewModelScope.launch {
                val result = access.connect(asked.provider, asked.key, asked.model)
                mutable.update {
                    when (result) {
                        is AppResult.Ok -> CloudForm()
                        is AppResult.Err -> it.copy(busy = false, error = result.error)
                    }
                }
            }
        }

        fun setEnabled(enabled: Boolean) = access.setEnabled(enabled)

        fun remove() = access.remove()
    }

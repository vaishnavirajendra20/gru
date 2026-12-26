package com.gru.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.backup.BackupProblem
import com.gru.app.core.backup.BackupRecord
import com.gru.app.core.backup.BackupService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Where a backup or a restore has got to. */
sealed interface BackupState {
    data object Idle : BackupState

    data object Working : BackupState

    data class Saved(
        val record: BackupRecord,
    ) : BackupState

    /** Checked and ready; it takes over when the app starts again. */
    data class Ready(
        val record: BackupRecord,
    ) : BackupState

    data class Failed(
        val message: Int,
    ) : BackupState
}

@HiltViewModel
class BackupViewModel
    @Inject
    constructor(
        private val service: BackupService,
        @ApplicationContext private val context: Context,
    ) : ViewModel() {
        private val mutable = MutableStateFlow<BackupState>(BackupState.Idle)
        val state: StateFlow<BackupState> = mutable.asStateFlow()

        fun save(
            to: Uri,
            passphrase: String,
        ) = work(R.string.backup_failed_save) {
            val out = context.contentResolver.openOutputStream(to, "wt") ?: throw IOException("cannot open")
            out.use { BackupState.Saved(service.export(it, passphrase)) }
        }

        fun restore(
            from: Uri,
            passphrase: String,
        ) = work(R.string.backup_failed_read) {
            val input = context.contentResolver.openInputStream(from) ?: throw IOException("cannot open")
            input.use { BackupState.Ready(service.prepare(it, passphrase)) }
        }

        private fun work(
            otherwise: Int,
            action: () -> BackupState,
        ) {
            if (mutable.value == BackupState.Working) return
            mutable.value = BackupState.Working
            viewModelScope.launch {
                mutable.value =
                    withContext(Dispatchers.IO) {
                        try {
                            action()
                        } catch (problem: BackupProblem) {
                            BackupState.Failed(message(problem.reason))
                        } catch (ignored: IOException) {
                            BackupState.Failed(otherwise)
                        } catch (ignored: SecurityException) {
                            BackupState.Failed(otherwise)
                        }
                    }
            }
        }

        private fun message(reason: BackupProblem.Reason) =
            when (reason) {
                BackupProblem.Reason.NOT_A_BACKUP -> R.string.backup_not_one
                BackupProblem.Reason.NEEDS_PASSPHRASE -> R.string.backup_needs_passphrase
                BackupProblem.Reason.DAMAGED_OR_WRONG_PASSPHRASE -> R.string.backup_damaged
                BackupProblem.Reason.NEWER_APP -> R.string.backup_newer
            }
    }

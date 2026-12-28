package com.gru.app

import android.content.Context
import androidx.core.content.edit
import com.gru.app.core.model.OpenedNotebooks
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val KEPT = 8
private const val IDS = "ids"

/** Kept in the app's private preferences: only ids, which mean nothing once a notebook is removed. */
@Singleton
class OpenedNotebookStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : OpenedNotebooks {
        private val kept = context.getSharedPreferences("opened_notebooks", Context.MODE_PRIVATE)

        override fun ids(): List<String> = kept.getString(IDS, null)?.split(',').orEmpty()

        override fun opened(id: String) {
            val ids = (listOf(id) + ids().filter { it != id }).take(KEPT)
            kept.edit { putString(IDS, ids.joinToString(",")) }
        }
    }

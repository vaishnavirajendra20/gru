package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gru.app.core.learning.MistakeHistory
import com.gru.app.core.learning.MistakeStatus
import com.gru.app.core.model.MistakeKind

/** Only what keeps happening; a single slip stays in the Testbook. */
internal fun LazyListScope.mistakes(all: List<MistakeHistory>) {
    if (all.isEmpty()) return
    item { Section(R.string.progress_mistakes) }
    items(all, key = { "mistake-" + it.concept.id + it.kind }) { mistake ->
        Column(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.progress_mistake, stringResource(kind(mistake.kind)), mistake.concept.name),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(pluralStringResource(R.plurals.progress_times, mistake.times, mistake.times))
            if (mistake.status == MistakeStatus.BACK) Text(stringResource(R.string.progress_mistake_back))
        }
    }
}

private fun kind(kind: MistakeKind) =
    when (kind) {
        MistakeKind.MISSING -> R.string.progress_kind_missing
        MistakeKind.WRONG_CLAIM -> R.string.progress_kind_claim
        MistakeKind.CONTRADICTION -> R.string.progress_kind_contradiction
        MistakeKind.CALCULATION -> R.string.progress_kind_calculation
        MistakeKind.UNITS -> R.string.progress_kind_units
        MistakeKind.REASONING -> R.string.progress_kind_reasoning
        MistakeKind.TERMINOLOGY -> R.string.progress_kind_terms
        MistakeKind.NOT_ANSWERED -> R.string.progress_kind_blank
    }

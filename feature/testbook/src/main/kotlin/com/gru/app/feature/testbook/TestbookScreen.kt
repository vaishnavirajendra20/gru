package com.gru.app.feature.testbook

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.MistakeKind
import com.gru.app.core.model.TestAttempt
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.SureButton
import com.gru.app.ui.common.readableWidth
import java.text.DateFormat
import java.util.Date

/** Plan Part 7.9: the saved tests, and everything from choosing one to reading its marking. */
@Composable
fun TestbookScreen(
    onBack: (() -> Unit)?,
    viewModel: TestbookViewModel = hiltViewModel(),
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val toShelf = { viewModel.go(Place.Shelf) }
    BackHandler(book.place != Place.Shelf, toShelf)
    when (val place = book.place) {
        Place.Shelf -> {
            Shelf(book, onBack, viewModel)
        }

        Place.Setup -> {
            Column(Modifier.fillMaxSize()) {
                book.notice?.let { Note(it) }
                TestSetupScreen(toShelf, viewModel::make)
            }
        }

        is Place.Making -> {
            Waiting(stringResource(R.string.test_making, place.done, place.of), toShelf)
        }

        is Place.Marking -> {
            Waiting(stringResource(R.string.test_marking, place.done + 1, place.of), toShelf)
        }

        is Place.Taking -> {
            Taking(place.testId, viewModel, toShelf)
        }

        is Place.Result -> {
            val entry = book.entries.firstOrNull { it.test.id == place.testId }
            val attempt = entry?.attempts?.firstOrNull { it.id == place.attemptId }
            if (entry != null && attempt != null) ResultScreen(entry.test, attempt, toShelf)
        }
    }
}

@Composable
private fun Taking(
    testId: String,
    book: TestbookViewModel,
    onLeave: () -> Unit,
    taking: TakeTestViewModel = hiltViewModel(),
) {
    val session by taking.session.collectAsStateWithLifecycle()
    val left by taking.millisLeft.collectAsStateWithLifecycle()
    // Until it is opened, what is held may be the attempt submitted last time.
    var ready by remember(testId) { mutableStateOf(false) }
    LaunchedEffect(testId) {
        taking.open(testId)
        ready = true
    }
    if (!ready) return
    val current = session?.takeIf { it.paper.id == testId } ?: return
    // Marking starts once, when the attempt is submitted.
    LaunchedEffect(current.submitted) { if (current.submitted) book.mark(testId, current.attempt.id) }
    if (!current.submitted) TakeTestScreen(current, left, taking, onLeave)
}

@Composable
private fun Waiting(
    words: String,
    onStop: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().padding(Space.large).readableWidth(),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            CircularProgressIndicator()
            Text(words)
            TextButton(onClick = onStop) { Text(stringResource(R.string.test_stop)) }
        }
    }
}

@Composable
private fun Note(notice: Notice) {
    val words =
        when (notice) {
            Notice.NOTHING_TO_ASK -> R.string.test_nothing_to_ask
            Notice.BACKUP_SAVED -> R.string.test_backup_saved
            Notice.BACKUP_LOADED -> R.string.test_backup_loaded
            Notice.BACKUP_FAILED -> R.string.test_backup_failed
            Notice.NOTHING_TO_PRACTISE -> R.string.test_nothing_to_practise
        }
    Text(stringResource(words), Modifier.safeDrawingPadding().padding(16.dp), color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Shelf(
    book: Testbook,
    onBack: (() -> Unit)?,
    viewModel: TestbookViewModel,
) {
    val save =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let(viewModel::export)
        }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::restore) }
    val kinds = stringArrayResource(R.array.test_mistakes)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.safeDrawingPadding().padding(horizontal = Space.medium).readableWidth(),
            contentPadding = PaddingValues(bottom = Space.large),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
                    ScreenHeader(stringResource(R.string.testbook_title), stringResource(R.string.test_back), onBack)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                        Button(onClick = { viewModel.go(Place.Setup) }) { Text(stringResource(R.string.test_setup_title)) }
                        OutlinedButton(onClick = viewModel::practise) { Text(stringResource(R.string.test_practise)) }
                    }
                    FlowRow {
                        TextButton(onClick = { save.launch("gru-testbook.json") }, enabled = book.entries.isNotEmpty()) {
                            Text(stringResource(R.string.test_backup))
                        }
                        TextButton(onClick = { load.launch(arrayOf("application/json")) }) {
                            Text(stringResource(R.string.test_restore))
                        }
                    }
                    book.notice?.let { Note(it) }
                    Mistakes(book, kinds, viewModel::filter)
                    if (book.shown.isEmpty()) Text(stringResource(R.string.test_none_saved))
                }
            }
            items(book.shown, key = { it.test.id }) { entry ->
                Saved(entry, viewModel)
            }
        }
    }
}

@Composable
private fun Mistakes(
    book: Testbook,
    kinds: Array<String>,
    onPick: (MistakeKind?) -> Unit,
) {
    val present = MistakeKind.entries.filter { kind -> book.entries.any { kind in it.mistakes } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        present.forEach { kind ->
            FilterChip(book.filter == kind, { onPick(kind.takeIf { it != book.filter }) }, { Text(kinds[kind.ordinal]) })
        }
    }
}

@Composable
private fun Saved(
    entry: Entry,
    viewModel: TestbookViewModel,
) {
    val id = entry.test.id
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(Space.medium), verticalArrangement = Arrangement.spacedBy(Space.small)) {
            Text(entry.test.title, style = MaterialTheme.typography.titleLarge)
            About(entry)
            entry.marked.forEach { attempt ->
                // Marking that was stopped part way is finished before the result is shown.
                Past(attempt) {
                    if (attempt.evaluations.size < entry.test.questions.size) {
                        viewModel.mark(id, attempt.id)
                    } else {
                        viewModel.go(Place.Result(id, attempt.id))
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                Button(onClick = { viewModel.go(Place.Taking(id)) }) { Text(stringResource(R.string.test_take)) }
                TextButton(onClick = { viewModel.another(entry) }) { Text(stringResource(R.string.test_another)) }
                SureButton(stringResource(R.string.test_delete)) { viewModel.delete(id) }
            }
        }
    }
}

/** How big the test is, how it is taken, and where the student is with it. */
@Composable
private fun About(entry: Entry) {
    val config = entry.test.config
    val modes = stringArrayResource(R.array.test_modes)
    val minutes = config.minutes?.let { stringResource(R.string.test_timed, it) }
    Text(
        listOfNotNull(modes[config.mode.ordinal], minutes).joinToString(" · "),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.tertiary,
    )
    Text(stringResource(R.string.test_saved_count, entry.test.questions.size, entry.marked.size))
    // The latest marked attempt, as a bar; an attempt that could not be marked has none.
    entry.marked
        .filter { it.outOf > 0 }
        .maxByOrNull { it.submittedAt ?: 0L }
        ?.let { LinearProgressIndicator({ it.marks.toFloat() / it.outOf }, Modifier.fillMaxWidth()) }
    if (entry.attempts.any { it.submittedAt == null }) {
        Text(stringResource(R.string.test_unfinished), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Past(
    attempt: TestAttempt,
    onOpen: () -> Unit,
) {
    TextButton(onClick = onOpen) {
        val result =
            if (attempt.outOf > 0) {
                stringResource(R.string.test_attempt, attempt.marks, attempt.outOf)
            } else {
                stringResource(R.string.test_attempt_unmarked)
            }
        val day = attempt.submittedAt?.let { DateFormat.getDateInstance().format(Date(it)) }
        Text(listOfNotNull(result, day).joinToString(" · "))
    }
}

package com.gru.prototype

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** THROWAWAY prototype (Part 1.2). Fake data, fake AI. Validates layout and interaction only. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { PrototypeApp() } }
    }
}

private enum class Dest(val label: String, val short: String) {
    Home("Home", "H"),
    Library("Library", "L"),
    Notebook("Notebook", "N"),
    Tutor("AI Tutor", "T"),
    Testbook("Testbook", "B"),
    Progress("Progress", "P"),
    Settings("Settings", "S"),
}

private data class Para(val page: Int, val text: String)

private data class Msg(
    val fromAi: Boolean,
    val text: String,
    val cites: List<Int> = emptyList(),
    val label: String = "",
    val hint: Int = 0,
)

private val book =
    listOf(
        Para(3, "Newton's second law links the net force on an object to how quickly its velocity changes. A larger net force produces a larger acceleration, and a heavier object accelerates less for the same force."),
        Para(3, "In symbols the law is written F = m a, where F is the net force in newtons, m is the mass in kilograms and a is the acceleration in metres per second squared."),
        Para(4, "When several forces act together, add them as vectors first. Only the resulting net force appears in the equation, so forces that cancel have no effect on the motion."),
        Para(4, "Example: a 2.0 kg trolley is pulled with a net force of 6.0 N. Its acceleration is 3.0 m/s squared in the direction of the net force."),
        Para(5, "Weight is the gravitational force on an object. Near the Earth's surface it equals m g, with g close to 9.8 m/s squared. Mass does not change from place to place, but weight does."),
        Para(6, "Friction acts against the relative motion of two surfaces. It can be static, which prevents sliding, or kinetic, which acts while the surfaces slide."),
    )

private val actions = listOf("Explain", "Expand", "Shorten", "Ask AI", "Test", "Visualize")

private fun fakeAnswer(action: String, para: Para): Msg =
    when (action) {
        "Ask AI" -> Msg(true, "Let's work it out together. What is the net force on the object in this passage?", listOf(para.page), "Explanation", 1)
        "Test" -> Msg(true, "Question 1 (easy): A 4.0 kg cart has a net force of 12 N. What is its acceleration?", listOf(para.page), "Generated test")
        "Visualize" -> Msg(true, "[Diagram placeholder] Force -> Acceleration <- Mass, with nodes linked to page ${para.page}.", listOf(para.page), "Diagram")
        "Expand" -> Msg(true, "Added detail: acceleration is the rate of change of velocity, so a constant net force gives a constant acceleration.", listOf(para.page), "Explanation (AI added)")
        "Shorten" -> Msg(true, "Net force = mass x acceleration.", listOf(para.page), "Summary")
        else -> Msg(true, "This passage says the push you apply, minus any opposing push, decides how fast the speed changes. Think of pushing an empty trolley versus a full one.", listOf(para.page), "Explanation")
    }

@Composable
private fun PrototypeApp() {
    var dest by remember { mutableStateOf(Dest.Library) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        val wide = maxWidth >= 840.dp
        if (compact) {
            val bar = listOf(Dest.Home, Dest.Library, Dest.Tutor, Dest.Progress)
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        bar.forEach { d ->
                            NavigationBarItem(selected = dest == d, onClick = { dest = d }, icon = { Text(d.short) }, label = { Text(d.label) })
                        }
                        NavigationBarItem(selected = false, onClick = { dest = Dest.Settings }, icon = { Text("...") }, label = { Text("More") })
                    }
                },
            ) { pad -> Box(Modifier.padding(pad)) { Content(dest, compact = true, wide = false) } }
        } else {
            Row(Modifier.fillMaxSize()) {
                NavigationRail {
                    Dest.entries.forEach { d ->
                        NavigationRailItem(selected = dest == d, onClick = { dest = d }, icon = { Text(d.short) }, label = { Text(d.label) })
                    }
                }
                Content(dest, compact = false, wide = wide)
            }
        }
    }
}

@Composable
private fun Content(dest: Dest, compact: Boolean, wide: Boolean) {
    if (dest == Dest.Library) {
        ReaderWithTutor(compact = compact, wide = wide)
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("${dest.label} (prototype placeholder)", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun ReaderWithTutor(compact: Boolean, wide: Boolean) {
    var selected by remember { mutableIntStateOf(-1) }
    var tutorOpen by remember { mutableStateOf(wide) }
    val messages = remember { mutableStateListOf(Msg(true, "Hi! Select text in the book, then choose an action. I show where each answer comes from.", label = "Tutor")) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val reader: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Physics: Forces and motion  (p. 3-6)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { tutorOpen = !tutorOpen }) { Text(if (tutorOpen) "Hide tutor" else "Tutor") }
            }
            HorizontalDivider()
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                itemsIndexed(book) { i, p ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        if (selected == i) {
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                actions.forEach { a ->
                                    AssistChip(
                                        onClick = {
                                            messages.add(Msg(false, "$a: \"${p.text.take(40)}...\""))
                                            messages.add(fakeAnswer(a, p))
                                            tutorOpen = true
                                        },
                                        label = { Text(a) },
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = { selected = if (selected == i) -1 else i },
                            color = if (selected == i) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = if (selected == i) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        ) {
                            Column(Modifier.padding(8.dp)) {
                                Text(p.text, style = MaterialTheme.typography.bodyLarge)
                                Text("page ${p.page}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    val tutor: @Composable (Modifier) -> Unit = { m ->
        TutorPanel(
            modifier = m,
            messages = messages,
            onCite = { page -> scope.launch { listState.animateScrollToItem(book.indexOfFirst { it.page == page }.coerceAtLeast(0)) } },
            onClose = { tutorOpen = false },
        )
    }

    when {
        wide -> Row(Modifier.fillMaxSize()) {
            reader(Modifier.weight(if (tutorOpen) 0.6f else 1f))
            if (tutorOpen) {
                VerticalDivider()
                tutor(Modifier.weight(0.4f))
            }
        }
        compact -> Box(Modifier.fillMaxSize()) {
            reader(Modifier.fillMaxSize())
            if (tutorOpen) {
                Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.5f), tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    tutor(Modifier.fillMaxSize())
                }
            }
        }
        else -> Box(Modifier.fillMaxSize()) {
            reader(Modifier.fillMaxSize())
            if (tutorOpen) {
                Surface(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.45f), tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    tutor(Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun TutorPanel(modifier: Modifier, messages: MutableList<Msg>, onCite: (Int) -> Unit, onClose: () -> Unit) {
    var guided by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = guided, onClick = { guided = true }, label = { Text("Guided hints") })
            FilterChip(selected = !guided, onClick = { guided = false }, label = { Text("Quick answer") })
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close") }
        }
        HorizontalDivider()
        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(messages) { idx, m ->
                Surface(
                    color = if (m.fromAi) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(10.dp)) {
                        if (m.fromAi && m.label.isNotEmpty()) Text("AI - ${m.label}", style = MaterialTheme.typography.labelSmall)
                        Text(m.text)
                        if (m.hint in 1..3) {
                            Text("Hint ${m.hint} of 4", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    messages[idx] = m.copy(hint = m.hint + 1, text = "Hint ${m.hint + 1}: draw the forces on the object and add them as vectors.")
                                }) { Text("Next hint") }
                                OutlinedButton(onClick = {
                                    messages[idx] = m.copy(hint = 0, text = "Answer: the net force is the vector sum of all forces; here it is 6.0 N.")
                                }) { Text("Show answer") }
                            }
                        }
                        if (m.cites.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                m.cites.forEach { c -> AssistChip(onClick = { onCite(c) }, label = { Text("p. $c") }) }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("Ask about this page") }, singleLine = true)
            OutlinedButton(onClick = {}) { Text("Mic") }
            Button(onClick = {
                if (input.isNotBlank()) {
                    messages.add(Msg(false, input))
                    messages.add(Msg(true, "I could not find this in your library.", label = "Not in source"))
                    input = ""
                }
            }) { Text("Send") }
        }
        Spacer(Modifier.height(4.dp).width(1.dp))
    }
}

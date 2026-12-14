package com.dogwalkmap.app.ui

import android.content.Context
import android.location.Geocoder
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dogwalkmap.app.AppContainer
import com.dogwalkmap.app.claude.AreaContext
import com.dogwalkmap.app.claude.ChatMessage
import com.dogwalkmap.app.data.PlaceNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AskClaudeViewModel : ViewModel() {
    val messages = mutableStateListOf<ChatMessage>()
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var areaLabel by mutableStateOf("")

    fun send(container: AppContainer, question: String) {
        if (question.isBlank() || loading) return
        messages += ChatMessage(ChatMessage.Role.USER, question.trim())
        error = null
        loading = true
        val s = container.settings.settings.value
        val center = container.mapCenter.value
        val area = AreaContext(areaLabel.ifBlank { null }, center?.latitude, center?.longitude)
        viewModelScope.launch {
            try {
                // Keep recent history to bound cost; the API requires the first message to be from the user.
                val history = messages.takeLast(12).dropWhile { it.role != ChatMessage.Role.USER }
                val reply = container.claude.send(s.apiKey, s.model, history, area, s.useWebSearch)
                messages += reply
            } catch (e: Exception) {
                error = e.message ?: "Something went wrong"
                messages.removeAt(messages.lastIndex) // let the user retry the same question
            } finally {
                loading = false
            }
        }
    }
}

private val suggestions = listOf(
    "Where are the best off-leash dog parks near here?",
    "Which trails nearby allow dogs, and what are the leash rules?",
    "What 24-hour emergency vets are closest?",
    "Any seasonal hazards for dogs in this area right now?",
    "Dog-friendly patios or breweries around here?",
)

private suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
    runCatching {
        @Suppress("DEPRECATION")
        Geocoder(context).getFromLocation(lat, lon, 1)?.firstOrNull()?.let { a ->
            listOfNotNull(a.subLocality ?: a.locality, a.adminArea).joinToString(", ").ifBlank { null }
        }
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskClaudeScreen(container: AppContainer, onOpenSettings: () -> Unit) {
    val vm: AskClaudeViewModel = viewModel()
    val context = LocalContext.current
    val settings by container.settings.settings.collectAsState()
    val center by container.mapCenter.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var savedIndex by remember { mutableStateOf(-1) }
    var pendingQuestion by remember { mutableStateOf<String?>(null) }

    // Ask once for permission before anything is sent to Anthropic.
    fun ask(q: String) {
        if (container.settings.settings.value.aiConsent) vm.send(container, q) else pendingQuestion = q
    }

    pendingQuestion?.let { q ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingQuestion = null },
            title = { Text("Send to Claude?") },
            text = {
                Text(
                    "To answer, DogWalk Map sends your question, the area name and the map-center coordinates to " +
                        "Anthropic's Claude API, using your API key. Your walks, notes and contacts are not sent. " +
                        "You can turn this off by clearing your API key in Settings."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    container.settings.save(container.settings.settings.value.copy(aiConsent = true))
                    pendingQuestion = null
                    vm.send(container, q)
                }) { Text("Allow") }
            },
            dismissButton = { TextButton(onClick = { pendingQuestion = null }) { Text("Not now") } },
        )
    }

    LaunchedEffect(center) {
        val c = center ?: return@LaunchedEffect
        if (vm.areaLabel.isBlank()) reverseGeocode(context, c.latitude, c.longitude)?.let { vm.areaLabel = it }
    }
    LaunchedEffect(vm.messages.size) { if (vm.messages.isNotEmpty()) listState.animateScrollToItem(vm.messages.lastIndex) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Ask Claude") },
            actions = {
                if (vm.messages.isNotEmpty()) IconButton(onClick = { vm.messages.clear(); vm.error = null }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Clear conversation")
                }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
            },
        )
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
            OutlinedTextField(
                value = vm.areaLabel, onValueChange = { vm.areaLabel = it },
                label = { Text("Area (defaults to the map center)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
            if (settings.apiKey.isBlank()) {
                TextButton(onClick = onOpenSettings, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text("Add your Claude API key in Settings to start")
                }
            }
            if (vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))

            Box(Modifier.weight(1f)) {
                if (vm.messages.isEmpty()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Try asking:", style = MaterialTheme.typography.titleSmall)
                        suggestions.forEach { s -> AssistChip(onClick = { ask(s) }, label = { Text(s) }) }
                        Text(
                            "Your question, the area name and map coordinates are sent to Anthropic's Claude API. " +
                                "Answers can be wrong or out of date - confirm with the business or a vet.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                    itemsIndexed(vm.messages) { index, m ->
                        val mine = m.role == ChatMessage.Role.USER
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                            Column(
                                Modifier.widthIn(max = 340.dp)
                                    .background(
                                        if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(14.dp),
                                    ).padding(12.dp)
                            ) {
                                SelectionContainer { Text(m.text) }
                                if (m.sources.isNotEmpty()) {
                                    Text("Sources", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                                    m.sources.take(6).forEach { src ->
                                        TextButton(onClick = { openWebsite(context, src.url) }) { Text(src.title, maxLines = 1) }
                                    }
                                }
                                if (!mine) {
                                    val c = center
                                    TextButton(
                                        enabled = c != null && savedIndex != index,
                                        onClick = {
                                            c ?: return@TextButton
                                            val question = vm.messages.getOrNull(index - 1)?.text.orEmpty()
                                            vm.viewModelScope.launch {
                                                container.database.placeNoteDao().upsert(
                                                    PlaceNote(
                                                        title = "Claude: " + question.take(50),
                                                        body = m.text,
                                                        latitude = c.latitude, longitude = c.longitude,
                                                    )
                                                )
                                            }
                                            savedIndex = index
                                        },
                                    ) { Text(if (savedIndex == index) "Saved to notes" else "Save as note at map center") }
                                }
                            }
                        }
                    }
                }
            }

            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp)) }

            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    placeholder = { Text("Ask about dog parks, vets, trails...") },
                    modifier = Modifier.weight(1f), maxLines = 4,
                )
                IconButton(enabled = input.isNotBlank() && !vm.loading, onClick = {
                    ask(input); input = ""
                }) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send") }
            }
        }
    }
}

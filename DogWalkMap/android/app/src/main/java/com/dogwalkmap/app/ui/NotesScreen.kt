package com.dogwalkmap.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dogwalkmap.app.AppContainer
import com.dogwalkmap.app.data.PlaceNote
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(container: AppContainer, onShowOnMap: () -> Unit) {
    val dao = container.database.placeNoteDao()
    val notes by dao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<PlaceNote?>(null) }

    Scaffold(topBar = { TopAppBar(title = { Text("Place notes") }) }) { pad ->
        if (notes.isEmpty()) {
            EmptyHint("No notes yet. Long-press the map (or tap the pin button) to note a spot - a water fountain, a muddy trail, a friendly neighbor dog.", Modifier.padding(pad))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(pad)) {
                items(notes, key = { it.id }) { note ->
                    ListItem(
                        modifier = Modifier.clickable { editing = note },
                        headlineContent = { Text(note.title.ifBlank { "Untitled note" }) },
                        supportingContent = {
                            Column {
                                if (note.body.isNotBlank()) Text(note.body, maxLines = 3)
                                Text(DateFormat.getDateInstance().format(Date(note.createdAt)), style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        trailingContent = {
                            IconButton(onClick = {
                                container.focusRequest.value = LatLng(note.latitude, note.longitude)
                                onShowOnMap()
                            }) { Icon(Icons.Filled.Map, contentDescription = "Show on map") }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    editing?.let { note ->
        NoteEditorDialog(
            initial = note,
            onDismiss = { editing = null },
            onSave = { scope.launch { dao.upsert(it) }; editing = null },
            onDelete = { scope.launch { dao.delete(note) }; editing = null },
        )
    }
}

@Composable
fun NoteEditorDialog(
    initial: PlaceNote,
    onDismiss: () -> Unit,
    onSave: (PlaceNote) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var title by remember { mutableStateOf(initial.title) }
    var body by remember { mutableStateOf(initial.body) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "New place note" else "Edit note") },
        text = {
            Column {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    body, { body = it }, label = { Text("Notes") }, minLines = 3,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                Text(
                    "%.5f, %.5f".format(initial.latitude, initial.longitude),
                    style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(initial.copy(title = title.trim().ifBlank { "Note" }, body = body.trim())) }) { Text("Save") }
        },
        dismissButton = {
            if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete") }
            else TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge)
}

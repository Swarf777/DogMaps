package com.dogwalkmap.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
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
import com.dogwalkmap.app.data.Walk
import com.dogwalkmap.app.location.GeoUtils
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalksScreen(container: AppContainer, onShowOnMap: () -> Unit) {
    val dao = container.database.walkDao()
    val walks by dao.observeAll().collectAsState(initial = emptyList())
    val settings by container.settings.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Walk?>(null) }

    val totalMeters = walks.sumOf { it.distanceMeters }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Walks · ${GeoUtils.formatDistance(totalMeters, settings.imperialUnits)} total") })
    }) { pad ->
        if (walks.isEmpty()) {
            EmptyHint("No walks yet. Tap \"Start walk\" on the map to record your route.", Modifier.padding(pad))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(pad)) {
                items(walks, key = { it.id }) { walk ->
                    ListItem(
                        modifier = Modifier.clickable { editing = walk },
                        headlineContent = { Text(walk.name.ifBlank { "Walk" } + if (walk.isActive) "  (recording)" else "") },
                        supportingContent = {
                            Column {
                                Text(
                                    "${GeoUtils.formatDistance(walk.distanceMeters, settings.imperialUnits)} · " +
                                        GeoUtils.formatDuration(walk.durationMillis) + " · " +
                                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(walk.startedAt))
                                )
                                if (walk.notes.isNotBlank()) Text(walk.notes, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        trailingContent = {
                            IconButton(onClick = {
                                scope.launch {
                                    container.selectedWalkId.value = walk.id
                                    dao.observePoints(walk.id).first().firstOrNull()?.let {
                                        container.focusRequest.value = LatLng(it.latitude, it.longitude)
                                    }
                                    onShowOnMap()
                                }
                            }) { Icon(Icons.Filled.Map, contentDescription = "Show route on map") }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    editing?.let { walk ->
        var name by remember(walk.id) { mutableStateOf(walk.name) }
        var notes by remember(walk.id) { mutableStateOf(walk.notes) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Walk details") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes (how did it go?)") }, minLines = 3,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { dao.get(walk.id)?.let { dao.update(it.copy(name = name.trim(), notes = notes.trim())) } }
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = {
                if (!walk.isActive) TextButton(onClick = {
                    scope.launch { dao.delete(walk) }
                    if (container.selectedWalkId.value == walk.id) container.selectedWalkId.value = null
                    editing = null
                }) { Text("Delete") }
            },
        )
    }
}

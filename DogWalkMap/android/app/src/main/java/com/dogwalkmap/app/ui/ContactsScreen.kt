package com.dogwalkmap.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dogwalkmap.app.AppContainer
import com.dogwalkmap.app.data.ContactCategory
import com.dogwalkmap.app.data.DogContact
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(container: AppContainer, onEdit: (Long) -> Unit, onShowOnMap: () -> Unit) {
    val contacts by container.database.dogContactDao().observeAll().collectAsState(initial = emptyList())
    val context = LocalContext.current
    var filter by remember { mutableStateOf<ContactCategory?>(null) }
    val shown = contacts.filter { filter == null || it.category == filter }
    val usedCategories = contacts.map { it.category }.distinct()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Dog contacts") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onEdit(0L) }) { Icon(Icons.Filled.Add, contentDescription = "Add contact") }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (usedCategories.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All") })
                    usedCategories.forEach { c ->
                        FilterChip(selected = filter == c, onClick = { filter = c }, label = { Text(c.label) })
                    }
                }
            }
            if (contacts.isEmpty()) {
                EmptyHint("Save your vet, emergency vet, groomer, boarding kennel, sitter and walker here - with your own notes on each.")
            }
            LazyColumn {
                items(shown, key = { it.id }) { c ->
                    ListItem(
                        modifier = Modifier.clickable { onEdit(c.id) },
                        overlineContent = { Text(c.category.label) },
                        headlineContent = { Text(c.name + if (c.rating > 0) "  " + "★".repeat(c.rating) else "") },
                        supportingContent = {
                            Column {
                                if (c.phone.isNotBlank()) Text(c.phone)
                                if (c.address.isNotBlank()) Text(c.address, maxLines = 1)
                                if (c.personalNotes.isNotBlank()) Text(c.personalNotes, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        trailingContent = {
                            Row {
                                if (c.phone.isNotBlank()) IconButton(onClick = { dial(context, c.phone) }) {
                                    Icon(Icons.Filled.Phone, contentDescription = "Call")
                                }
                                if (c.latitude != null && c.longitude != null) IconButton(onClick = {
                                    container.focusRequest.value = LatLng(c.latitude, c.longitude); onShowOnMap()
                                }) { Icon(Icons.Filled.Map, contentDescription = "Show on map") }
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

fun dial(context: Context, phone: String) {
    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone))))
}

fun openDirections(context: Context, c: DogContact) {
    val uri = if (c.latitude != null && c.longitude != null)
        Uri.parse("geo:${c.latitude},${c.longitude}?q=${c.latitude},${c.longitude}(${Uri.encode(c.name)})")
    else Uri.parse("geo:0,0?q=" + Uri.encode(c.address.ifBlank { c.name }))
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
}

fun openWebsite(context: Context, url: String) {
    val full = if (url.startsWith("http")) url else "https://$url"
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(full))) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactEditScreen(container: AppContainer, id: Long, onDone: () -> Unit) {
    val dao = container.database.dogContactDao()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var c by remember { mutableStateOf(DogContact(name = "")) }
    var loaded by remember { mutableStateOf(id == 0L) }

    LaunchedEffect(id) {
        if (id != 0L) dao.get(id)?.let { c = it }
        loaded = true
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (id == 0L) "New contact" else "Edit contact") },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                TextButton(enabled = c.name.isNotBlank(), onClick = {
                    scope.launch { dao.upsert(c.copy(updatedAt = System.currentTimeMillis())); onDone() }
                }) { Text("Save") }
            },
        )
    }) { pad ->
        if (!loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(c.name, { c = c.copy(name = it) }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                OutlinedTextField(
                    value = c.category.label, onValueChange = {}, readOnly = true, label = { Text("Type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    ContactCategory.entries.forEach { cat ->
                        DropdownMenuItem(text = { Text(cat.label) }, onClick = { c = c.copy(category = cat); expanded = false })
                    }
                }
            }

            OutlinedTextField(c.phone, { c = c.copy(phone = it) }, label = { Text("Phone") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(c.email, { c = c.copy(email = it) }, label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(c.website, { c = c.copy(website = it) }, label = { Text("Website") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(c.address, { c = c.copy(address = it) }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(c.hours, { c = c.copy(hours = it) }, label = { Text("Hours") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(c.personalNotes, { c = c.copy(personalNotes = it) }, label = { Text("My notes (prices, staff, how my dog did...)") },
                minLines = 4, modifier = Modifier.fillMaxWidth())

            Text("My rating", style = MaterialTheme.typography.labelLarge)
            Row {
                (1..5).forEach { n ->
                    IconButton(onClick = { c = c.copy(rating = if (c.rating == n) 0 else n) }) {
                        Icon(if (n <= c.rating) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = "$n stars")
                    }
                }
            }

            Text(
                if (c.latitude != null) "Map pin: %.5f, %.5f".format(c.latitude, c.longitude) else "No map pin",
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    container.mapCenter.value?.let { c = c.copy(latitude = it.latitude, longitude = it.longitude) }
                }) { Text("Pin at map center") }
                if (c.latitude != null) OutlinedButton(onClick = { c = c.copy(latitude = null, longitude = null) }) { Text("Remove pin") }
            }

            if (id != 0L) {
                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (c.phone.isNotBlank()) Button(onClick = { dial(context, c.phone) }) { Icon(Icons.Filled.Phone, null); Text(" Call") }
                    if (c.address.isNotBlank() || c.latitude != null) OutlinedButton(onClick = { openDirections(context, c) }) {
                        Icon(Icons.Filled.Directions, null); Text(" Directions")
                    }
                    if (c.website.isNotBlank()) OutlinedButton(onClick = { openWebsite(context, c.website) }) {
                        Icon(Icons.Filled.Language, null)
                    }
                }
                TextButton(onClick = { scope.launch { dao.delete(c); onDone() } }) {
                    Text("Delete contact", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

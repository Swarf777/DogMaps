package com.dogwalkmap.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dogwalkmap.app.AppContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, onDone: () -> Unit) {
    val context = LocalContext.current
    var s by remember { mutableStateOf(container.settings.settings.value) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = { TextButton(onClick = { container.settings.save(s); onDone() }) { Text("Save") } },
        )
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Claude", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                s.apiKey, { s = s.copy(apiKey = it) }, label = { Text("Claude API key") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = { openWebsite(context, "https://console.anthropic.com/settings/keys") }) {
                Text("Get an API key from the Claude Console")
            }
            OutlinedTextField(s.model, { s = s.copy(model = it) }, label = { Text("Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            SettingSwitch("Let Claude search the web for current local info (extra cost per search)", s.useWebSearch) {
                s = s.copy(useWebSearch = it)
            }
            Text(
                "The key is stored encrypted on this phone only and is sent only to api.anthropic.com. " +
                    "Usage is billed to your Anthropic account.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text("Display", style = MaterialTheme.typography.titleMedium)
            SettingSwitch("Use miles (off = kilometers)", s.imperialUnits) { s = s.copy(imperialUnits = it) }
            Text(
                "Walks, notes and contacts are stored only on this device. Uninstalling the app deletes them.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

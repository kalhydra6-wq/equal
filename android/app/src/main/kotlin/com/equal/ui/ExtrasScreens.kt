package com.equal.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.equal.R
import com.equal.model.ExtrasStore
import com.equal.model.GearItem
import com.equal.model.SoundEvent
import com.equal.model.SoundEventSummary

/** The two local-only screens ported from Amla's Gear Locker and "what Amla remembers" view (MIT, see THIRD_PARTY_NOTICES.md). */
@Composable
private fun ExtrasFrame(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onClose)
    MaterialTheme {
        Surface(Modifier.fillMaxSize().background(pal.bg)) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = Type.rowName, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close), color = pal.accent) }
                }
                content()
            }
        }
    }
}

@Composable
fun GearLockerScreen(store: ExtrasStore, onClose: () -> Unit) {
    var items by remember { mutableStateOf(store.loadGear()) }
    var editing by remember { mutableStateOf<GearItem?>(null) }
    fun persist(next: List<GearItem>) {
        items = next
        runCatching { store.saveGear(next) }
    }
    ExtrasFrame(stringResource(R.string.gear_title), onClose) {
        val context = LocalContext.current
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                val id = editing?.id ?: return@rememberLauncherForActivityResult
                val path = store.savePhoto(context, uri, id)
                if (path != null) editing = editing?.copy(photoPath = path)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(Grid.GAP), contentPadding = PaddingValues(top = 8.dp)) {
            items.forEach { item ->
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clickable { editing = item }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = Type.rowName)
                            Text("${item.typeKey}${item.deviceTypeName?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodySmall)
                            if (item.notes.isNotBlank()) Text(item.notes, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { persist(items.filterNot { it.id == item.id }) }) {
                            Text(stringResource(R.string.library_action_delete), color = pal.accent)
                        }
                    }
                    HorizontalDivider()
                }
            }
            item {
                TextButton(onClick = { editing = GearItem(id = (items.maxOfOrNull { it.id } ?: 0) + 1, name = "", typeKey = "IEM") }) {
                    Text(stringResource(R.string.gear_add), color = pal.accent)
                }
            }
        }
        val current = editing
        if (current != null) {
            var name by remember(current.id) { mutableStateOf(current.name) }
            var type by remember(current.id) { mutableStateOf(current.typeKey) }
            var notes by remember(current.id) { mutableStateOf(current.notes) }
            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text(stringResource(R.string.gear_edit)) },
                text = {
                    Column {
                        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.gear_name)) }, singleLine = true)
                        OutlinedTextField(type, { type = it }, label = { Text(stringResource(R.string.gear_type)) }, singleLine = true)
                        OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.gear_notes)) }, maxLines = 3)
                        TextButton(onClick = { picker.launch("image/*") }) { Text(stringResource(R.string.gear_photo), color = pal.accent) }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val edited = current.copy(name = name.trim(), typeKey = type.trim(), notes = notes.trim())
                        if (edited.name.isNotBlank()) {
                            persist(if (items.any { it.id == edited.id }) items.map { if (it.id == edited.id) edited else it } else items + edited)
                        }
                        editing = null
                    }) { Text(stringResource(R.string.action_ok)) }
                },
                dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.action_cancel)) } },
            )
        }
    }
}

@Composable
fun SoundLogScreen(store: ExtrasStore, onClose: () -> Unit) {
    var events by remember { mutableStateOf(store.loadEvents()) }
    var confirm by remember { mutableStateOf(false) }
    fun persist(next: List<SoundEvent>) {
        events = next
        runCatching { store.saveEvents(next) }
    }
    ExtrasFrame(stringResource(R.string.soundlog_title), onClose) {
        val deviceLabel = stringResource(R.string.soundlog_by_device)
        val appLabel = stringResource(R.string.soundlog_by_app)
        val hourLabel = stringResource(R.string.soundlog_by_hour)
        val summary = remember(events, deviceLabel, appLabel, hourLabel) {
            listOf(
                deviceLabel to SoundEventSummary.countByDevice(events).size,
                appLabel to SoundEventSummary.countByApp(events).size,
                hourLabel to SoundEventSummary.countByHour(events).size,
            )
        }
        summary.forEach { (label, count) -> Text("$label: $count", style = MaterialTheme.typography.bodySmall) }
        TextButton(onClick = { confirm = true }) { Text(stringResource(R.string.soundlog_delete), color = pal.accent) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            events.take(30).forEach { e ->
                item {
                    Text(
                        "${e.changeKind} · ${e.deviceType} · ${e.oldValue} -> ${e.newValue}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (confirm) {
            AlertDialog(
                onDismissRequest = { confirm = false },
                text = { Text(stringResource(R.string.soundlog_delete_question)) },
                confirmButton = { TextButton(onClick = { persist(emptyList()); confirm = false }) { Text(stringResource(R.string.library_action_delete)) } },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel)) } },
            )
        }
    }
}

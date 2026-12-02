package com.example.bugtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
 super.onCreate(savedInstanceState)
 setContent { MaterialTheme { TrackerScreen() } }
 }
}
@Composable
fun TrackerScreen(vm: TrackerViewModel = viewModel()) {
 val issues by vm.issues.collectAsState()
 val draft by vm.draft.collectAsState()
 val message by vm.message.collectAsState()
 val busy by vm.busy.collectAsState()
 var showForm by remember { mutableStateOf(draft != null) }
 BackHandler(showForm) { showForm = false }
 Surface(Modifier.fillMaxSize()) {
 Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
 Text(if (showForm) "Create / edit issue" else "Bug Tracker", style = MaterialTheme.typography.headlineSmall)
 if (message.isNotBlank()) Text(message)
 val issue = draft
 if (showForm && issue != null) {
 Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
 OutlinedTextField(issue.title, { vm.update(issue.copy(title = it)) }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), enabled = !busy)
 OutlinedTextField(issue.description, { vm.update(issue.copy(description = it)) }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = !busy)
 Text("Priority")
 Row { listOf("Low", "Medium", "High").forEach { value ->
 FilterChip(issue.priority == value, { vm.update(issue.copy(priority = value)) }, { Text(value) }, enabled = !busy)
 } }
 Text("Status")
 Row { listOf("Open", "In progress", "Closed").forEach { value ->
 FilterChip(issue.status == value, { vm.update(issue.copy(status = value)) }, { Text(value) }, enabled = !busy)
 } }
 Button(onClick = vm::save, enabled = !busy) { Text("Save issue") }
 TextButton(onClick = { showForm = false }, enabled = !busy) { Text("Back (keep draft)") }
 TextButton(onClick = { vm.discard(); showForm = false }, enabled = !busy) { Text("Discard draft") }
 }
 } else {
 Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
 Button(onClick = { if (draft == null) vm.edit(Issue()); showForm = true }) { Text(if (draft == null) "New issue" else "Resume draft") }
 OutlinedButton(onClick = vm::sync) { Text("Sync") }
 }
 LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
 items(issues.filter { !it.deleted || it.syncState != "Synchronized" }, key = { it.id }) { item ->
 Card(Modifier.fillMaxWidth()) {
 Column(Modifier.padding(12.dp)) {
 Text(item.title, style = MaterialTheme.typography.titleMedium)
 Text(item.description)
 Text("${item.priority} · ${item.status}")
 Text(DateFormat.getDateTimeInstance().format(Date(item.createdAt)))
 Text(if (item.deleted) "Deletion · ${item.syncState}" else item.syncState)
 item.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
 Row {
 if (!item.deleted) TextButton(onClick = { vm.edit(item); showForm = true }, enabled = draft == null) { Text("Edit") }
 if (!item.deleted) TextButton(onClick = { vm.delete(item) }) { Text("Delete") }
 }
 }
 }
 }
 }
 }
 }
 }
 LaunchedEffect(draft) { if (draft == null) showForm = false }
}

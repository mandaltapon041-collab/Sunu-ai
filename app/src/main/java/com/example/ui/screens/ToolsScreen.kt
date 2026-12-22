package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PersonalMemory
import com.example.ui.SunuViewModel
import com.example.ui.components.GlassCard

@Composable
fun ToolsScreen(viewModel: SunuViewModel) {
    var selectedTab by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        TabRow(selectedTabIndex = selectedTab, modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp)) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Study & Code") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Web") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Phone") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Memory") })
        }
        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            0 -> StudyCodingTab(viewModel)
            1 -> WebSearchTab(viewModel)
            2 -> PhoneControlTab(viewModel)
            else -> MemoryManagerTab(viewModel)
        }
    }
}

@Composable
private fun StudyCodingTab(viewModel: SunuViewModel) {
    val output by viewModel.toolOutput.collectAsStateWithLifecycle()
    val isLoading by viewModel.isToolLoading.collectAsStateWithLifecycle()

    val tools = listOf(
        "Math Solver", "Science Helper", "Python Tutor", "Code Explainer",
        "Homework Assistant", "Translator", "PDF Summarizer"
    )
    var selectedTool by remember { mutableStateOf(tools.first()) }
    var prompt by remember { mutableStateOf("") }
    var pdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pdfMime by remember { mutableStateOf<String?>(null) }
    var pdfLabel by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.readBytesFromUri(uri)?.let { (bytes, mime) ->
                pdfBytes = bytes
                pdfMime = mime
                pdfLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Document"
                selectedTool = "PDF Summarizer"
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if ("Python" in selectedTool || "Code" in selectedTool) Icons.Rounded.Code else Icons.Rounded.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Study & Coding Mode", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tools) { tool ->
                        FilterChip(
                            selected = selectedTool == tool,
                            onClick = { selectedTool = tool },
                            label = { Text(tool) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Enter equation, code snippet, homework question, or text to translate") },
                    modifier = Modifier.fillMaxWidth().testTag("study_tool_input"),
                    minLines = 3
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf", "text/plain")) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(pdfLabel?.take(12) ?: "PDF")
                    }
                    Button(
                        onClick = { viewModel.runStudyTool(selectedTool, prompt, pdfBytes, pdfMime) },
                        enabled = !isLoading,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("run_study_tool_button")
                    ) {
                        if (isLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Run $selectedTool")
                    }
                }
            }
        }
        if (!output.isNullOrBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(selectedTool, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(6.dp))
                    Text(output.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun WebSearchTab(viewModel: SunuViewModel) {
    val context = LocalContext.current
    val results by viewModel.searchResults.collectAsStateWithLifecycle()
    val summary by viewModel.searchSummary.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Live Web Search", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search current info & facts...") },
                    modifier = Modifier.fillMaxWidth().testTag("web_search_input"),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.runWebSearch(query) },
                    enabled = !isSearching && query.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("web_search_button")
                ) {
                    if (isSearching) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Search & Summarize")
                }
            }
        }

        if (!summary.isNullOrBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)) {
                    Text("SUNU Summary", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(6.dp))
                    Text(summary.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        items(results) { item ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url))) }
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open source", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(item.snippet, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(item.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PhoneControlTab(viewModel: SunuViewModel) {
    var command by remember { mutableStateOf("") }
    val presets = listOf(
        "Call Rahul" to Icons.Rounded.Call,
        "Call my father" to Icons.Rounded.Call,
        "Send a message to Rahul saying I will arrive soon" to Icons.Rounded.Sms,
        "Open Instagram and show Reels" to Icons.Rounded.OpenInNew,
        "Open YouTube" to Icons.Rounded.OpenInNew,
        "Open WhatsApp and prepare a message saying Hello!" to Icons.Rounded.Sms,
        "Open Chrome" to Icons.Rounded.Public
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Smart Phone Control", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "SUNU prepares calls, messages, and app launches using safe Android intents — always asking for your confirmation before taking action.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text("Type or speak a command...") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (!viewModel.tryParsePhoneCommand(command)) {
                            viewModel.sendMessage(command)
                        }
                    },
                    enabled = command.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Prepare Command")
                }
            }
        }
        item { Text("Command Presets", style = MaterialTheme.typography.titleMedium) }
        items(presets) { (cmd, icon) ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                onClick = { viewModel.tryParsePhoneCommand(cmd) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(12.dp))
                    Text(cmd, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun MemoryManagerTab(viewModel: SunuViewModel) {
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PersonalMemory?>(null) }
    var category by remember { mutableStateOf("preference") }
    var keyDraft by remember { mutableStateOf("") }
    var valDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Personal Memory", style = MaterialTheme.typography.titleLarge)
                        Text("SUNU remembers only what you approve here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = {
                        editing = null; category = "preference"; keyDraft = ""; valDraft = ""; showDialog = true
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }

        if (memories.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No saved memories yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Add your preferred name, favorite topics, or conversation style so SUNU remembers them across chats.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(memories, key = { it.id }) { mem ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mem.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(mem.memoryKey, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(mem.memoryValue, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            editing = mem; category = mem.category; keyDraft = mem.memoryKey; valDraft = mem.memoryValue; showDialog = true
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit memory")
                        }
                        IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete memory", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) "Add Personal Memory" else "Edit Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("name", "language", "preference", "topic", "setting", "other")) { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = keyDraft, onValueChange = { keyDraft = it.take(80) }, label = { Text("Label (e.g. Favorite Topic)") }, singleLine = true)
                    OutlinedTextField(value = valDraft, onValueChange = { valDraft = it.take(500) }, label = { Text("Value") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (keyDraft.isNotBlank() && valDraft.isNotBlank()) {
                        viewModel.saveMemory(category, keyDraft, valDraft, editing?.id)
                        showDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}

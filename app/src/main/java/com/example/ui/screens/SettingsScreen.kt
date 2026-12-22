package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SunuLanguage
import com.example.ui.SunuViewModel
import com.example.ui.components.GlassCard
import com.example.ui.theme.SunuThemePreset

@Composable
fun SettingsScreen(
    viewModel: SunuViewModel,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val voices by viewModel.speechManager.availableVoices.collectAsStateWithLifecycle()

    var displayName by remember { mutableStateOf(profile?.displayName ?: "") }
    var wakeWord by remember { mutableStateOf(profile?.wakeWord ?: localPrefs.wakeWordPhrase) }
    var customAiEndpoint by remember { mutableStateOf(localPrefs.customAiEndpoint) }
    var customAiKey by remember { mutableStateOf(localPrefs.customAiApiKey) }
    var customAiModel by remember { mutableStateOf(localPrefs.customAiModel) }
    var musicEndpoint by remember { mutableStateOf(localPrefs.musicApiEndpoint) }
    var musicKey by remember { mutableStateOf(localPrefs.musicApiKey) }
    var speedSlider by remember { mutableFloatStateOf((profile?.voiceSpeed ?: 1.0).toFloat()) }
    var pitchSlider by remember { mutableFloatStateOf((profile?.voicePitch ?: 1.05).toFloat()) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.displayName) { profile?.displayName?.let { displayName = it } }
    LaunchedEffect(profile?.wakeWord) { profile?.wakeWord?.let { wakeWord = it } }
    LaunchedEffect(profile?.voiceSpeed) { profile?.voiceSpeed?.let { speedSlider = it.toFloat() } }
    LaunchedEffect(profile?.voicePitch) { profile?.voicePitch?.let { pitchSlider = it.toFloat() } }
    LaunchedEffect(localPrefs.customAiEndpoint, localPrefs.customAiApiKey, localPrefs.customAiModel) {
        customAiEndpoint = localPrefs.customAiEndpoint
        customAiKey = localPrefs.customAiApiKey
        customAiModel = localPrefs.customAiModel
    }
    LaunchedEffect(localPrefs.musicApiEndpoint, localPrefs.musicApiKey) {
        musicEndpoint = localPrefs.musicApiEndpoint
        musicKey = localPrefs.musicApiKey
    }

    var micGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var contactsGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        micGranted = it
        if (it && localPrefs.wakeWordEnabled) viewModel.toggleWakeWordService(true)
    }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { contactsGranted = it }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 0.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("SUNU Control Center", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("All assistant, AI, voice, wake-word & privacy controls live right here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Identity & Companion Mode
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Profile & Language", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Preferred Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SunuLanguage.entries) { lang ->
                        FilterChip(
                            selected = (profile?.preferredLanguage ?: "en") == lang.code,
                            onClick = { viewModel.updateProfileField(mapOf("preferredLanguage" to lang.code)) },
                            label = { Text("${lang.displayName} (${lang.nativeName})") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Friendly Companion Mode", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = profile?.companionMode ?: true,
                        onCheckedChange = { viewModel.updateProfileField(mapOf("companionMode" to it)) }
                    )
                }
                Button(
                    onClick = { viewModel.updateProfileField(mapOf("displayName" to displayName.trim().ifBlank { "Friend" })) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Save Profile") }
            }
        }

        // AI Provider & Secure Local API Configuration
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("AI Provider & API Keys", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = (profile?.aiProvider ?: "firebase_ai") == "firebase_ai",
                        onClick = { viewModel.updateProfileField(mapOf("aiProvider" to "firebase_ai")) },
                        label = { Text("Built-in Cloud AI") }
                    )
                    FilterChip(
                        selected = profile?.aiProvider == "custom_openai",
                        onClick = { viewModel.updateProfileField(mapOf("aiProvider" to "custom_openai")) },
                        label = { Text("Custom Endpoint") }
                    )
                }
                if (profile?.aiProvider == "custom_openai") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = customAiEndpoint, onValueChange = { customAiEndpoint = it }, label = { Text("Chat Completions URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customAiKey, onValueChange = { customAiKey = it },
                        label = { Text("API Key (stored locally)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = customAiModel, onValueChange = { customAiModel = it }, label = { Text("Model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.saveCustomAiConfig(customAiEndpoint, customAiKey, customAiModel) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save Custom AI Config") }
                } else {
                    Text(
                        "Connected securely with zero API key setup required.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text("External Music Generation API (Optional)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = musicEndpoint, onValueChange = { musicEndpoint = it }, label = { Text("Music API Endpoint URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = musicKey, onValueChange = { musicKey = it },
                    label = { Text("Music API Key (stored locally)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.saveMusicApiConfig(musicEndpoint, musicKey) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Save Music API Config") }
            }
        }

        // Voice & TTS Settings
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Voice Assistant Controls", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Auto-speak replies")
                    Switch(checked = localPrefs.autoSpeakReplies, onCheckedChange = { viewModel.setAutoSpeak(it) })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Mute SUNU voice")
                    Switch(checked = localPrefs.voiceMuted, onCheckedChange = { viewModel.toggleMute() })
                }
                Text("Speed: ${"%.2f".format(speedSlider)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = speedSlider,
                    onValueChange = { speedSlider = it },
                    onValueChangeFinished = { viewModel.updateProfileField(mapOf("voiceSpeed" to speedSlider.toDouble())) },
                    valueRange = 0.6f..1.8f
                )
                Text("Pitch: ${"%.2f".format(pitchSlider)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = pitchSlider,
                    onValueChange = { pitchSlider = it },
                    onValueChangeFinished = { viewModel.updateProfileField(mapOf("voicePitch" to pitchSlider.toDouble())) },
                    valueRange = 0.6f..1.6f
                )
                if (voices.isNotEmpty()) {
                    Text("Voice Selection", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(voices.take(10)) { v ->
                            FilterChip(
                                selected = profile?.voiceName == v.name,
                                onClick = { viewModel.updateProfileField(mapOf("voiceName" to v.name)) },
                                label = { Text("${v.locale.language.uppercase()}-${v.name.takeLast(6)}") }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        viewModel.speechManager.speak(
                            "Hello! I am SUNU, your anime AI companion.",
                            viewModel.currentLanguage(),
                            speedSlider,
                            pitchSlider,
                            profile?.voiceName ?: "default",
                            muted = false
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Test Voice") }
            }
        }

        // Wake Word & Background Service
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Wake Word System", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = wakeWord,
                    onValueChange = { wakeWord = it.take(40) },
                    label = { Text("Custom Wake Phrase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.updateProfileField(mapOf("wakeWord" to wakeWord.trim().ifBlank { "Hello Maya" }))
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Save Wake Phrase") }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Background Listening", style = MaterialTheme.typography.bodyLarge)
                        Text("Shows visible notification & Stop button.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = localPrefs.wakeWordEnabled,
                        onCheckedChange = { enable ->
                            if (enable && !micGranted) {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                viewModel.toggleWakeWordService(enable)
                            }
                        }
                    )
                }
            }
        }

        // Permissions & Theme
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Android Permissions", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                SettingsPermItem("Microphone", micGranted) { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                SettingsPermItem("Notifications", notifGranted) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                SettingsPermItem("Contacts", contactsGranted) { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) }
                Spacer(Modifier.height(10.dp))
                Text("Theme Preset", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SunuThemePreset.entries) { preset ->
                        FilterChip(
                            selected = (profile?.selectedTheme ?: "obsidian_violet") == preset.id,
                            onClick = { viewModel.updateProfileField(mapOf("selectedTheme" to preset.id)) },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }
        }

        // Privacy, Memory & Logout
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Memory & Privacy Controls", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Use Personal Memory in chats")
                    Switch(checked = localPrefs.memoryEnabled, onCheckedChange = { viewModel.setMemoryEnabled(it) })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Chat History", color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all chat history?") },
            text = { Text("This permanently deletes all saved conversations in your cloud account.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllChats()
                    showClearConfirm = false
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsPermItem(label: String, granted: Boolean, onRequest: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        if (granted) {
            Text("Granted", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        } else {
            OutlinedButton(onClick = onRequest, modifier = Modifier.height(48.dp)) {
                Text("Grant")
            }
        }
    }
}

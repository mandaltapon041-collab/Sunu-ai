package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.SunuCharacterState
import com.example.data.SunuLanguage
import com.example.ui.components.GlassCard
import com.example.ui.components.SunuAtmosphere
import com.example.ui.components.SunuCharacterAvatar
import com.example.ui.components.SunuLogoBadge

@Composable
fun OnboardingScreen(
    onComplete: (
        language: String,
        aiProvider: String,
        wakeWord: String,
        customEndpoint: String,
        customKey: String,
        customModel: String
    ) -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var selectedLanguage by remember { mutableStateOf(SunuLanguage.EN) }
    var aiProvider by remember { mutableStateOf("firebase_ai") }
    var customEndpoint by remember { mutableStateOf("") }
    var customKey by remember { mutableStateOf("") }
    var customModel by remember { mutableStateOf("gpt-4o-mini") }
    var wakeWord by remember { mutableStateOf("Hello Maya") }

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

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micGranted = it }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { contactsGranted = it }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }

    val totalSteps = 6
    val charState = when (step) {
        0 -> SunuCharacterState.HAPPY
        1 -> SunuCharacterState.IDLE
        2 -> SunuCharacterState.THINKING
        3 -> SunuCharacterState.LISTENING
        4 -> SunuCharacterState.SPEAKING
        else -> SunuCharacterState.HAPPY
    }

    SunuAtmosphere {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SunuLogoBadge()
                    Text(
                        text = "${step + 1} / $totalSteps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { (step + 1f) / totalSteps },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Spacer(Modifier.height(18.dp))
                SunuCharacterAvatar(state = charState, size = 180.dp)
                Spacer(Modifier.height(16.dp))

                AnimatedContent(targetState = step, label = "onboarding_step") { current ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        when (current) {
                            0 -> {
                                Text("Welcome! I'm SUNU ✨", style = MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Your personal anime-inspired AI companion. I can chat warmly in English, Hindi, and Bengali, listen to voice commands, create anime art & lyrics, help you study and code, search the web, and help manage calls & messages safely.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            1 -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Choose Your Language", style = MaterialTheme.typography.headlineMedium)
                                }
                                Spacer(Modifier.height(12.dp))
                                SunuLanguage.entries.forEach { lang ->
                                    val isSel = selectedLanguage == lang
                                    OutlinedButton(
                                        onClick = { selectedLanguage = lang },
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(52.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent
                                        )
                                    ) {
                                        Text(
                                            "${lang.displayName}  •  ${lang.nativeName}",
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                            2 -> {
                                Text("Configure AI Provider", style = MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "SUNU is powered securely out-of-the-box with no API key required — or connect your own OpenAI-compatible provider.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = aiProvider == "firebase_ai",
                                        onClick = { aiProvider = "firebase_ai" },
                                        label = { Text("Built-in AI (Recommended)") }
                                    )
                                    FilterChip(
                                        selected = aiProvider == "custom_openai",
                                        onClick = { aiProvider = "custom_openai" },
                                        label = { Text("Custom API") }
                                    )
                                }
                                if (aiProvider == "custom_openai") {
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = customEndpoint,
                                        onValueChange = { customEndpoint = it },
                                        label = { Text("Endpoint URL") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = customKey,
                                        onValueChange = { customKey = it },
                                        label = { Text("API Key (stored locally)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = customModel,
                                        onValueChange = { customModel = it },
                                        label = { Text("Model Name") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                }
                            }
                            3 -> {
                                Text("Permissions (Optional)", style = MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Grant only what you want SUNU to use. You can change these anytime in SUNU Control Center.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                PermissionRow("Microphone (Voice & Wake Word)", Icons.Rounded.Mic, micGranted) {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                Spacer(Modifier.height(8.dp))
                                PermissionRow("Notifications (Visible Listening Alert)", Icons.Rounded.Notifications, notifGranted) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                PermissionRow("Contacts (Call/Message Lookup)", Icons.Rounded.Contacts, contactsGranted) {
                                    contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
                                }
                            }
                            4 -> {
                                Text("Voice & Wake Word", style = MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Choose the phrase that wakes SUNU up when background listening is enabled.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = wakeWord,
                                    onValueChange = { wakeWord = it.take(40) },
                                    label = { Text("Wake Phrase") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Hello Maya", "Hey Sunu", "Sunu").forEach { preset ->
                                        FilterChip(
                                            selected = wakeWord.equals(preset, true),
                                            onClick = { wakeWord = preset },
                                            label = { Text(preset) }
                                        )
                                    }
                                }
                            }
                            else -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text("Setup Complete!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Language: ${selectedLanguage.displayName}\nWake Phrase: \"$wakeWord\"\nProvider: ${if (aiProvider == "firebase_ai") "Built-in Cloud AI" else "Custom Provider"}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    TextButton(onClick = { step -= 1 }) { Text("Back") }
                } else {
                    TextButton(onClick = { step = totalSteps - 1 }) { Text("Skip") }
                }

                Button(
                    onClick = {
                        if (step < totalSteps - 1) step += 1
                        else onComplete(
                            selectedLanguage.code,
                            aiProvider,
                            wakeWord.ifBlank { "Hello Maya" },
                            customEndpoint,
                            customKey,
                            customModel
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(50.dp).testTag("onboarding_next_button")
                ) {
                    Text(if (step == totalSteps - 1) "Open Dashboard" else "Continue", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
        if (granted) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = Color(0xFF34D399))
        } else {
            OutlinedButton(onClick = onRequest, shape = RoundedCornerShape(12.dp)) {
                Text("Allow")
            }
        }
    }
}

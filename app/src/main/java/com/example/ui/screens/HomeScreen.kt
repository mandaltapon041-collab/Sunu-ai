package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatMode
import com.example.data.SunuLanguage
import com.example.ui.SunuViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.StatePill
import com.example.ui.components.SunuCharacterAvatar
import com.example.ui.components.SunuLogoBadge
import com.example.ui.components.SunuVoiceWaveform
import java.util.Calendar

@Composable
fun HomeScreen(
    viewModel: SunuViewModel,
    onOpenChat: (ChatMode) -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenStudio: (Int) -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val charState by viewModel.characterState.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val isListening by viewModel.speechManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.speechManager.isSpeaking.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.speechManager.rmsLevel.collectAsStateWithLifecycle()
    val partialText by viewModel.speechManager.partialText.collectAsStateWithLifecycle()

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceCommand()
    }

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val lang = SunuLanguage.fromCode(profile?.preferredLanguage ?: "en")
    val userName = profile?.displayName?.ifBlank { "Friend" } ?: "Friend"
    val greeting = when (lang) {
        SunuLanguage.HI -> "नमस्ते, $userName!"
        SunuLanguage.BN -> "নমস্কার, $userName!"
        SunuLanguage.EN -> when {
            hour < 12 -> "Good morning, $userName"
            hour < 18 -> "Good afternoon, $userName"
            else -> "Good evening, $userName"
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Brand Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SunuLogoBadge()
                    if (localPrefs.wakeWordEnabled) {
                        StatePill(
                            label = "Mic: ${profile?.wakeWord ?: localPrefs.wakeWordPhrase}",
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            modifier = Modifier.clickable(onClick = onOpenSettings)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PRO", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                }
            }

            // Hero Animated Character Card + Voice Assistant Orb
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp,
                    backgroundAlpha = 0.56f
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isListening) partialText.ifBlank { "Listening..." }
                            else if (isSpeaking) "Speaking to you..."
                            else "Ready to help with voice, chat & creations",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(10.dp))
                        SunuCharacterAvatar(
                            state = charState,
                            size = 210.dp,
                            voiceLevel = rmsLevel,
                            outfitId = profile?.selectedOutfit ?: "obsidian_jacket"
                        )

                        Spacer(Modifier.height(10.dp))
                        SunuVoiceWaveform(
                            level = rmsLevel,
                            active = isListening || isSpeaking,
                            modifier = Modifier.fillMaxWidth(0.76f)
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(48.dp).clickable { onOpenChat(ChatMode.CHAT) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.ChatBubble, contentDescription = "Open Chat", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                                }
                            }

                            // Primary Voice Orb
                            Box(
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            if (isListening || isSpeaking) listOf(Color(0xFFFB7185), MaterialTheme.colorScheme.tertiary)
                                            else listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                                        )
                                    )
                                    .testTag("home_voice_orb")
                                    .clickable {
                                        if (isListening || isSpeaking) {
                                            viewModel.stopVoice()
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context, Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) viewModel.startVoiceCommand()
                                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isListening || isSpeaking) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = if (isListening || isSpeaking) "Stop Voice" else "Talk to SUNU",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(48.dp).clickable { onOpenChat(ChatMode.COMPANION) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = "Companion Mode", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Creative Shortcuts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShortcutTile(
                        title = "AI Chat",
                        subtitle = "Streaming & PDFs",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f).testTag("home_chat_shortcut"),
                        onClick = { onOpenChat(ChatMode.CHAT) }
                    )
                    ShortcutTile(
                        title = "Image Studio",
                        subtitle = "Anime & Logos",
                        icon = Icons.Rounded.Brush,
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f).testTag("home_image_shortcut"),
                        onClick = { onOpenStudio(0) }
                    )
                    ShortcutTile(
                        title = "Music Studio",
                        subtitle = "AI Lyrics & Audio",
                        icon = Icons.Rounded.MusicNote,
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f).testTag("home_music_shortcut"),
                        onClick = { onOpenStudio(1) }
                    )
                }
            }

            // Quick Actions (Smart Phone Control)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Quick Actions", style = MaterialTheme.typography.titleLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            QuickActionChip("Call Contact", Icons.Rounded.Call) {
                                viewModel.tryParsePhoneCommand("Call Rahul")
                            }
                        }
                        item {
                            QuickActionChip("Send SMS", Icons.Rounded.Sms) {
                                viewModel.tryParsePhoneCommand("Send a message to Rahul saying I will arrive soon")
                            }
                        }
                        item {
                            QuickActionChip("Instagram Reels", Icons.Rounded.OpenInNew) {
                                viewModel.tryParsePhoneCommand("Open Instagram and show Reels")
                            }
                        }
                        item {
                            QuickActionChip("Web Search", Icons.Rounded.Public) {
                                onOpenChat(ChatMode.SEARCH)
                            }
                        }
                        item {
                            QuickActionChip("Study & Code", Icons.Rounded.MenuBook) {
                                onOpenTools()
                            }
                        }
                    }
                }
            }

            // Recent Conversations
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Conversations", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "New Chat",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.clickable {
                            viewModel.startNewConversation(ChatMode.CHAT)
                            onOpenChat(ChatMode.CHAT)
                        }.padding(8.dp)
                    )
                }
            }

            if (conversations.isEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenChat(ChatMode.CHAT) }
                    ) {
                        Text("Start your first conversation", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tap here or press the glowing microphone orb to chat with SUNU in English, Hindi, or Bengali.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(conversations.take(4), key = { it.id }) { conv ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        onClick = { onOpenConversation(conv.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                conv.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                conv.mode.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (conv.preview.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                conv.preview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Ultra Pro Membership Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f),
                    onClick = onOpenSettings
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SUNU AI ULTRA PRO", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Customize voice, wake phrase, anime character themes & API connections in Control Center.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        borderColor = accent.copy(alpha = 0.4f),
        onClick = onClick
    ) {
        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.height(48.dp).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

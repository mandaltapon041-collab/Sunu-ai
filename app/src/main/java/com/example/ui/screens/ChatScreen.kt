package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatMessage
import com.example.data.ChatMode
import com.example.ui.SunuViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.SunuCharacterAvatar
import com.example.ui.components.SunuVoiceWaveform

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: SunuViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val mode by viewModel.chatMode.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val isLoading by viewModel.isChatLoading.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val charState by viewModel.characterState.collectAsStateWithLifecycle()
    val isListening by viewModel.speechManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.speechManager.isSpeaking.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.speechManager.rmsLevel.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var attachedPdfMime by remember { mutableStateOf<String?>(null) }
    var attachedLabel by remember { mutableStateOf<String?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, streamingText) {
        val total = messages.size + (if (streamingText != null) 1 else 0)
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()?.let { bmp ->
                attachedBitmap = bmp
                attachedPdfBytes = null
                attachedLabel = "Attached photo"
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.readBytesFromUri(uri)?.let { (bytes, mime) ->
                attachedPdfBytes = bytes
                attachedPdfMime = mime
                attachedBitmap = null
                attachedLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Document"
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startVoiceCommand { spoken -> input = spoken; viewModel.sendMessage(spoken) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // Header + compact animated SUNU + controls
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SunuCharacterAvatar(
                    state = charState,
                    size = 46.dp,
                    voiceLevel = rmsLevel,
                    outfitId = profile?.selectedOutfit ?: "obsidian_jacket",
                    showStateBadge = false
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("SUNU", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${mode.label} • ${profile?.preferredLanguage?.uppercase() ?: "EN"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.toggleMute() }) {
                    Icon(
                        if (localPrefs.voiceMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (localPrefs.voiceMuted) "Unmute Voice" else "Mute Voice",
                        tint = if (localPrefs.voiceMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(onClick = { viewModel.startNewConversation(mode) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "New Chat")
                }
                IconButton(onClick = { showHistorySheet = true }) {
                    Icon(Icons.Rounded.History, contentDescription = "Chat History")
                }
            }
        }

        // Mode Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ChatMode.entries) { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { viewModel.setChatMode(m) },
                    label = { Text(m.label) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            if (messages.isEmpty() && streamingText == null && !isLoading) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Ask SUNU anything!", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Try chatting in Hindi, English, or Bengali, uploading a photo or PDF, switching to Companion or Coding mode, or saying \"Call Rahul\" / \"Open Instagram\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    onCopy = { clipboard.setText(AnnotatedString(msg.text)) },
                    onShare = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg.text)
                        }
                        context.startActivity(Intent.createChooser(send, "Share message"))
                    },
                    onEdit = if (msg.role == "user") {
                        {
                            editingMessage = msg
                            editDraft = msg.text
                        }
                    } else null,
                    onSpeak = {
                        viewModel.speechManager.speak(
                            text = msg.text,
                            language = viewModel.currentLanguage(),
                            speed = (profile?.voiceSpeed ?: 1.0).toFloat(),
                            pitch = (profile?.voicePitch ?: 1.05).toFloat(),
                            voiceName = profile?.voiceName ?: "default",
                            muted = false
                        )
                    },
                    onOpenLink = { url ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                )
            }

            if (streamingText != null) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(0.92f),
                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                    ) {
                        Text(streamingText.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            } else if (isLoading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("SUNU is thinking...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            if (!chatError.isNullOrBlank()) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Text(chatError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { viewModel.clearChatError() }) { Text("Dismiss") }
                    }
                }
            }
        }

        if (messages.any { it.role == "model" } && !isLoading) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { viewModel.regenerateLastReply() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Regenerate")
                }
            }
        }

        // Attachment preview pill
        if (attachedBitmap != null || attachedPdfBytes != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (attachedBitmap != null) {
                        Image(
                            bitmap = attachedBitmap!!.asImageBitmap(),
                            contentDescription = "Attached preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        attachedLabel ?: "Attachment",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = { attachedBitmap = null; attachedPdfBytes = null; attachedLabel = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove attachment")
                    }
                }
            }
        }

        if (isListening || isSpeaking) {
            SunuVoiceWaveform(
                level = rmsLevel,
                active = true,
                modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(bottom = 6.dp)
            )
        }

        // Input Composer
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) {
                Icon(Icons.Rounded.Image, contentDescription = "Attach photo", tint = MaterialTheme.colorScheme.secondary)
            }
            IconButton(onClick = {
                docPicker.launch(arrayOf("application/pdf", "text/plain"))
            }) {
                Icon(Icons.Rounded.AttachFile, contentDescription = "Attach PDF or document", tint = MaterialTheme.colorScheme.tertiary)
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Message SUNU...") },
                modifier = Modifier.weight(1f).testTag("chat_input"),
                maxLines = 3,
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = {
                    if (isListening || isSpeaking) {
                        viewModel.stopVoice()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) viewModel.startVoiceCommand { spoken -> input = spoken; viewModel.sendMessage(spoken) }
                        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            ) {
                Icon(
                    if (isListening || isSpeaking) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isListening || isSpeaking) "Stop Voice" else "Voice Input",
                    tint = if (isListening || isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp).testTag("chat_send_button").clickable {
                    if (input.isNotBlank() || attachedBitmap != null || attachedPdfBytes != null) {
                        viewModel.sendMessage(
                            text = input,
                            attachedImage = attachedBitmap,
                            attachedPdfBytes = attachedPdfBytes,
                            attachedPdfMime = attachedPdfMime,
                            attachmentLabel = attachedLabel
                        )
                        input = ""
                        attachedBitmap = null
                        attachedPdfBytes = null
                        attachedLabel = null
                    }
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Conversation History", style = MaterialTheme.typography.titleLarge)
                if (conversations.isEmpty()) {
                    Text("No saved conversations yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    conversations.forEach { conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable {
                                    viewModel.selectConversation(conv.id)
                                    viewModel.setChatMode(ChatMode.fromId(conv.mode))
                                    showHistorySheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(conv.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(conv.preview, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete conversation", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.editUserMessage(msg, editDraft)
                    editingMessage = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onEdit: (() -> Unit)?,
    onSpeak: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(0.9f),
            cornerRadius = 20.dp,
            borderColor = if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
            backgroundAlpha = if (isUser) 0.78f else 0.58f
        ) {
            if (message.attachmentLabel.isNotBlank()) {
                Text(
                    "📎 ${message.attachmentLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(message.text, style = MaterialTheme.typography.bodyLarge)

            if (message.sourceLinks.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Sources:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                message.sourceLinks.forEach { link ->
                    Text(
                        text = link,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenLink(link) }.padding(vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                if (!isUser) {
                    IconButton(onClick = onSpeak) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Read aloud", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                    }
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit message", modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

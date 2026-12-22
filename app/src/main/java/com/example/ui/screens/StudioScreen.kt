package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StudioImageStyle
import com.example.data.SunuCharacterState
import com.example.ui.ImageGenState
import com.example.ui.SunuViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.SunuCharacterAvatar
import com.example.ui.theme.SunuThemePreset
import java.io.File

@Composable
fun StudioScreen(
    viewModel: SunuViewModel,
    initialTab: Int = 0
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp)
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Image AI") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Music AI") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Character") })
        }

        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            0 -> ImageStudioTab(viewModel)
            1 -> MusicStudioTab(viewModel)
            else -> CharacterStudioTab(viewModel)
        }
    }
}

@Composable
private fun ImageStudioTab(viewModel: SunuViewModel) {
    val context = LocalContext.current
    val genState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val gallery by viewModel.studioImages.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(StudioImageStyle.ANIME) }
    var ratio by remember { mutableStateOf("1:1") }
    var editBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let {
                editBitmap = it
                style = StudioImageStyle.EDIT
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
                Text("AI Image Studio", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(if (editBitmap != null) "Describe how to edit this image" else "Describe your anime art, PFP, logo, or wallpaper") },
                    modifier = Modifier.fillMaxWidth().testTag("image_studio_prompt"),
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StudioImageStyle.entries) { s ->
                        FilterChip(
                            selected = style == s,
                            onClick = { style = s },
                            label = { Text(s.label) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("1:1", "3:4", "4:3", "9:16", "16:9")) { r ->
                        FilterChip(
                            selected = ratio == r,
                            onClick = { ratio = r },
                            label = { Text(r) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (editBitmap != null) "Change Photo" else "Edit Photo")
                    }
                    Button(
                        onClick = { viewModel.generateImage(prompt, style, ratio, editBitmap) },
                        enabled = genState !is ImageGenState.Loading,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("generate_image_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate")
                    }
                }
                if (editBitmap != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            bitmap = editBitmap!!.asImageBitmap(),
                            contentDescription = "Source image to edit",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Editing attached photo", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButtonLike("Clear") { editBitmap = null }
                    }
                }
            }
        }

        item {
            when (val s = genState) {
                is ImageGenState.Loading -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Synthesizing image with Gemini (typically 30–60s)...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is ImageGenState.Success -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = s.bitmap.asImageBitmap(),
                        contentDescription = s.prompt,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(s.prompt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is ImageGenState.Error -> GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MaterialTheme.colorScheme.error
                ) {
                    Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                is ImageGenState.Idle -> Unit
            }
        }

        item {
            Text("Saved Gallery (${gallery.size})", style = MaterialTheme.typography.titleLarge)
        }

        items(gallery, key = { it.id }) { item ->
            val file = remember(item.localPath) { if (item.localPath.isNotBlank()) File(item.localPath) else null }
            val bmp = remember(item.localPath) {
                if (file != null && file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = item.prompt,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.prompt, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                        Text("${item.style} • ${item.aspectRatio}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    if (file != null && file.exists()) {
                        IconButton(onClick = {
                            runCatching {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share Image"))
                            }
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share image")
                        }
                    }
                    IconButton(onClick = { viewModel.deleteStudioImage(item) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete image", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicStudioTab(viewModel: SunuViewModel) {
    val lyricsResult by viewModel.lyricsResult.collectAsStateWithLifecycle()
    val isLoading by viewModel.isMusicLoading.collectAsStateWithLifecycle()
    val error by viewModel.musicError.collectAsStateWithLifecycle()
    val tracks by viewModel.savedTracks.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()

    var topic by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Anime Synthwave") }
    var playingTrackId by remember { mutableStateOf<String?>(null) }
    val mediaPlayer = remember { MediaPlayer() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer.stop(); mediaPlayer.release() }
        }
    }

    fun playOrStop(trackId: String, audioUrl: String) {
        if (playingTrackId == trackId) {
            runCatching { mediaPlayer.stop() }
            playingTrackId = null
            return
        }
        runCatching {
            mediaPlayer.reset()
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            mediaPlayer.setDataSource(audioUrl)
            mediaPlayer.setOnPreparedListener { it.start() }
            mediaPlayer.setOnCompletionListener { playingTrackId = null }
            mediaPlayer.prepareAsync()
            playingTrackId = trackId
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("AI Music & Lyrics Studio", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Song idea, theme, or mood") },
                    modifier = Modifier.fillMaxWidth().testTag("music_topic_input")
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Anime Synthwave", "Lo-Fi Chill", "Bollywood Pop", "Bengali Indie", "Cyberpunk EDM")) { s ->
                        FilterChip(selected = style == s, onClick = { style = s }, label = { Text(s) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.generateLyrics(topic, style) },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_lyrics_button")
                ) {
                    if (isLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate Lyrics & Save")
                    }
                }
                if (localPrefs.musicApiEndpoint.isBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Tip: Lyrics are powered by Gemini AI. To render full MP3/audio tracks, add your external Music API endpoint & key in Settings → SUNU Control Center.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        if (!error.isNullOrBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = MaterialTheme.colorScheme.error) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                }
            }
        }

        lyricsResult?.let { (title, lyrics) ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(lyrics, style = MaterialTheme.typography.bodyMedium)
                    if (localPrefs.musicApiEndpoint.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.generateMusicAudio(title, style, lyrics) },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Render Audio via Music API")
                        }
                    }
                }
            }
        }

        item { Text("Saved Music Library (${tracks.size})", style = MaterialTheme.typography.titleLarge) }

        items(tracks, key = { it.id }) { track ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleMedium)
                        Text("${track.style} • ${track.status.replace('_', ' ')}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    if (track.audioUrl.isNotBlank()) {
                        IconButton(onClick = { playOrStop(track.id, track.audioUrl) }) {
                            Icon(
                                if (playingTrackId == track.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or stop track",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.deleteTrack(track.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete track", tint = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(track.lyrics.take(260) + if (track.lyrics.length > 260) "..." else "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CharacterStudioTab(viewModel: SunuViewModel) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val state by viewModel.characterState.collectAsStateWithLifecycle()

    val outfits = listOf(
        "obsidian_jacket" to "Obsidian Tech Jacket",
        "starlight_silver" to "Starlight Silver",
        "sakura_kimono" to "Sakura Cyber Glow"
    )
    val backgrounds = listOf(
        "cyber_sakura" to "Cyber Sakura",
        "neon_tokyo" to "Neon Horizon",
        "violet_nexus" to "Violet Nexus"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SUNU Character Studio", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    SunuCharacterAvatar(
                        state = state,
                        size = 240.dp,
                        outfitId = profile?.selectedOutfit ?: "obsidian_jacket"
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Preview Expression States", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SunuCharacterState.entries) { st ->
                            FilterChip(
                                selected = state == st,
                                onClick = { viewModel.setCharacterState(st) },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Outfit Accent", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(outfits) { (id, label) ->
                        FilterChip(
                            selected = (profile?.selectedOutfit ?: "obsidian_jacket") == id,
                            onClick = { viewModel.updateProfileField(mapOf("selectedOutfit" to id)) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Background Atmosphere", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(backgrounds) { (id, label) ->
                        FilterChip(
                            selected = (profile?.selectedBackground ?: "cyber_sakura") == id,
                            onClick = { viewModel.updateProfileField(mapOf("selectedBackground" to id)) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("App Color Theme", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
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
    }
}

@Composable
private fun TextButtonLike(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = MaterialTheme.colorScheme.secondary,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.clickable(onClick = onClick).padding(8.dp)
    )
}

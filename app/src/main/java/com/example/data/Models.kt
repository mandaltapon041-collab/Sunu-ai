package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SunuCharacterState(val label: String) {
    IDLE("Idle"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    SPEAKING("Speaking"),
    HAPPY("Happy"),
    SURPRISED("Surprised"),
    EXPLAINING("Explaining")
}

enum class SunuLanguage(val code: String, val displayName: String, val nativeName: String, val bcp47: String) {
    EN("en", "English", "English", "en-US"),
    HI("hi", "Hindi", "हिन्दी", "hi-IN"),
    BN("bn", "Bengali", "বাংলা", "bn-IN");

    companion object {
        fun fromCode(code: String): SunuLanguage =
            entries.firstOrNull { it.code == code } ?: EN
    }
}

enum class ChatMode(val id: String, val label: String, val shortHint: String) {
    CHAT("chat", "Chat", "Everyday smart AI"),
    COMPANION("companion", "Companion", "Warm friendly chat"),
    STUDY("study", "Study", "Math, Science & PDFs"),
    CODING("coding", "Coding", "Python & code mentor"),
    SEARCH("search", "Search", "Live web lookup");

    companion object {
        fun fromId(id: String): ChatMode =
            entries.firstOrNull { it.id == id } ?: CHAT
    }
}

enum class StudioImageStyle(val id: String, val label: String, val promptSuffix: String) {
    ANIME("anime", "Anime Art", "modern high-detail anime illustration, vibrant neon lighting, crisp line art"),
    GAMING_PFP("gaming_pfp", "Gaming PFP", "dramatic esports gaming avatar portrait, glowing rim lighting, centered icon framing"),
    LOGO("logo", "Logo", "clean sleek futuristic vector emblem logo, sharp symmetry, dark minimal background"),
    WALLPAPER("wallpaper", "Wallpaper", "ultra detailed atmospheric futuristic anime wallpaper, rich cinematic lighting"),
    EDIT("edit", "Image Edit", "preserve original composition while applying requested edit naturally");

    companion object {
        fun fromId(id: String): StudioImageStyle =
            entries.firstOrNull { it.id == id } ?: ANIME
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Friend",
    val preferredLanguage: String = "en",
    val wakeWord: String = "Hello Maya",
    val companionMode: Boolean = true,
    val selectedOutfit: String = "obsidian_jacket",
    val selectedBackground: String = "cyber_sakura",
    val selectedTheme: String = "obsidian_violet",
    val onboardingCompleted: Boolean = false,
    val voiceSpeed: Double = 1.0,
    val voicePitch: Double = 1.05,
    val voiceName: String = "default",
    val aiProvider: String = "firebase_ai",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val mode: String = "chat",
    val preview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val attachmentType: String = "none",
    val attachmentLabel: String = "",
    val sourceLinks: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "preference",
    val memoryKey: String = "",
    val memoryValue: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedTrack(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val style: String = "",
    val lyrics: String = "",
    val audioUrl: String = "",
    val status: String = "lyrics_ready",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioImageMeta(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val style: String = "anime",
    val aspectRatio: String = "1:1",
    val localPath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WebSearchResult(
    val title: String,
    val snippet: String,
    val url: String
)

data class PendingPhoneAction(
    val type: PhoneActionType,
    val targetName: String,
    val targetDetail: String,
    val messageBody: String = "",
    val packageName: String = "",
    val deepLink: String = ""
)

enum class PhoneActionType {
    CALL,
    SMS,
    OPEN_APP,
    OPEN_REELS,
    OPEN_WHATSAPP_CHAT
}

sealed interface AppUiState<out T> {
    data object Loading : AppUiState<Nothing>
    data class Success<T>(val data: T) : AppUiState<T>
    data class Error(val message: String) : AppUiState<Nothing>
}

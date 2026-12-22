package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ChatMessage
import com.example.data.ChatMode
import com.example.data.Conversation
import com.example.data.LocalControlPrefs
import com.example.data.LocalPreferences
import com.example.data.PendingPhoneAction
import com.example.data.PersonalMemory
import com.example.data.SavedTrack
import com.example.data.StudioImageMeta
import com.example.data.StudioImageStyle
import com.example.data.SunuAiRepository
import com.example.data.SunuCharacterState
import com.example.data.SunuLanguage
import com.example.data.SunuRepository
import com.example.data.UserProfile
import com.example.data.WebSearchResult
import com.example.data.WebSearchService
import com.example.device.PhoneControlManager
import com.example.voice.SunuSpeechManager
import com.example.voice.SunuWakeWordService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "SunuViewModel"

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data object Loading : ImageGenState
    data class Success(val bitmap: Bitmap, val prompt: String) : ImageGenState
    data class Error(val message: String) : ImageGenState
}

@OptIn(ExperimentalCoroutinesApi::class)
class SunuViewModel(
    private val appContext: Context,
    private val uid: String,
    private val defaultDisplayName: String,
    private val repository: SunuRepository,
    private val localPreferences: LocalPreferences,
    private val aiRepository: SunuAiRepository,
    private val searchService: WebSearchService,
    val phoneControl: PhoneControlManager,
    val speechManager: SunuSpeechManager
) : ViewModel() {

    private fun <T> safeFirestoreError(error: Throwable, fallback: T): T {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.e(TAG, "Firestore stream error: ${(fsError ?: error).message}")
        _snackbarMessage.value = (fsError ?: error).message ?: "Cloud sync error"
        return fallback
    }

    val profile: StateFlow<UserProfile?> = repository.observeProfile(uid)
        .catch { emit(safeFirestoreError(it, null)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val localPrefs: StateFlow<LocalControlPrefs> = localPreferences.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalControlPrefs())

    val conversations: StateFlow<List<Conversation>> = repository.observeConversations(uid)
        .catch { emit(safeFirestoreError(it, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val messages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(uid, convId)
                .catch { emit(safeFirestoreError(it, emptyList())) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val memories: StateFlow<List<PersonalMemory>> = repository.observeMemories(uid)
        .catch { emit(safeFirestoreError(it, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedTracks: StateFlow<List<SavedTrack>> = repository.observeTracks(uid)
        .catch { emit(safeFirestoreError(it, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studioImages: StateFlow<List<StudioImageMeta>> = repository.observeStudioImages(uid)
        .catch { emit(safeFirestoreError(it, emptyList())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _chatMode = MutableStateFlow(ChatMode.CHAT)
    val chatMode: StateFlow<ChatMode> = _chatMode.asStateFlow()

    private val _characterState = MutableStateFlow(SunuCharacterState.IDLE)
    val characterState: StateFlow<SunuCharacterState> = _characterState.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _pendingPhoneAction = MutableStateFlow<PendingPhoneAction?>(null)
    val pendingPhoneAction: StateFlow<PendingPhoneAction?> = _pendingPhoneAction.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenState>(ImageGenState.Idle)
    val imageGenState: StateFlow<ImageGenState> = _imageGenState.asStateFlow()

    private val _lyricsResult = MutableStateFlow<Pair<String, String>?>(null)
    val lyricsResult: StateFlow<Pair<String, String>?> = _lyricsResult.asStateFlow()

    private val _isMusicLoading = MutableStateFlow(false)
    val isMusicLoading: StateFlow<Boolean> = _isMusicLoading.asStateFlow()

    private val _musicError = MutableStateFlow<String?>(null)
    val musicError: StateFlow<String?> = _musicError.asStateFlow()

    private val _searchResults = MutableStateFlow<List<WebSearchResult>>(emptyList())
    val searchResults: StateFlow<List<WebSearchResult>> = _searchResults.asStateFlow()

    private val _searchSummary = MutableStateFlow<String?>(null)
    val searchSummary: StateFlow<String?> = _searchSummary.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _toolOutput = MutableStateFlow<String?>(null)
    val toolOutput: StateFlow<String?> = _toolOutput.asStateFlow()

    private val _isToolLoading = MutableStateFlow(false)
    val isToolLoading: StateFlow<Boolean> = _isToolLoading.asStateFlow()

    private var chatJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(defaultDisplayName)
        }
        viewModelScope.launch {
            speechManager.isSpeaking.collect { speaking ->
                if (speaking) {
                    _characterState.value = SunuCharacterState.SPEAKING
                } else if (_characterState.value == SunuCharacterState.SPEAKING) {
                    _characterState.value = SunuCharacterState.IDLE
                }
            }
        }
        viewModelScope.launch {
            speechManager.isListening.collect { listening ->
                if (listening) {
                    _characterState.value = SunuCharacterState.LISTENING
                } else if (_characterState.value == SunuCharacterState.LISTENING && !_isChatLoading.value) {
                    _characterState.value = SunuCharacterState.IDLE
                }
            }
        }
    }

    fun clearSnackbar() { _snackbarMessage.value = null }
    fun clearChatError() { _chatError.value = null }
    fun setCharacterState(state: SunuCharacterState) { _characterState.value = state }
    fun setChatMode(mode: ChatMode) { _chatMode.value = mode }
    fun selectConversation(id: String?) { _activeConversationId.value = id }

    fun currentLanguage(): SunuLanguage =
        SunuLanguage.fromCode(profile.value?.preferredLanguage ?: "en")

    fun startNewConversation(mode: ChatMode = _chatMode.value) {
        _chatMode.value = mode
        _activeConversationId.value = null
        _chatError.value = null
        _streamingText.value = null
    }

    fun updateProfileField(fields: Map<String, Any>) {
        viewModelScope.launch {
            val res = repository.updateProfile(fields)
            if (res.isFailure) {
                _snackbarMessage.value = res.exceptionOrNull()?.message ?: "Failed to save setting"
            }
        }
    }

    fun completeOnboarding(
        preferredLanguage: String,
        aiProvider: String,
        wakeWord: String,
        customEndpoint: String,
        customKey: String,
        customModel: String
    ) {
        viewModelScope.launch {
            localPreferences.setWakeWordPhrase(wakeWord)
            localPreferences.setCustomAiConfig(customEndpoint, customKey, customModel)
            localPreferences.setLocalOnboardingDone(true)
            val res = repository.updateProfile(
                mapOf(
                    "preferredLanguage" to preferredLanguage,
                    "aiProvider" to aiProvider,
                    "wakeWord" to wakeWord.trim().ifBlank { "Hello Maya" }.take(40),
                    "onboardingCompleted" to true
                )
            )
            if (res.isFailure) {
                _snackbarMessage.value = res.exceptionOrNull()?.message ?: "Could not save onboarding"
            }
            _characterState.value = SunuCharacterState.HAPPY
        }
    }

    // --- Voice & Wake Word ---

    fun startVoiceCommand(onTranscriptReady: ((String) -> Unit)? = null) {
        _characterState.value = SunuCharacterState.LISTENING
        speechManager.startListening(
            language = currentLanguage(),
            onFinalResult = { spoken ->
                _characterState.value = SunuCharacterState.THINKING
                if (onTranscriptReady != null) {
                    onTranscriptReady(spoken)
                } else {
                    sendMessage(spoken)
                }
            },
            onError = { err ->
                _characterState.value = SunuCharacterState.IDLE
                _snackbarMessage.value = err
            }
        )
    }

    fun stopVoice() {
        speechManager.stopListening()
        speechManager.stopSpeaking()
        _characterState.value = SunuCharacterState.IDLE
    }

    fun toggleMute() {
        viewModelScope.launch {
            val next = !localPrefs.value.voiceMuted
            localPreferences.setVoiceMuted(next)
            if (next) speechManager.stopSpeaking()
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { localPreferences.setAutoSpeak(enabled) }
    }

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch { localPreferences.setMemoryEnabled(enabled) }
    }

    fun saveMusicApiConfig(endpoint: String, key: String) {
        viewModelScope.launch {
            localPreferences.setMusicApiConfig(endpoint, key)
            _snackbarMessage.value = "Music API settings saved securely on device."
        }
    }

    fun saveCustomAiConfig(endpoint: String, key: String, model: String) {
        viewModelScope.launch {
            localPreferences.setCustomAiConfig(endpoint, key, model)
            _snackbarMessage.value = "AI configuration saved securely on device."
        }
    }

    fun toggleWakeWordService(enabled: Boolean) {
        viewModelScope.launch {
            localPreferences.setWakeWordEnabled(enabled)
            val phrase = profile.value?.wakeWord ?: localPrefs.value.wakeWordPhrase
            if (enabled) {
                SunuWakeWordService.start(appContext, phrase, currentLanguage().bcp47)
                _snackbarMessage.value = "Wake-word listening started for \"$phrase\"."
            } else {
                SunuWakeWordService.stop(appContext)
                _snackbarMessage.value = "Wake-word listening stopped."
            }
        }
    }

    fun onWakePhraseActivated() {
        _characterState.value = SunuCharacterState.HAPPY
        val p = profile.value
        val greeting = when (currentLanguage()) {
            SunuLanguage.HI -> "जी, मैं सुन रही हूँ! बताइए क्या मदद करूँ?"
            SunuLanguage.BN -> "হ্যাঁ, আমি শুনছি! বলো কী সাহায্য করব?"
            SunuLanguage.EN -> "Yes, I'm listening! How can I help you?"
        }
        speechManager.speak(
            text = greeting,
            language = currentLanguage(),
            speed = (p?.voiceSpeed ?: 1.0).toFloat(),
            pitch = (p?.voicePitch ?: 1.05).toFloat(),
            voiceName = p?.voiceName ?: "default",
            muted = localPrefs.value.voiceMuted
        )
    }

    // --- Phone Control ---

    fun tryParsePhoneCommand(command: String): Boolean {
        val action = phoneControl.parseCommand(command) ?: return false
        _characterState.value = SunuCharacterState.SURPRISED
        _pendingPhoneAction.value = action
        return true
    }

    fun confirmPhoneAction() {
        val action = _pendingPhoneAction.value ?: return
        _pendingPhoneAction.value = null
        val res = phoneControl.executeConfirmedAction(action)
        _snackbarMessage.value = res.getOrElse { it.message ?: "Unable to perform action" }
        _characterState.value = SunuCharacterState.HAPPY
    }

    fun dismissPhoneAction() {
        _pendingPhoneAction.value = null
        _characterState.value = SunuCharacterState.IDLE
    }

    // --- Chat ---

    fun sendMessage(
        text: String,
        attachedImage: Bitmap? = null,
        attachedPdfBytes: ByteArray? = null,
        attachedPdfMime: String? = null,
        attachmentLabel: String? = null,
        checkPhoneCommand: Boolean = true
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachedImage == null && attachedPdfBytes == null) return

        // Intercept explicit phone control commands for confirmation first
        if (checkPhoneCommand && attachedImage == null && attachedPdfBytes == null && tryParsePhoneCommand(trimmed)) {
            return
        }

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            _isChatLoading.value = true
            _chatError.value = null
            _streamingText.value = null
            _characterState.value = SunuCharacterState.THINKING

            try {
                val activeProfile = profile.value
                val mode = _chatMode.value
                val convId = _activeConversationId.value ?: run {
                    val created = repository.createConversation(
                        title = trimmed.take(40).ifBlank { "New Conversation" },
                        mode = mode.id,
                        preview = trimmed.take(120)
                    )
                    val newId = created.getOrThrow()
                    _activeConversationId.value = newId
                    newId
                }

                val attachType = when {
                    attachedImage != null -> "image"
                    attachedPdfBytes != null -> "pdf"
                    mode == ChatMode.SEARCH -> "search"
                    else -> "none"
                }

                val userMsgText = trimmed.ifBlank {
                    when (attachType) {
                        "image" -> "Please analyze this image."
                        "pdf" -> "Please summarize this document."
                        else -> "Hello"
                    }
                }

                val historySnapshot = messages.value
                repository.addMessage(
                    conversationId = convId,
                    role = "user",
                    text = userMsgText,
                    attachmentType = attachType,
                    attachmentLabel = attachmentLabel
                )

                var searchLinks = emptyList<String>()
                var searchContext: String? = null
                if (mode == ChatMode.SEARCH) {
                    val hits = searchService.search(userMsgText)
                    searchLinks = hits.map { it.url }
                    searchContext = searchService.formatForPrompt(hits)
                }

                val finalBuffer = StringBuilder()
                aiRepository.streamChatReply(
                    historyMessages = historySnapshot,
                    userPrompt = userMsgText,
                    language = currentLanguage(),
                    mode = mode,
                    companionMode = activeProfile?.companionMode ?: true,
                    memories = memories.value,
                    memoryEnabled = localPrefs.value.memoryEnabled,
                    displayName = activeProfile?.displayName ?: defaultDisplayName,
                    attachedImage = attachedImage,
                    attachedPdfBytes = attachedPdfBytes,
                    attachedPdfMime = attachedPdfMime,
                    searchContext = searchContext,
                    aiProvider = activeProfile?.aiProvider ?: "firebase_ai",
                    localPrefs = localPrefs.value
                ).collect { partial ->
                    finalBuffer.clear()
                    finalBuffer.append(partial)
                    _streamingText.value = partial
                    if (_characterState.value == SunuCharacterState.THINKING) {
                        _characterState.value = SunuCharacterState.EXPLAINING
                    }
                }

                val replyText = finalBuffer.toString().trim()
                if (replyText.isNotEmpty()) {
                    repository.addMessage(
                        conversationId = convId,
                        role = "model",
                        text = replyText,
                        attachmentType = if (searchLinks.isNotEmpty()) "search" else "none",
                        attachmentLabel = if (searchLinks.isNotEmpty()) "${searchLinks.size} web sources" else null,
                        sourceLinks = searchLinks
                    )
                    if (localPrefs.value.autoSpeakReplies && !localPrefs.value.voiceMuted) {
                        speechManager.speak(
                            text = replyText,
                            language = currentLanguage(),
                            speed = (activeProfile?.voiceSpeed ?: 1.0).toFloat(),
                            pitch = (activeProfile?.voicePitch ?: 1.05).toFloat(),
                            voiceName = activeProfile?.voiceName ?: "default",
                            muted = localPrefs.value.voiceMuted
                        )
                    } else {
                        _characterState.value = SunuCharacterState.HAPPY
                    }
                }
                _streamingText.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat error", e)
                _chatError.value = e.localizedMessage ?: "Failed to get a response from SUNU."
                _streamingText.value = null
                _characterState.value = SunuCharacterState.IDLE
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun editUserMessage(message: ChatMessage, newText: String) {
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            val res = repository.updateMessageText(convId, message.id, newText)
            if (res.isFailure) {
                _snackbarMessage.value = res.exceptionOrNull()?.message ?: "Could not update message"
            }
        }
    }

    fun regenerateLastReply() {
        val convId = _activeConversationId.value ?: return
        val list = messages.value
        val lastUser = list.lastOrNull { it.role == "user" } ?: return
        val lastModel = list.lastOrNull()
        viewModelScope.launch {
            if (lastModel != null && lastModel.role == "model") {
                repository.deleteMessage(convId, lastModel.id)
            }
            sendMessage(lastUser.text, checkPhoneCommand = false)
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == id) _activeConversationId.value = null
            repository.deleteConversation(id)
        }
    }

    fun clearAllChats() {
        viewModelScope.launch {
            _activeConversationId.value = null
            val res = repository.clearAllConversations()
            _snackbarMessage.value = if (res.isSuccess) "Chat history cleared." else "Failed to clear history."
        }
    }

    // --- Image Studio ---

    fun generateImage(prompt: String, style: StudioImageStyle, aspectRatio: String, editBitmap: Bitmap? = null) {
        if (prompt.isBlank()) {
            _imageGenState.value = ImageGenState.Error("Please enter a creative prompt first.")
            return
        }
        viewModelScope.launch {
            _imageGenState.value = ImageGenState.Loading
            _characterState.value = SunuCharacterState.THINKING
            try {
                val bitmap = aiRepository.generateStudioImage(prompt, style, aspectRatio, editBitmap)
                val path = aiRepository.saveBitmapToGallery(bitmap)
                repository.saveStudioImageMeta(prompt, style.id, aspectRatio, path)
                _imageGenState.value = ImageGenState.Success(bitmap, prompt)
                _characterState.value = SunuCharacterState.HAPPY
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image Studio error", e)
                _imageGenState.value = ImageGenState.Error(e.localizedMessage ?: "Image generation failed.")
                _characterState.value = SunuCharacterState.IDLE
            }
        }
    }

    fun deleteStudioImage(item: StudioImageMeta) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (item.localPath.isNotBlank()) runCatching { java.io.File(item.localPath).delete() }
            }
            repository.deleteStudioImageMeta(item.id)
        }
    }

    // --- Music Studio ---

    fun generateLyrics(topic: String, style: String) {
        if (topic.isBlank()) {
            _musicError.value = "Describe your song mood or topic first."
            return
        }
        viewModelScope.launch {
            _isMusicLoading.value = true
            _musicError.value = null
            _characterState.value = SunuCharacterState.THINKING
            try {
                val (title, lyrics) = aiRepository.generateLyrics(topic, style, currentLanguage())
                _lyricsResult.value = title to lyrics
                repository.saveTrack(title, style, lyrics, null)
                _characterState.value = SunuCharacterState.HAPPY
                _snackbarMessage.value = "Lyrics saved to your Music Library!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lyrics error", e)
                _musicError.value = e.localizedMessage ?: "Lyrics generation failed."
                _characterState.value = SunuCharacterState.IDLE
            } finally {
                _isMusicLoading.value = false
            }
        }
    }

    fun generateMusicAudio(title: String, style: String, lyrics: String) {
        viewModelScope.launch {
            _isMusicLoading.value = true
            _musicError.value = null
            try {
                val url = aiRepository.requestExternalMusicAudio(
                    endpoint = localPrefs.value.musicApiEndpoint,
                    apiKey = localPrefs.value.musicApiKey,
                    title = title,
                    style = style,
                    lyrics = lyrics
                )
                repository.saveTrack(title, style, lyrics, url)
                _snackbarMessage.value = "Audio track generated and saved!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _musicError.value = e.localizedMessage ?: "Music API call failed."
            } finally {
                _isMusicLoading.value = false
            }
        }
    }

    fun deleteTrack(trackId: String) {
        viewModelScope.launch { repository.deleteTrack(trackId) }
    }

    // --- Tools: Web Search & Study/Coding ---

    fun runWebSearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isSearching.value = true
            _searchSummary.value = null
            _characterState.value = SunuCharacterState.THINKING
            try {
                val results = searchService.search(query)
                _searchResults.value = results
                if (results.isEmpty()) {
                    _searchSummary.value = "No live instant results found for \"$query\". Try broader keywords."
                } else {
                    val contextStr = searchService.formatForPrompt(results)
                    val summary = aiRepository.runStudyTool(
                        toolTitle = "Web Search Summary",
                        userInput = "Summarize these live results concisely for \"$query\":\n$contextStr",
                        language = currentLanguage()
                    )
                    _searchSummary.value = summary
                }
                _characterState.value = SunuCharacterState.EXPLAINING
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _searchSummary.value = "Search error: ${e.localizedMessage ?: "Unable to fetch results"}"
                _characterState.value = SunuCharacterState.IDLE
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun runStudyTool(title: String, input: String, pdfBytes: ByteArray? = null, pdfMime: String? = null) {
        if (input.isBlank() && pdfBytes == null) return
        viewModelScope.launch {
            _isToolLoading.value = true
            _toolOutput.value = null
            _characterState.value = SunuCharacterState.THINKING
            try {
                val output = aiRepository.runStudyTool(title, input.ifBlank { "Summarize this PDF document clearly." }, currentLanguage(), pdfBytes, pdfMime)
                _toolOutput.value = output
                _characterState.value = SunuCharacterState.EXPLAINING
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toolOutput.value = "Error: ${e.localizedMessage ?: "Tool failed"}"
                _characterState.value = SunuCharacterState.IDLE
            } finally {
                _isToolLoading.value = false
            }
        }
    }

    // --- Memories ---

    fun saveMemory(category: String, key: String, value: String, existingId: String? = null) {
        viewModelScope.launch {
            val res = repository.saveMemory(category, key, value, existingId)
            _snackbarMessage.value = if (res.isSuccess) "Saved to SUNU Memory." else res.exceptionOrNull()?.message ?: "Save failed"
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun readBytesFromUri(uri: Uri, maxBytes: Int = 18 * 1024 * 1024): Pair<ByteArray, String>? = runCatching {
        val mime = appContext.contentResolver.getType(uri) ?: "application/pdf"
        val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.size > maxBytes) {
            _snackbarMessage.value = "File must be smaller than 18 MB."
            return null
        }
        bytes to mime
    }.getOrNull()

    override fun onCleared() {
        speechManager.release()
        super.onCleared()
    }

    companion object {
        fun provideFactory(
            context: Context,
            uid: String,
            defaultDisplayName: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appCtx = context.applicationContext
                SunuViewModel(
                    appContext = appCtx,
                    uid = uid,
                    defaultDisplayName = defaultDisplayName,
                    repository = SunuRepository(appCtx),
                    localPreferences = LocalPreferences(appCtx),
                    aiRepository = SunuAiRepository(appCtx),
                    searchService = WebSearchService(),
                    phoneControl = PhoneControlManager(appCtx),
                    speechManager = SunuSpeechManager(appCtx)
                )
            }
        }
    }
}

package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "SunuAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class SunuAiRepository(private val appContext: Context) {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private fun buildSystemPrompt(
        language: SunuLanguage,
        mode: ChatMode,
        companionMode: Boolean,
        memories: List<PersonalMemory>,
        memoryEnabled: Boolean,
        displayName: String
    ): String {
        val langInstruction = when (language) {
            SunuLanguage.EN -> "Respond naturally in clear, warm English."
            SunuLanguage.HI -> "Respond naturally in friendly, modern Hindi (Devanagari script or conversational Hinglish if user writes Hinglish)."
            SunuLanguage.BN -> "Respond naturally in warm, fluent Bengali (বাংলা script, matching user's tone)."
        }

        val modeInstruction = when (mode) {
            ChatMode.COMPANION -> "You are in Companion Mode: be especially warm, supportive, playful, caring, and uplifting like a trusted anime companion friend. Never pretend to be a real human romantic partner."
            ChatMode.STUDY -> "You are in Study Mode: explain Mathematics, Science, Homework, Translations, and PDF/Document summaries step by step with clarity and examples."
            ChatMode.CODING -> "You are in Coding Mode: act as an expert Python and software programming mentor. Provide clean, well-formatted code blocks, clear explanations, and debugging help."
            ChatMode.SEARCH -> "You are in Web Search synthesis mode: accurately summarize the provided live web search results with clear takeaways and cite source numbers."
            ChatMode.CHAT -> "Help the user with everyday questions, jokes, storytelling, ideas, and friendly conversation."
        }

        val memoryBlock = if (memoryEnabled && memories.isNotEmpty()) {
            val lines = memories.take(15).joinToString("\n") { "- ${it.memoryKey}: ${it.memoryValue}" }
            "\nUser-approved personal memory to respect naturally:\n$lines"
        } else ""

        return """
            You are SUNU (from SUNU AI ULTRA PRO), a friendly, intelligent, caring female-presenting anime-inspired AI assistant companion with silver-white hair, blue-violet eyes, and purple futuristic headphones.
            The user's preferred name is $displayName.
            Personality: Warm, bright, encouraging, witty, respectful, and genuinely helpful.
            Never claim unsupported hardware actions. Keep answers concise, well-structured, and easy to read aloud unless asked for depth.
            $langInstruction
            $modeInstruction
            ${if (companionMode) "Keep a gentle, affectionate, friendly companion vibe without pretending to be a real romantic partner." else ""}
            $memoryBlock
        """.trimIndent()
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val defaultImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamChatReply(
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        language: SunuLanguage,
        mode: ChatMode,
        companionMode: Boolean,
        memories: List<PersonalMemory>,
        memoryEnabled: Boolean,
        displayName: String,
        attachedImage: Bitmap? = null,
        attachedPdfBytes: ByteArray? = null,
        attachedPdfMime: String? = null,
        searchContext: String? = null,
        aiProvider: String = "firebase_ai",
        localPrefs: LocalControlPrefs = LocalControlPrefs()
    ): Flow<String> = flow {
        val systemPrompt = buildSystemPrompt(language, mode, companionMode, memories, memoryEnabled, displayName)
        val composedPrompt = buildString {
            if (!searchContext.isNullOrBlank()) {
                append("Live web search results:\n")
                append(searchContext)
                append("\n\nUser question: ")
            }
            append(userPrompt)
        }

        // Optional user-configured external OpenAI-compatible provider (only when explicitly chosen & configured)
        if (aiProvider == "custom_openai" &&
            localPrefs.customAiEndpoint.isNotBlank() &&
            localPrefs.customAiApiKey.isNotBlank() &&
            attachedImage == null &&
            attachedPdfBytes == null
        ) {
            val reply = callCustomOpenAiEndpoint(
                endpoint = localPrefs.customAiEndpoint,
                apiKey = localPrefs.customAiApiKey,
                modelName = localPrefs.customAiModel.ifBlank { "gpt-4o-mini" },
                systemPrompt = systemPrompt,
                history = historyMessages,
                userPrompt = composedPrompt
            )
            emit(reply)
            return@flow
        }

        val primary = createModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        val fallback = createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)

        val historyContent = historyMessages.takeLast(14).map { msg ->
            content(if (msg.role == "model") "model" else "user") { text(msg.text) }
        }

        val messageContent: Content = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            if (attachedPdfBytes != null && !attachedPdfMime.isNullOrBlank()) {
                inlineData(attachedPdfBytes, attachedPdfMime)
            }
            text(composedPrompt)
        }

        val accumulated = StringBuilder()
        var succeeded = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primary.startChat(history = historyContent)
                chat.sendMessageStream(messageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                succeeded = accumulated.isNotEmpty()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary stream timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e) || accumulated.isNotEmpty()) throw e
            Log.w(TAG, "Primary stream transient error; falling back", e)
        }

        if (!succeeded) {
            accumulated.clear()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallback.startChat(history = historyContent)
                chat.sendMessageStream(messageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException("Model returned an empty response.")
        }
    }

    private suspend fun callCustomOpenAiEndpoint(
        endpoint: String,
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(12).forEach { msg ->
                put(
                    JSONObject()
                        .put("role", if (msg.role == "model") "assistant" else "user")
                        .put("content", msg.text)
                )
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val bodyJson = JSONObject()
            .put("model", modelName)
            .put("messages", messages)
            .toString()

        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Custom AI provider returned HTTP ${resp.code}: ${raw.take(200)}")
            }
            val root = JSONObject(raw)
            val content = root.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
            if (content.isBlank()) throw IllegalStateException("Custom AI provider returned empty content.")
            content
        }
    }

    suspend fun generateStudioImage(
        prompt: String,
        style: StudioImageStyle,
        aspectRatio: String,
        inputBitmap: Bitmap? = null
    ): Bitmap {
        val fullPrompt = if (inputBitmap != null) {
            "Edit this image: $prompt. Style guidance: ${style.promptSuffix}"
        } else {
            "$prompt, ${style.promptSuffix}"
        }

        val model = try {
            val mappedRatio = when (aspectRatio) {
                "16:9" -> AspectRatio.LANDSCAPE_16x9
                "9:16" -> AspectRatio.PORTRAIT_9x16
                "3:4" -> AspectRatio.PORTRAIT_3x4
                "4:3" -> AspectRatio.LANDSCAPE_4x3
                else -> AspectRatio.SQUARE_1x1
            }
            Firebase.ai.generativeModel(
                modelName = "gemini-nano-banana-2.1",
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(mappedRatio)
                        .setImageSize(ImageSize.SIZE_1K)
                        .build()
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "Falling back to default image model config", e)
            defaultImageModel
        }

        val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (inputBitmap != null) {
                model.generateContent(
                    content {
                        image(inputBitmap)
                        text(fullPrompt)
                    }
                )
            } else {
                model.generateContent(fullPrompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }

        return bitmap ?: throw IllegalStateException(
            "No image was returned by the model. Note: Gemini image generation requires the Firebase Blaze billing plan."
        )
    }

    suspend fun saveBitmapToGallery(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val dir = File(appContext.filesDir, "sunu_gallery")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "sunu_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        file.absolutePath
    }

    suspend fun generateLyrics(
        topic: String,
        style: String,
        language: SunuLanguage
    ): Pair<String, String> {
        val sys = "You are a talented anime & pop songwriter for SUNU AI Music Studio. Write original, emotional, rhythmic song lyrics in ${language.displayName}. Return first line as 'TITLE: <song title>' followed by clean structured sections [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro]."
        val primary = createModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)

        val prompt = "Write original song lyrics about: $topic\nMusic Style: $style"
        val raw = runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString().trim()
        }
        if (raw.isBlank()) throw IllegalStateException("Lyrics generation returned empty output.")

        val lines = raw.lines()
        val firstLine = lines.firstOrNull().orEmpty()
        val title = if (firstLine.startsWith("TITLE:", ignoreCase = true)) {
            firstLine.substringAfter(":").trim().ifBlank { topic.take(40) }
        } else {
            topic.take(40).ifBlank { "Sunu Song" }
        }
        val lyrics = if (firstLine.startsWith("TITLE:", ignoreCase = true)) {
            lines.drop(1).joinToString("\n").trim()
        } else raw
        return title to lyrics
    }

    suspend fun requestExternalMusicAudio(
        endpoint: String,
        apiKey: String,
        title: String,
        style: String,
        lyrics: String
    ): String = withContext(Dispatchers.IO) {
        require(endpoint.isNotBlank() && apiKey.isNotBlank()) {
            "Configure your external Music Generation API endpoint and key in SUNU Control Center first."
        }
        val body = JSONObject()
            .put("title", title)
            .put("style", style)
            .put("prompt", lyrics.take(1500))
            .toString()
        val req = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Music API returned HTTP ${resp.code}: ${raw.take(200)}")
            }
            val json = JSONObject(raw)
            val audioUrl = json.optString("audio_url").ifBlank {
                json.optString("audioUrl").ifBlank {
                    json.optString("url")
                }
            }
            if (audioUrl.isBlank()) {
                throw IllegalStateException("Music API responded without an audio_url field.")
            }
            audioUrl
        }
    }

    suspend fun runStudyTool(
        toolTitle: String,
        userInput: String,
        language: SunuLanguage,
        pdfBytes: ByteArray? = null,
        pdfMime: String? = null
    ): String {
        val sys = "You are SUNU AI Study & Coding Mentor. Task: $toolTitle. Respond clearly in ${language.displayName} with structured headings, step-by-step reasoning, and clean code blocks when relevant."
        val primary = createModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)

        val promptContent = content {
            if (pdfBytes != null && !pdfMime.isNullOrBlank()) {
                inlineData(pdfBytes, pdfMime)
            }
            text(userInput)
        }
        val output = runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString().trim()
        }
        if (output.isBlank()) throw IllegalStateException("Empty response from AI.")
        return output
    }
}

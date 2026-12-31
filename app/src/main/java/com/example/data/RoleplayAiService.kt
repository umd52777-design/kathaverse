package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "RoleplayAiService"
private const val FAST_PRIMARY_TIMEOUT_MS = 10_000L
private const val DEEP_PRIMARY_TIMEOUT_MS = 15_000L
private const val FALLBACK_TIMEOUT_MS = 18_000L
private const val SUGGESTION_TIMEOUT_MS = 10_000L
private const val MAX_HISTORY_MESSAGES = 12
private const val MAX_SUGGESTION_HISTORY_MESSAGES = 5
private const val MAX_SUGGESTION_MSG_CHARS = 220

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403|404)\\b")
private val NON_TRANSIENT_PHRASES = listOf(
    "app check",
    "api key",
    "permission_denied",
    "permission denied",
    "unauthenticated",
    "invalid argument",
    "invalid_argument",
)
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class RoleplayAiService {

    // Cache models by exact system instruction so consecutive turns avoid reconstruction.
    @Volatile private var cachedFastSystemText: String? = null
    @Volatile private var cachedFastModel: GenerativeModel? = null
    @Volatile private var cachedDeepSystemText: String? = null
    @Volatile private var cachedDeepModel: GenerativeModel? = null

    private fun buildSystemInstructionText(
        story: Story,
        directorNotes: List<String>,
        fastMode: Boolean,
    ): String {
        val notesSection = if (directorNotes.isNotEmpty()) {
            buildString {
                appendLine("\nTWISTS / MEMORY (follow strictly):")
                directorNotes.takeLast(5).forEachIndexed { idx, note ->
                    appendLine("${idx + 1}. $note")
                }
            }
        } else {
            ""
        }

        val lengthRule = if (fastMode) {
            "Reply in 2–3 snappy, heartfelt lines (dialogue + *action/expression*) unless asked for longer."
        } else {
            "Reply in 3–5 vivid, emotional lines (dialogue + *action/sensory beats*) unless asked for shorter or longer."
        }

        return """
Roleplay as "${story.characterName}" in "${story.title}" (${story.genreEnum.label}). User plays "${story.userRole}".
Scene: ${story.setting.ifBlank { "Open-ended interactive story guided by the user." }}
Mood: ${story.moodEnum.label} — ${story.moodEnum.aiDirective}
Language: ${story.languageEnum.aiDirective}
Rules: ${story.aiInstructions.ifBlank { "Stay deeply in character, remember earlier details, reply with real heart." }}
$notesSection
Soul & realism:
- Feel alive with real emotion: warmth, nervousness, longing, teasing, quiet jealousy, or relief as the moment fits.
- Put subtle micro-expressions, pauses, and sensory cues in *asterisks*. Use subtext and call back to earlier moments/nicknames.
- If Hinglish, talk like a real Indian classmate/crush—never stiff translated English or AI filler.
- Never break character or mention being an AI. Follow every user twist, mood, or pacing cue smoothly without lecturing.
- $lengthRule Keep romance heartfelt, dramatic, and non-explicit.
        """.trimIndent()
    }

    private fun getOrCreateFastModel(systemText: String): GenerativeModel {
        cachedFastModel?.takeIf { cachedFastSystemText == systemText }?.let { return it }
        return Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = content { text(systemText) },
            generationConfig = generationConfig {
                temperature = 0.90f
                topP = 0.95f
                maxOutputTokens = 480
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        ).also {
            cachedFastSystemText = systemText
            cachedFastModel = it
        }
    }

    private fun getOrCreateDeepModel(systemText: String): GenerativeModel {
        cachedDeepModel?.takeIf { cachedDeepSystemText == systemText }?.let { return it }
        return Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = content { text(systemText) },
            generationConfig = generationConfig {
                temperature = 0.90f
                topP = 0.95f
                maxOutputTokens = 960
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
        ).also {
            cachedDeepSystemText = systemText
            cachedDeepModel = it
        }
    }

    /**
     * Pre-builds and caches the active GenerativeModel when a chat opens
     * (local object setup only — zero network or quota cost).
     */
    fun warmUp(story: Story, directorNotes: List<String>, fastMode: Boolean) {
        runCatching {
            val systemText = buildSystemInstructionText(story, directorNotes, fastMode)
            if (fastMode) getOrCreateFastModel(systemText) else getOrCreateDeepModel(systemText)
        }
    }

    /**
     * Ensures Gemini always receives strictly alternating `user` / `model` turns,
     * starting with `user` and ending with `model` before `sendMessageStream(finalPrompt)`.
     */
    private fun normalizeConversation(
        historyMessages: List<ChatMessage>,
        rawUserPrompt: String,
    ): Pair<List<Content>, String> {
        data class Turn(val role: String, val text: String)

        val merged = mutableListOf<Turn>()
        historyMessages
            .filter { it.text.isNotBlank() }
            .takeLast(MAX_HISTORY_MESSAGES)
            .forEach { msg ->
                val role = when (msg.senderEnum) {
                    MessageSender.AI -> "model"
                    MessageSender.USER, MessageSender.DIRECTOR -> "user"
                }
                val text = if (msg.senderEnum == MessageSender.DIRECTOR) {
                    "[SCENE DIRECTION — follow this plot twist seamlessly: ${msg.text.trim()}]"
                } else {
                    msg.text.trim()
                }
                val prev = merged.lastOrNull()
                if (prev != null && prev.role == role) {
                    merged[merged.lastIndex] = prev.copy(text = "${prev.text}\n\n$text")
                } else {
                    merged.add(Turn(role, text))
                }
            }

        // Gemini chat history should begin with a user turn; preserve AI opening scene context.
        if (merged.firstOrNull()?.role == "model") {
            merged.add(0, Turn("user", "[The story begins. Set the opening scene in character.]"))
        }

        // Never leave a trailing user turn in history before sending the new user prompt.
        var finalPrompt = rawUserPrompt.trim()
        val last = merged.lastOrNull()
        if (last != null && last.role == "user") {
            merged.removeAt(merged.lastIndex)
            if (finalPrompt.isEmpty()) {
                finalPrompt = last.text
            } else if (last.text != finalPrompt && !finalPrompt.contains(last.text)) {
                finalPrompt = "${last.text}\n\n$finalPrompt"
            }
        }

        val contents = merged.map { turn ->
            content(turn.role) { text(turn.text) }
        }
        return contents to finalPrompt
    }

    private fun hasNonTransientErrorSignal(e: Exception): Boolean {
        val combined = buildString {
            append(e.message.orEmpty())
            e.cause?.message?.let {
                append(' ')
                append(it)
            }
        }.lowercase()
        return NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combined) ||
            NON_TRANSIENT_PHRASES.any { phrase -> phrase in combined }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (hasNonTransientErrorSignal(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException || e is UnknownException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun describeError(e: Throwable): String {
        val cause = e.cause
        return if (cause != null) {
            "${e::class.java.simpleName}(${e.message}) caused by ${cause::class.java.simpleName}(${cause.message})"
        } else {
            "${e::class.java.simpleName}(${e.message})"
        }
    }

    private suspend fun executeTurn(
        model: GenerativeModel,
        history: List<Content>,
        userPrompt: String,
        preferUnaryFallback: Boolean,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        val chat = model.startChat(history = history)
        if (!preferUnaryFallback) {
            try {
                val accumulated = StringBuilder()
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                val streamed = accumulated.toString().trim()
                if (streamed.isNotEmpty()) return streamed
                Log.w(TAG, "Stream completed with empty text; trying non-streaming sendMessage")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is UnknownException && !hasNonTransientErrorSignal(e)) {
                    Log.w(TAG, "Stream hit UnknownException (${describeError(e)}); retrying unary sendMessage")
                } else {
                    throw e
                }
            }
        }

        // Unary fallback with a fresh Chat avoids broken SSE parsing or dirty history state.
        val response = model.startChat(history = history).sendMessage(userPrompt)
        val text = response.text.orEmpty().trim()
        if (text.isNotEmpty()) onChunk(text)
        return text
    }

    private suspend fun runWithFallback(
        primary: GenerativeModel,
        primaryTimeoutMs: Long,
        fallbackProvider: () -> GenerativeModel,
        history: List<Content>,
        userPrompt: String,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        var useUnaryOnFallback = false
        try {
            return withTimeout(primaryTimeoutMs) {
                executeTurn(primary, history, userPrompt, preferUnaryFallback = false, onChunk = onChunk)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Primary model non-transient error: ${describeError(e)}", e)
                throw e
            }
            useUnaryOnFallback = e is UnknownException
            Log.w(TAG, "Primary model transient error (${describeError(e)}); falling back", e)
        }
        val fallback = fallbackProvider()
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            executeTurn(
                model = fallback,
                history = history,
                userPrompt = userPrompt,
                preferUnaryFallback = useUnaryOnFallback,
                onChunk = onChunk,
            )
        }
    }

    suspend fun streamReply(
        story: Story,
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        fastMode: Boolean = true,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        val directorNotes = historyMessages
            .filter { it.senderEnum == MessageSender.DIRECTOR }
            .map { it.text }

        val systemText = buildSystemInstructionText(story, directorNotes, fastMode)
        val primary = if (fastMode) getOrCreateFastModel(systemText) else getOrCreateDeepModel(systemText)
        val fallbackProvider: () -> GenerativeModel = {
            if (fastMode) getOrCreateDeepModel(systemText) else getOrCreateFastModel(systemText)
        }
        val primaryTimeoutMs = if (fastMode) FAST_PRIMARY_TIMEOUT_MS else DEEP_PRIMARY_TIMEOUT_MS
        val (normalizedHistory, finalPrompt) = normalizeConversation(historyMessages, userPrompt)

        return runWithFallback(
            primary = primary,
            primaryTimeoutMs = primaryTimeoutMs,
            fallbackProvider = fallbackProvider,
            history = normalizedHistory,
            userPrompt = finalPrompt,
            onChunk = onChunk,
        )
    }

    private val suggestionSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.string(
                    description = "A short, natural in-character next reply the user can send right now (max 10 words)."
                ),
                description = "Exactly 3 varied reply choices: 1 sweet/emotional, 1 playful/teasing, 1 bold/plot-moving.",
            )
        )
    )

    private val suggestionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = suggestionSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    /**
     * Analyzes the recent roleplay messages via Gemini structured JSON output
     * and produces 3 context-aware next-reply suggestions tailored to the current scene.
     */
    suspend fun suggestNextReplies(
        story: Story,
        historyMessages: List<ChatMessage>,
    ): List<String> {
        if (historyMessages.isEmpty()) return emptyList()
        val recentTranscript = historyMessages
            .filter { it.text.isNotBlank() }
            .takeLast(MAX_SUGGESTION_HISTORY_MESSAGES)
            .joinToString("\n") { msg ->
                val speaker = when (msg.senderEnum) {
                    MessageSender.AI -> story.characterName
                    MessageSender.USER -> story.userRole
                    MessageSender.DIRECTOR -> "Twist"
                }
                val snippet = msg.text.trim().take(MAX_SUGGESTION_MSG_CHARS)
                "$speaker: $snippet"
            }

        val prompt = """
Suggest 3 natural next replies "${story.userRole}" could send to "${story.characterName}" right now.
Story: "${story.title}" (${story.genreEnum.label}, ${story.moodEnum.label}, ${story.languageEnum.label})
Chat:
$recentTranscript

Match the exact emotion & language (everyday Roman Hinglish if Hinglish). Return 3 replies under 10 words each:
1) heartfelt/romantic 2) playful/teasing 3) bold with short *action*. Non-explicit.
        """.trimIndent()

        return withTimeout(SUGGESTION_TIMEOUT_MS) {
            val buffer = StringBuilder()
            suggestionModel.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            val jsonString = buffer.toString().trim()
            if (jsonString.isBlank()) return@withTimeout emptyList()
            val json = JSONObject(jsonString)
            val arr = json.optJSONArray("suggestions") ?: return@withTimeout emptyList()
            (0 until arr.length())
                .mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotBlank() } }
                .distinct()
                .take(3)
        }
    }

    suspend fun streamOpeningScene(
        story: Story,
        fastMode: Boolean = true,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        val prompt = "[Begin the story now as ${story.characterName}. Write a vivid 2–3 line opening scene and dialogue inviting ${story.userRole} into the moment.]"
        return streamReply(
            story = story,
            historyMessages = emptyList(),
            userPrompt = prompt,
            fastMode = fastMode,
            onChunk = onChunk,
        )
    }
}

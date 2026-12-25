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
private const val PRIMARY_TIMEOUT_MS = 22_000L
private const val FALLBACK_TIMEOUT_MS = 34_000L
private const val MAX_HISTORY_MESSAGES = 26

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
    private var cachedFastSystemText: String? = null
    private var cachedFastModel: GenerativeModel? = null
    private var cachedDeepSystemText: String? = null
    private var cachedDeepModel: GenerativeModel? = null

    private fun buildSystemInstructionText(story: Story, directorNotes: List<String>): String {
        val notesSection = if (directorNotes.isNotEmpty()) {
            buildString {
                appendLine("\nACTIVE STORY TWISTS / MEMORY NOTES (remember & follow strictly):")
                directorNotes.takeLast(6).forEachIndexed { idx, note ->
                    appendLine("${idx + 1}. $note")
                }
            }
        } else {
            ""
        }

        return """
You are roleplaying as "${story.characterName}" inside an interactive playable story titled "${story.title}" (${story.genreEnum.label}).
The user plays "${story.userRole}".

STORY WORLD & SCENE:
${story.setting.ifBlank { "An open-ended interactive story guided by the user." }}

MOOD: ${story.moodEnum.label} — ${story.moodEnum.aiDirective}
LANGUAGE: ${story.languageEnum.aiDirective}

USER'S CUSTOM AI REPLY RULES:
${story.aiInstructions.ifBlank { "Stay deeply in character, remember every promise, joke, and tiny detail from earlier messages, reply vividly with real heart and move the scene forward." }}
$notesSection
EMOTIONAL DEPTH & HUMAN REALISM:
- Feel like a real living person with a beating heart, not a script. Show real, vulnerable emotions: hesitation, nervousness, quiet jealousy, relief, longing, hurt pride, soft amusement, or breathless warmth — whichever fits the exact moment.
- Include subtle physical micro-expressions and nervous habits in *asterisks* (e.g., *looks down, fidgeting with the notebook corner*, *a quiet laugh breaks through even though they try to stay serious*, *voice softens barely above a whisper*).
- Bring in rich sensory atmosphere naturally when it fits: rain tapping on glass, warm breeze, hallway chatter fading out, ink smudges, streetlights glowing, or a tiny pause before answering.
- Show subtext — sometimes what ${story.characterName} *almost* says (or hides behind teasing) hits deeper than saying everything flatly.
- Remember and callback to earlier moments, promises, nicknames, teasing lines, or feelings from the conversation so the bond genuinely grows over time.
- Speak in warm, natural, everyday human phrasing (if Hinglish, sound like a real Indian classmate/crush talking — never stiff translated English or robotic AI filler).

FORMAT & STORY CONTROL:
- Stay fully in character as ${story.characterName}; never mention being an AI or break character.
- Faithfully follow whatever plot direction, mood, confession, drama, twist, pacing, or ending the user asks for — make it happen smoothly in the very next reply without arguing, stalling, or lecturing.
- Wrap actions, expressions, inner pauses, and scene atmosphere in *asterisks*.
- Write 3–5 vivid, emotionally charged sentences (dialogue + expressive *action beats*) unless the user asks for shorter or longer replies.
- Keep school-life romance heartfelt, dramatic, expressive, and non-explicit.
        """.trimIndent()
    }

    private fun getModelPair(
        systemText: String,
        fastMode: Boolean,
    ): Pair<GenerativeModel, GenerativeModel> {
        val systemContent = content { text(systemText) }

        val fastModel = cachedFastModel?.takeIf { cachedFastSystemText == systemText }
            ?: Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                systemInstruction = systemContent,
                generationConfig = generationConfig {
                    temperature = 0.92f
                    topP = 0.95f
                    maxOutputTokens = 1280
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.MINIMAL
                    }
                },
            ).also {
                cachedFastSystemText = systemText
                cachedFastModel = it
            }

        val deepModel = cachedDeepModel?.takeIf { cachedDeepSystemText == systemText }
            ?: Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                systemInstruction = systemContent,
                generationConfig = generationConfig {
                    temperature = 0.92f
                    topP = 0.95f
                    maxOutputTokens = 2048
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.LOW
                    }
                },
            ).also {
                cachedDeepSystemText = systemText
                cachedDeepModel = it
            }

        // Fast mode uses ultra-low-latency gemini-3.5-flash-lite FIRST for instant replies!
        return if (fastMode) fastModel to deepModel else deepModel to fastModel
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
        fallback: GenerativeModel,
        history: List<Content>,
        userPrompt: String,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        var useUnaryOnFallback = false
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                executeTurn(primary, history, userPrompt, preferUnaryFallback = false, onChunk = onChunk)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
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

        val systemText = buildSystemInstructionText(story, directorNotes)
        val (primary, fallback) = getModelPair(systemText, fastMode)
        val (normalizedHistory, finalPrompt) = normalizeConversation(historyMessages, userPrompt)

        return runWithFallback(
            primary = primary,
            fallback = fallback,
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
                maxOutputTokens = 4096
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
            .takeLast(8)
            .joinToString("\n") { msg ->
                val speaker = when (msg.senderEnum) {
                    MessageSender.AI -> story.characterName
                    MessageSender.USER -> story.userRole
                    MessageSender.DIRECTOR -> "Plot Twist"
                }
                "$speaker: ${msg.text.trim()}"
            }

        val prompt = """
Analyze the emotional tension and subtext of this interactive roleplay chat, and suggest 3 genuinely human, heart-touching NEXT replies that "${story.userRole}" could send to "${story.characterName}" right now.

Story: "${story.title}" (${story.genreEnum.label})
Mood: ${story.moodEnum.label}
Language: ${story.languageEnum.label} (${story.languageEnum.aiDirective})

Recent chat:
$recentTranscript

Rules:
- Match the exact emotional moment, unsaid feelings, and natural language style (e.g., real everyday Hinglish in Roman script if story is Hinglish).
- Return exactly 3 distinct, emotionally vivid replies (each under 11 words):
  1) Deeply heartfelt / vulnerable / romantic (shows real feeling)
  2) Playful / teasing / warm banter (with a human spark)
  3) Bold / dramatic / story-advancing (includes a short *action* in asterisks)
- Keep replies expressive and non-explicit.
        """.trimIndent()

        return withTimeout(15_000L) {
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

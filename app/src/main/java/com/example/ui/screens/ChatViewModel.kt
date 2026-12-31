package com.example.ui.screens

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.MessageSender
import com.example.data.RoleplayAiService
import com.example.data.Story
import com.example.data.StoryDraft
import com.example.data.StoryRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MessagesUiState {
    data object Loading : MessagesUiState
    data class Success(val messages: List<ChatMessage>) : MessagesUiState
    data class Error(val message: String) : MessagesUiState
}

enum class ComposerMode(val label: String, val hint: String) {
    DIALOGUE("Dialogue", "Say something in character…"),
    ACTION("*Action*", "Describe an action or expression…"),
    DIRECTOR("Twist", "Steer what happens next…"),
}

class ChatViewModel(
    private val repository: StoryRepository,
    private val aiService: RoleplayAiService,
    private val currentUserId: String,
    private val storyId: String,
    initialStory: Story? = null,
) : ViewModel() {

    val storyState: StateFlow<Story?> = repository.observeStory(currentUserId, storyId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing story $storyId", rootError)
            _errorMessage.value = rootError.message ?: "Could not load story details."
            emit(initialStory)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = initialStory,
        )

    val messagesState: StateFlow<MessagesUiState> = repository.observeMessages(currentUserId, storyId)
        .map<List<ChatMessage>, MessagesUiState> { MessagesUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing messages for $storyId", rootError)
            emit(MessagesUiState.Error(rootError.message ?: "Unable to load chat history."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = MessagesUiState.Loading,
        )

    private val _composerMode = MutableStateFlow(ComposerMode.DIALOGUE)
    val composerMode: StateFlow<ComposerMode> = _composerMode.asStateFlow()

    private val _fastMode = MutableStateFlow(true)
    val fastMode: StateFlow<Boolean> = _fastMode.asStateFlow()

    // Instant optimistic message so user sees their sent line with 0ms lag!
    private val _pendingUserMessage = MutableStateFlow<ChatMessage?>(null)
    val pendingUserMessage: StateFlow<ChatMessage?> = _pendingUserMessage.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _smartSuggestions = MutableStateFlow<List<String>>(emptyList())
    val smartSuggestions: StateFlow<List<String>> = _smartSuggestions.asStateFlow()

    private val _isLoadingSuggestions = MutableStateFlow(false)
    val isLoadingSuggestions: StateFlow<Boolean> = _isLoadingSuggestions.asStateFlow()

    private var generationJob: Job? = null
    private var suggestionJob: Job? = null
    private var lastAnalyzedMessageId: String? = null

    fun setComposerMode(mode: ComposerMode) {
        _composerMode.value = mode
    }

    fun toggleSpeedMode() {
        _fastMode.value = !_fastMode.value
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun warmUpModel() {
        val story = storyState.value ?: return
        val messages = (messagesState.value as? MessagesUiState.Success)?.messages.orEmpty()
        val directorNotes = messages
            .filter { it.senderEnum == MessageSender.DIRECTOR }
            .map { it.text }
        aiService.warmUp(story, directorNotes, _fastMode.value)
    }

    /**
     * Automatically triggers smart reply analysis once per new AI message
     * after a short quiet window so it never competes with rapid follow-up sends.
     */
    fun onMessagesUpdated(messages: List<ChatMessage>) {
        if (messages.isEmpty() || _isGenerating.value) return
        val lastMsg = messages.lastOrNull() ?: return
        if (lastMsg.senderEnum != MessageSender.AI) return
        val marker = lastMsg.id.ifBlank { "${messages.size}_${lastMsg.text.hashCode()}" }
        if (marker == lastAnalyzedMessageId) return
        lastAnalyzedMessageId = marker
        fetchSmartSuggestions(messages, immediate = false)
    }

    fun refreshSuggestions() {
        val messages = (messagesState.value as? MessagesUiState.Success)?.messages.orEmpty()
        if (messages.isEmpty()) return
        fetchSmartSuggestions(messages, immediate = true)
    }

    private fun fetchSmartSuggestions(messages: List<ChatMessage>, immediate: Boolean) {
        val story = storyState.value ?: return
        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            if (!immediate) {
                delay(AUTO_SUGGESTION_DELAY_MS)
                if (_isGenerating.value) return@launch
            }
            _isLoadingSuggestions.value = true
            try {
                val results = aiService.suggestNextReplies(story, messages)
                if (results.isNotEmpty()) {
                    _smartSuggestions.value = results
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Smart suggestion analysis timed out", e)
            } catch (e: Exception) {
                Log.w(TAG, "Smart suggestion analysis failed", e)
            } finally {
                _isLoadingSuggestions.value = false
            }
        }
    }

    fun sendQuickChoice(choice: String) {
        val prevMode = _composerMode.value
        _composerMode.value = ComposerMode.DIALOGUE
        sendInput(choice)
        _composerMode.value = prevMode
    }

    fun sendInput(rawInput: String) {
        val story = storyState.value ?: run {
            _errorMessage.value = "Story is still loading. Please try again in a moment."
            return
        }
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || _isGenerating.value) return

        val mode = _composerMode.value
        val currentMessages = (messagesState.value as? MessagesUiState.Success)?.messages.orEmpty()

        val formattedText = when (mode) {
            ComposerMode.DIALOGUE -> trimmed
            ComposerMode.ACTION -> {
                val inner = trimmed.removePrefix("*").removeSuffix("*").trim()
                "*$inner*"
            }
            ComposerMode.DIRECTOR -> trimmed
        }
        val sender = if (mode == ComposerMode.DIRECTOR) MessageSender.DIRECTOR else MessageSender.USER

        val optimisticMsg = ChatMessage(
            id = "pending_${SystemClock.elapsedRealtime()}",
            userId = currentUserId,
            storyId = storyId,
            sender = sender.name,
            text = formattedText,
        )

        suggestionJob?.cancel()
        _isLoadingSuggestions.value = false
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _errorMessage.value = null
            _pendingUserMessage.value = optimisticMsg
            _isGenerating.value = true
            _streamingText.value = ""

            val countAfterUser = currentMessages.size.toLong() + 1L

            // Save user message asynchronously in parallel with AI streaming for snappiest feel!
            val persistUserJob = launch {
                val res = repository.addMessage(
                    storyId = storyId,
                    sender = sender,
                    text = formattedText,
                    newCount = countAfterUser,
                )
                if (res.isFailure) {
                    _errorMessage.value = res.exceptionOrNull()?.localizedMessage
                        ?: "Failed to save your message."
                }
                _pendingUserMessage.value = null
            }

            val aiPrompt = if (mode == ComposerMode.DIRECTOR) {
                "[DIRECTOR PLOT TWIST — steer the very next scene in character using this exact direction: $formattedText]"
            } else {
                formattedText
            }

            requestAiAndPersist(
                story = story,
                history = currentMessages,
                userPrompt = aiPrompt,
                expectedCountAfterAi = countAfterUser + 1L,
                replaceMessageId = null,
                waitForUserPersist = persistUserJob,
            )
        }
    }

    fun generateOpeningScene() {
        val story = storyState.value ?: return
        if (_isGenerating.value) return

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _errorMessage.value = null
            _isGenerating.value = true
            _streamingText.value = ""
            executeOpeningScene(story)
        }
    }

    private suspend fun executeOpeningScene(story: Story) {
        var lastEmit = 0L
        try {
            val reply = aiService.streamOpeningScene(
                story = story,
                fastMode = _fastMode.value,
            ) { partial ->
                val now = SystemClock.elapsedRealtime()
                if (lastEmit == 0L || now - lastEmit >= STREAM_THROTTLE_MS) {
                    lastEmit = now
                    _streamingText.value = partial
                }
            }
            if (reply.isNotBlank()) {
                _streamingText.value = reply
                repository.addMessage(storyId, MessageSender.AI, reply, 1L)
                    .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not save reply." }
            } else {
                _errorMessage.value = "AI returned an empty opening scene. Please retry."
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Opening scene timed out", e)
            _errorMessage.value = "AI took too long to respond. Please try again."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val causeText = e.cause?.let { "${it::class.java.simpleName}: ${it.message}" }
            Log.e(TAG, "Opening scene failed (cause=$causeText)", e)
            _errorMessage.value = formatAiError(e)
        } finally {
            _streamingText.value = ""
            _isGenerating.value = false
        }
    }

    fun regenerateLastAiReply() {
        val story = storyState.value ?: return
        val messages = (messagesState.value as? MessagesUiState.Success)?.messages ?: return
        if (messages.isEmpty() || _isGenerating.value) return

        val lastAi = messages.lastOrNull()?.takeIf { it.senderEnum == MessageSender.AI }
        val priorMessages = if (lastAi != null) messages.dropLast(1) else messages
        val lastUserOrDirector = priorMessages.lastOrNull()

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _errorMessage.value = null
            _isGenerating.value = true
            _streamingText.value = ""

            if (lastUserOrDirector == null) {
                executeOpeningScene(story)
            } else {
                val historyWithoutTrigger = priorMessages.dropLast(1)
                val prompt = if (lastUserOrDirector.senderEnum == MessageSender.DIRECTOR) {
                    "[DIRECTOR PLOT TWIST — rewrite your reply following this direction: ${lastUserOrDirector.text}]"
                } else {
                    lastUserOrDirector.text
                }
                requestAiAndPersist(
                    story = story,
                    history = historyWithoutTrigger,
                    userPrompt = prompt,
                    expectedCountAfterAi = if (lastAi != null) messages.size.toLong() else messages.size + 1L,
                    replaceMessageId = lastAi?.id,
                    waitForUserPersist = null,
                )
            }
        }
    }

    private suspend fun requestAiAndPersist(
        story: Story,
        history: List<ChatMessage>,
        userPrompt: String,
        expectedCountAfterAi: Long,
        replaceMessageId: String?,
        waitForUserPersist: Job?,
    ) {
        var lastEmit = 0L
        try {
            val reply = aiService.streamReply(
                story = story,
                historyMessages = history,
                userPrompt = userPrompt,
                fastMode = _fastMode.value,
                onChunk = { accumulated ->
                    val now = SystemClock.elapsedRealtime()
                    if (lastEmit == 0L || now - lastEmit >= STREAM_THROTTLE_MS) {
                        lastEmit = now
                        _streamingText.value = accumulated
                    }
                },
            )
            // Ensure user message write finishes first so chronological order stays exact
            waitForUserPersist?.join()
            if (reply.isNotBlank()) {
                _streamingText.value = reply
                val persistResult = if (replaceMessageId != null) {
                    repository.updateMessageText(storyId, replaceMessageId, reply)
                } else {
                    repository.addMessage(storyId, MessageSender.AI, reply, expectedCountAfterAi)
                        .map { }
                }
                persistResult.onFailure {
                    _errorMessage.value = it.localizedMessage ?: "Failed to save AI reply."
                }
            } else {
                _errorMessage.value = "The character stayed silent. Please tap Retry."
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI reply timed out", e)
            _errorMessage.value = "Reply timed out. Please tap Retry."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val causeText = e.cause?.let { "${it::class.java.simpleName}: ${it.message}" }
            Log.e(TAG, "Roleplay AI generation failed (cause=$causeText)", e)
            _errorMessage.value = formatAiError(e)
        } finally {
            _pendingUserMessage.value = null
            _streamingText.value = ""
            _isGenerating.value = false
        }
    }

    fun updateStorySettings(draft: StoryDraft, onSaved: () -> Unit = {}) {
        val currentPinned = storyState.value?.pinned ?: false
        viewModelScope.launch {
            _errorMessage.value = null
            repository.updateStory(storyId, draft, currentPinned)
                .onSuccess { onSaved() }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not save story settings." }
        }
    }

    fun clearChatHistory(onDone: () -> Unit = {}) {
        generationJob?.cancel()
        suggestionJob?.cancel()
        lastAnalyzedMessageId = null
        viewModelScope.launch {
            _errorMessage.value = null
            _pendingUserMessage.value = null
            _streamingText.value = ""
            _smartSuggestions.value = emptyList()
            _isLoadingSuggestions.value = false
            _isGenerating.value = false
            repository.clearMessages(storyId)
                .onSuccess { onDone() }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not clear chat history." }
        }
    }

    private fun formatAiError(e: Exception): String {
        val cause = e.cause
        val raw = cause?.localizedMessage?.takeIf { it.isNotBlank() }
            ?: e.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Unable to get an AI reply right now."
        return when {
            raw.contains("Default FirebaseApp is not initialized", ignoreCase = true) ->
                "Firebase config missing in this APK. Please rebuild after adding app/google-services.json."
            raw.contains("App Check", ignoreCase = true) || raw.contains("attestation", ignoreCase = true) ->
                "App Check verification failed: ${raw.take(180)}. Firebase Console -> App Check aur SHA-256 check karo."
            raw.contains("Something unexpected happened", ignoreCase = true) ->
                "Network or AI hiccup. Please tap Retry."
            else -> raw
        }
    }

    override fun onCleared() {
        super.onCleared()
        generationJob?.cancel()
        suggestionJob?.cancel()
    }

    private companion object {
        const val TAG = "ChatViewModel"
        const val STREAM_THROTTLE_MS = 24L
        const val AUTO_SUGGESTION_DELAY_MS = 1_400L
    }
}

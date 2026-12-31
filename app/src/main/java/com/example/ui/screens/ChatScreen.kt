package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatMessage
import com.example.data.CuratedTemplates
import com.example.data.MessageSender
import com.example.data.Story
import com.example.data.ThemePreferences
import com.example.ui.components.FormattedRoleplayText
import com.example.ui.components.StoryCoverArt
import com.example.ui.components.storyChatBackdropBrush
import com.example.ui.theme.LocalRoleplayPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    userId: String,
    storyId: String,
    sessionPrefs: ThemePreferences,
    showBackButton: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (showBackButton) {
        BackHandler { onBack() }
    }

    val story by viewModel.storyState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val pendingUserMessage by viewModel.pendingUserMessage.collectAsStateWithLifecycle()
    val fastMode by viewModel.fastMode.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val smartSuggestions by viewModel.smartSuggestions.collectAsStateWithLifecycle()
    val isLoadingSuggestions by viewModel.isLoadingSuggestions.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val hostView = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val roleplay = LocalRoleplayPalette.current

    val hideKeyboard = {
        runCatching {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(hostView.windowToken, 0)
        }
        Unit
    }

    // Start chat with keyboard closed; it opens when user taps the message box and closes right after sending
    DisposableEffect(context, hostView) {
        runCatching {
            keyboardController?.hide()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(hostView.windowToken, 0)
        }
        val window = context.findActivity()?.window
        val prevSoftInputMode = window?.attributes?.softInputMode
        runCatching {
            window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        }
        onDispose {
            if (window != null && prevSoftInputMode != null) {
                runCatching { window.setSoftInputMode(prevSoftInputMode) }
            }
        }
    }
    var draftText by remember(userId, storyId) {
        mutableStateOf(sessionPrefs.loadDraft(userId, storyId))
    }
    val latestDraft by rememberUpdatedState(draftText)
    var showDirectorEditor by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var hasRestoredScroll by remember(userId, storyId) { mutableStateOf(false) }
    var lastObservedCount by remember(userId, storyId) { mutableIntStateOf(0) }

    val savedMessages = (messagesState as? MessagesUiState.Success)?.messages.orEmpty()
    val displayMessages = remember(savedMessages, pendingUserMessage) {
        val pending = pendingUserMessage
        if (pending != null && savedMessages.none { it.text == pending.text && it.sender == pending.sender && it == savedMessages.lastOrNull() }) {
            savedMessages + pending
        } else {
            savedMessages
        }
    }
    val starterChoices = remember(story?.title, story?.characterName, story?.genre, story?.id) {
        CuratedTemplates.starterChoicesFor(story)
    }
    val activeSuggestions = if (smartSuggestions.isNotEmpty()) smartSuggestions else starterChoices

    // Pre-build active chat model locally when story opens or speed mode changes (zero network cost)
    LaunchedEffect(story?.id, fastMode) {
        if (story != null) {
            viewModel.warmUpModel()
        }
    }

    // Analyze recent chat whenever a new AI message arrives or chat opens
    LaunchedEffect(story?.id, savedMessages.lastOrNull()?.id, isGenerating) {
        if (story != null && !isGenerating && savedMessages.isNotEmpty()) {
            viewModel.onMessagesUpdated(savedMessages)
        }
    }

    // Persist unsent draft text while typing (debounced) and flush on exit
    LaunchedEffect(userId, storyId, draftText) {
        delay(180L)
        sessionPrefs.saveDraft(userId, storyId, draftText)
    }

    // Save exact scroll position whenever scrolling stops
    LaunchedEffect(listState, userId, storyId, hasRestoredScroll) {
        if (!hasRestoredScroll) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { inProgress ->
                if (!inProgress) {
                    sessionPrefs.saveScrollPosition(
                        userId,
                        storyId,
                        listState.firstVisibleItemIndex,
                        listState.firstVisibleItemScrollOffset,
                    )
                }
            }
    }

    DisposableEffect(userId, storyId) {
        onDispose {
            sessionPrefs.saveDraft(userId, storyId, latestDraft)
            if (hasRestoredScroll) {
                sessionPrefs.saveScrollPosition(
                    userId,
                    storyId,
                    listState.firstVisibleItemIndex,
                    listState.firstVisibleItemScrollOffset,
                )
            }
        }
    }

    // Restore exact scroll spot on reopen; animate smoothly only for new messages sent/received after load
    LaunchedEffect(messagesState is MessagesUiState.Success, displayMessages.size) {
        if (messagesState !is MessagesUiState.Success) return@LaunchedEffect
        val total = displayMessages.size + if (isGenerating) 1 else 0
        if (total == 0) {
            hasRestoredScroll = true
            lastObservedCount = 0
            return@LaunchedEffect
        }
        if (!hasRestoredScroll) {
            val savedPos = sessionPrefs.loadScrollPosition(userId, storyId)
            val safeIndex = if (savedPos != null && savedPos.first in 0 until total) {
                savedPos.first
            } else {
                (total - 1).coerceAtLeast(0)
            }
            val safeOffset = if (savedPos != null && savedPos.first == safeIndex) {
                savedPos.second.coerceAtLeast(0)
            } else {
                0
            }
            runCatching { listState.scrollToItem(safeIndex, safeOffset) }
            hasRestoredScroll = true
            lastObservedCount = displayMessages.size
        } else if (displayMessages.size > lastObservedCount) {
            runCatching { listState.animateScrollToItem((total - 1).coerceAtLeast(0)) }
            lastObservedCount = displayMessages.size
        }
    }
    LaunchedEffect(streamingText.length / 48) {
        if (hasRestoredScroll && isGenerating && streamingText.isNotEmpty()) {
            val total = listState.layoutInfo.totalItemsCount
            if (total > 0) {
                runCatching { listState.scrollToItem(total - 1) }
            }
        }
    }

    if (showDirectorEditor && story != null) {
        StoryEditorScreen(
            existingStory = story,
            onDismiss = { showDirectorEditor = false },
            onSave = { updatedDraft ->
                viewModel.updateStorySettings(updatedDraft) {
                    showDirectorEditor = false
                }
            },
        )
        return
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Restart story chat?") },
            text = { Text("Clears all messages while keeping your story world, character, and custom AI rules.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    sessionPrefs.clearStorySession(userId, storyId)
                    viewModel.clearChatHistory()
                }) {
                    Text("Restart", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to stories",
                            )
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val s = story
                        if (s != null) {
                            StoryCoverArt(
                                coverKey = s.coverKeyEnum,
                                genre = s.genreEnum,
                                contentDescription = s.characterName,
                                showCenterIcon = false,
                                sizePx = 160,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column {
                            Text(
                                text = story?.characterName ?: "Loading…",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = story?.let { "${it.title} • ${it.moodEnum.label}" } ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    // Instant Fast / Deep speed toggle chip
                    Surface(
                        color = if (fastMode) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable(onClick = viewModel::toggleSpeedMode)
                            .padding(end = 2.dp)
                            .testTag("speed_mode_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (fastMode) Icons.Rounded.Bolt else Icons.Rounded.AutoAwesome,
                                contentDescription = "Reply speed mode",
                                tint = if (fastMode) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = if (fastMode) "Fast" else "Deep",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (fastMode) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.testTag("chat_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Restart chat",
                        )
                    }
                    IconButton(
                        onClick = { if (story != null) showDirectorEditor = true },
                        modifier = Modifier.testTag("chat_director_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Edit story rules",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
        },
        bottomBar = {
            ChatComposer(
                text = draftText,
                onTextChange = { draftText = it },
                quickChoices = if (!isGenerating && displayMessages.isNotEmpty()) activeSuggestions else emptyList(),
                isSmartSuggestions = smartSuggestions.isNotEmpty(),
                isLoadingSuggestions = isLoadingSuggestions,
                onRefreshSuggestions = viewModel::refreshSuggestions,
                onQuickChoiceClick = { choice ->
                    hideKeyboard()
                    viewModel.sendQuickChoice(choice)
                },
                isGenerating = isGenerating,
                onSend = {
                    val toSend = draftText
                    hideKeyboard()
                    draftText = ""
                    sessionPrefs.saveDraft(userId, storyId, "")
                    viewModel.sendInput(toSend)
                },
            )
        },
    ) { innerPadding ->
        val bgBase = MaterialTheme.colorScheme.background
        val backdropBrush = remember(story?.coverKey, bgBase, roleplay.isDark) {
            story?.let { storyChatBackdropBrush(it.coverKeyEnum, bgBase, roleplay.isDark) }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (backdropBrush != null) Modifier.background(backdropBrush)
                    else Modifier.background(bgBase)
                ),
        ) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                AnimatedVisibility(visible = errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            if (!isGenerating && savedMessages.isNotEmpty()) {
                                TextButton(onClick = viewModel::regenerateLastAiReply) {
                                    Text(
                                        text = "Retry",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                            IconButton(onClick = viewModel::clearError) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                when (messagesState) {
                    is MessagesUiState.Loading -> {
                        if (displayMessages.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    is MessagesUiState.Error -> {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = (messagesState as MessagesUiState.Error).message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    is MessagesUiState.Success -> {
                        if (displayMessages.isEmpty() && !isGenerating) {
                            EmptyChatPrompt(
                                story = story,
                                onGenerateOpening = viewModel::generateOpeningScene,
                                onEditRules = { showDirectorEditor = true },
                            )
                        } else {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            ) {
                                val isWidePane = maxWidth >= 560.dp
                                val bubbleMaxWidth = if (isWidePane) {
                                    (maxWidth * 0.72f).coerceAtMost(580.dp)
                                } else {
                                    330.dp
                                }
                                val directorMaxWidth = if (isWidePane) {
                                    (maxWidth * 0.76f).coerceAtMost(620.dp)
                                } else {
                                    340.dp
                                }
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        horizontal = if (isWidePane) 24.dp else 14.dp,
                                        vertical = 16.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(
                                        items = displayMessages,
                                        key = { idx, msg -> msg.id.ifBlank { "local_${idx}_${msg.sender}" } },
                                    ) { idx, msg ->
                                        val isLastAi = idx == displayMessages.lastIndex && msg.senderEnum == MessageSender.AI
                                        ChatBubbleRow(
                                            message = msg,
                                            characterName = story?.characterName ?: "Character",
                                            userRole = story?.userRole ?: "You",
                                            bubbleMaxWidth = bubbleMaxWidth,
                                            directorMaxWidth = directorMaxWidth,
                                            showRegenerate = isLastAi && !isGenerating,
                                            onRegenerate = viewModel::regenerateLastAiReply,
                                            onCopy = {
                                                runCatching {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Roleplay line", msg.text))
                                                }
                                            },
                                        )
                                    }

                                    if (isGenerating) {
                                        item(key = "streaming_ai_bubble") {
                                            Surface(
                                                color = roleplay.aiBubbleBg,
                                                shape = RoundedCornerShape(
                                                    topStart = 6.dp,
                                                    topEnd = 20.dp,
                                                    bottomEnd = 20.dp,
                                                    bottomStart = 20.dp,
                                                ),
                                                modifier = Modifier.widthIn(max = bubbleMaxWidth),
                                            ) {
                                                Column(Modifier.padding(14.dp)) {
                                                    Text(
                                                        text = story?.characterName ?: "Character",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                    Spacer(Modifier.height(4.dp))
                                                    if (streamingText.isBlank()) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(14.dp),
                                                                strokeWidth = 2.dp,
                                                                color = MaterialTheme.colorScheme.primary,
                                                            )
                                                            Spacer(Modifier.width(8.dp))
                                                            Text(
                                                                text = "Replying…",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                fontStyle = FontStyle.Italic,
                                                            )
                                                        }
                                                    } else {
                                                        FormattedRoleplayText(
                                                            text = streamingText,
                                                            dialogueColor = roleplay.aiBubbleText,
                                                            actionColor = roleplay.narrationColor,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleRow(
    message: ChatMessage,
    characterName: String,
    userRole: String,
    bubbleMaxWidth: Dp,
    directorMaxWidth: Dp,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
    onCopy: () -> Unit,
) {
    val roleplay = LocalRoleplayPalette.current

    when (message.senderEnum) {
        MessageSender.DIRECTOR -> {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = roleplay.directorBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.widthIn(max = directorMaxWidth),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieFilter,
                            contentDescription = "Story twist",
                            tint = roleplay.directorText,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Twist: ${message.text}",
                            style = MaterialTheme.typography.bodySmall,
                            color = roleplay.directorText,
                            fontStyle = FontStyle.Italic,
                        )
                    }
                }
            }
        }
        MessageSender.USER -> {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Surface(
                    color = roleplay.userBubbleBg,
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 6.dp,
                        bottomEnd = 20.dp,
                        bottomStart = 20.dp,
                    ),
                    modifier = Modifier.widthIn(max = bubbleMaxWidth),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = userRole,
                            style = MaterialTheme.typography.labelSmall,
                            color = roleplay.userBubbleText.copy(alpha = 0.78f),
                        )
                        Spacer(Modifier.height(3.dp))
                        FormattedRoleplayText(
                            text = message.text,
                            dialogueColor = roleplay.userBubbleText,
                            actionColor = roleplay.userBubbleText.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }
        MessageSender.AI -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
            ) {
                Surface(
                    color = roleplay.aiBubbleBg,
                    shape = RoundedCornerShape(
                        topStart = 6.dp,
                        topEnd = 20.dp,
                        bottomEnd = 20.dp,
                        bottomStart = 20.dp,
                    ),
                    modifier = Modifier.widthIn(max = bubbleMaxWidth),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                        Text(
                            text = characterName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(4.dp))
                        FormattedRoleplayText(
                            text = message.text,
                            dialogueColor = roleplay.aiBubbleText,
                            actionColor = roleplay.narrationColor,
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(start = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy reply",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (showRegenerate) {
                        IconButton(
                            onClick = onRegenerate,
                            modifier = Modifier.testTag("regenerate_reply_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Regenerate reply",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatPrompt(
    story: Story?,
    onGenerateOpening: () -> Unit,
    onEditRules: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = story?.title ?: "Ready to begin",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = story?.setting?.ifBlank { "Send your first dialogue, *action*, or let AI open the scene for you!" }
                ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onGenerateOpening,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("start_scene_button"),
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Start Opening Scene")
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onEditRules) {
            Text("Customize Story Rules")
        }
    }
}

@Composable
private fun ChatComposer(
    text: String,
    onTextChange: (String) -> Unit,
    quickChoices: List<String>,
    isSmartSuggestions: Boolean,
    isLoadingSuggestions: Boolean,
    onRefreshSuggestions: () -> Unit,
    onQuickChoiceClick: (String) -> Unit,
    isGenerating: Boolean,
    onSend: () -> Unit,
) {
    var lastKeyWasShiftEnter by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 860.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                // AI-analyzed context-aware reply suggestions
                if (quickChoices.isNotEmpty() || isLoadingSuggestions) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        item(key = "ai_suggest_trigger") {
                            SuggestionChip(
                                onClick = onRefreshSuggestions,
                                enabled = !isLoadingSuggestions,
                                icon = {
                                    if (isLoadingSuggestions) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = "Refresh AI reply suggestions",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = when {
                                            isLoadingSuggestions -> "Analyzing…"
                                            isSmartSuggestions -> "AI Ideas"
                                            else -> "Suggest"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .testTag("refresh_suggestions_chip"),
                            )
                        }
                        itemsIndexed(
                            items = quickChoices,
                            key = { idx, choice -> "chip_${idx}_${choice.hashCode()}" },
                        ) { _, choice ->
                            SuggestionChip(
                                onClick = { onQuickChoiceClick(choice) },
                                label = {
                                    Text(
                                        text = choice,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { next ->
                            val singleTrailingNewline =
                                next.length == text.length + 1 &&
                                    next.endsWith('\n') &&
                                    !text.endsWith('\n')
                            if (singleTrailingNewline && !lastKeyWasShiftEnter) {
                                if (text.isNotBlank() && !isGenerating) {
                                    onSend()
                                }
                            } else {
                                lastKeyWasShiftEnter = false
                                if (next.length <= 4000) {
                                    onTextChange(next)
                                }
                            }
                        },
                        placeholder = { Text("Your message…") },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send,
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (text.isNotBlank() && !isGenerating) {
                                    onSend()
                                }
                            },
                        ),
                        trailingIcon = if (text.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { onTextChange("") },
                                    modifier = Modifier.testTag("clear_draft_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear message",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown &&
                                    (event.key == Key.Enter || event.key == Key.NumPadEnter)
                                ) {
                                    if (event.isShiftPressed) {
                                        lastKeyWasShiftEnter = true
                                        false
                                    } else {
                                        lastKeyWasShiftEnter = false
                                        if (text.isNotBlank() && !isGenerating) {
                                            onSend()
                                            true
                                        } else {
                                            true
                                        }
                                    }
                                } else {
                                    false
                                }
                            }
                            .testTag("chat_message_input"),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = if (text.isNotBlank() && !isGenerating) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable(enabled = text.isNotBlank() && !isGenerating, onClick = onSend)
                            .testTag("send_message_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = if (text.isNotBlank() && !isGenerating) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

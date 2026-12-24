package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CoverKey
import com.example.data.ReplyLanguage
import com.example.data.SchoolLovePresets
import com.example.data.Story
import com.example.data.StoryDraft
import com.example.data.StoryGenre
import com.example.data.StoryMood
import com.example.data.StoryRepository
import com.example.ui.components.StoryCoverArt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryEditorScreen(
    existingStory: Story? = null,
    initialOpeningMessage: String = "",
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (StoryDraft) -> Unit,
) {
    BackHandler { onDismiss() }

    val stateKey = existingStory?.id?.ifBlank { existingStory.title + existingStory.characterName }
    var title by remember(stateKey) { mutableStateOf(existingStory?.title.orEmpty()) }
    var genre by remember(stateKey) {
        mutableStateOf(existingStory?.genreEnum ?: StoryGenre.SCHOOL_LOVE)
    }
    var coverKey by remember(stateKey) {
        mutableStateOf(existingStory?.coverKeyEnum ?: CoverKey.GRAD_ROSE)
    }
    var characterName by remember(stateKey) {
        mutableStateOf(existingStory?.characterName.orEmpty())
    }
    var userRole by remember(stateKey) {
        mutableStateOf(existingStory?.userRole ?: "Classmate")
    }
    var setting by remember(stateKey) {
        mutableStateOf(existingStory?.setting.orEmpty())
    }
    var aiInstructions by remember(stateKey) {
        mutableStateOf(existingStory?.aiInstructions.orEmpty())
    }
    var language by remember(stateKey) {
        mutableStateOf(existingStory?.languageEnum ?: ReplyLanguage.HINGLISH)
    }
    var mood by remember(stateKey) {
        mutableStateOf(existingStory?.moodEnum ?: StoryMood.ROMANTIC)
    }
    var openingMessage by remember(stateKey, initialOpeningMessage) {
        mutableStateOf(initialOpeningMessage)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isEditing = existingStory != null && existingStory.id.isNotBlank()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditing) "Edit Story Rules" else "Create Custom Story",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("editor_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close editor",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = {
                        val trimmedTitle = title.trim()
                        val trimmedChar = characterName.trim()
                        when {
                            trimmedTitle.isEmpty() -> validationError = "Please enter a story title."
                            trimmedChar.isEmpty() -> validationError = "Please enter the AI character name."
                            else -> {
                                validationError = null
                                onSave(
                                    StoryDraft(
                                        title = trimmedTitle,
                                        genre = genre,
                                        coverKey = coverKey,
                                        characterName = trimmedChar,
                                        userRole = userRole.trim().ifBlank { "Classmate" },
                                        setting = setting.trim(),
                                        aiInstructions = aiInstructions.trim(),
                                        language = language,
                                        mood = mood,
                                        openingMessage = openingMessage.trim(),
                                    )
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .height(52.dp)
                        .testTag("save_story_button"),
                ) {
                    Icon(
                        imageVector = if (isEditing) Icons.Rounded.Save else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isSaving -> "Saving…"
                            isEditing -> "Save Changes"
                            else -> "Create & Start Chat"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                // Cover picker preview row
                Text("Cover Theme", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CoverKey.entries.forEach { option ->
                        val selected = option == coverKey
                        Box(
                            modifier = Modifier
                                .size(width = 92.dp, height = 64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { coverKey = option },
                        ) {
                            StoryCoverArt(
                                coverKey = option,
                                genre = genre,
                                contentDescription = option.label,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= StoryRepository.MAX_TITLE_LEN) title = it },
                    label = { Text("Story Title") },
                    placeholder = { Text("e.g. Last Bench Ki Love Story") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_title_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = characterName,
                        onValueChange = { if (it.length <= StoryRepository.MAX_NAME_LEN) characterName = it },
                        label = { Text("AI Character") },
                        placeholder = { Text("e.g. Aarav / Diya") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("character_name_input"),
                    )
                    OutlinedTextField(
                        value = userRole,
                        onValueChange = { if (it.length <= StoryRepository.MAX_NAME_LEN) userRole = it },
                        label = { Text("Your Role") },
                        placeholder = { Text("e.g. Classmate") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("user_role_input"),
                    )
                }

                Text("Genre", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StoryGenre.entries.forEach { option ->
                        FilterChip(
                            selected = option == genre,
                            onClick = { genre = option },
                            label = { Text(option.label) },
                        )
                    }
                }

                Text("Reply Language", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReplyLanguage.entries.forEach { option ->
                        FilterChip(
                            selected = option == language,
                            onClick = { language = option },
                            label = { Text(option.label) },
                        )
                    }
                }

                Text("Story Mood", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StoryMood.entries.forEach { option ->
                        FilterChip(
                            selected = option == mood,
                            onClick = { mood = option },
                            label = { Text(option.label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = setting,
                    onValueChange = { if (it.length <= StoryRepository.MAX_LONG_LEN) setting = it },
                    label = { Text("Story World & Scene Setup") },
                    placeholder = { Text("Describe the school, setting, backstory, and where the scene begins…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_setting_input"),
                )

                if (genre == StoryGenre.SCHOOL_LOVE || genre == StoryGenre.ROMANCE) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SchoolLovePresets.settingChips.forEach { (chipLabel, chipText) ->
                            SuggestionChip(
                                onClick = { setting = chipText },
                                label = { Text(chipLabel) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = aiInstructions,
                    onValueChange = { if (it.length <= StoryRepository.MAX_LONG_LEN) aiInstructions = it },
                    label = { Text("How Should AI Reply? (Custom Rules)") },
                    placeholder = { Text("e.g. Sweet shy Hinglish, short replies, *actions* in italics, playful teasing…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_instructions_input"),
                )

                if (genre == StoryGenre.SCHOOL_LOVE || genre == StoryGenre.ROMANCE) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SchoolLovePresets.instructionChips.forEach { (chipLabel, chipText) ->
                            SuggestionChip(
                                onClick = { aiInstructions = chipText },
                                label = { Text(chipLabel) },
                            )
                        }
                    }
                }

                if (!isEditing) {
                    OutlinedTextField(
                        value = openingMessage,
                        onValueChange = { if (it.length <= StoryRepository.MAX_MESSAGE_LEN) openingMessage = it },
                        label = { Text("Opening Line (Optional)") },
                        placeholder = { Text("Leave blank and AI will open the first scene for you!") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

package com.example.ui.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Story
import com.example.data.StoryDraft
import com.example.data.StoryGenre
import com.example.data.StoryRepository
import com.example.data.StoryTemplate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface StoriesUiState {
    data object Loading : StoriesUiState
    data class Success(val stories: List<Story>) : StoriesUiState
    data class Error(val message: String) : StoriesUiState
}

class StoriesViewModel(
    private val repository: StoryRepository,
    private val currentUserId: String,
) : ViewModel() {

    val storiesState: StateFlow<StoriesUiState> = repository.observeStories(currentUserId)
        .map<List<Story>, StoriesUiState> { StoriesUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing stories", rootError)
            emit(StoriesUiState.Error(rootError.message ?: "Unable to load cloud stories."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = StoriesUiState.Loading,
        )

    private val _selectedGenre = MutableStateFlow<StoryGenre?>(null)
    val selectedGenre: StateFlow<StoryGenre?> = _selectedGenre.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun setGenreFilter(genre: StoryGenre?) {
        _selectedGenre.value = genre
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearError() {
        _actionError.value = null
    }

    fun createStory(draft: StoryDraft, onCreated: (String) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            val result = repository.createStory(draft)
            _isBusy.value = false
            result.onSuccess(onCreated)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to create story." }
        }
    }

    fun startFromTemplate(template: StoryTemplate, onCreated: (String) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            val result = repository.createFromTemplate(template)
            _isBusy.value = false
            result.onSuccess(onCreated)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to start story." }
        }
    }

    fun updateStory(storyId: String, draft: StoryDraft, pinned: Boolean, onUpdated: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            val result = repository.updateStory(storyId, draft, pinned)
            _isBusy.value = false
            result.onSuccess { onUpdated() }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update story." }
        }
    }

    fun togglePin(story: Story) {
        viewModelScope.launch {
            repository.togglePin(story.id, !story.pinned)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update pin." }
        }
    }

    fun deleteStory(storyId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _actionError.value = null
            repository.deleteStory(storyId)
                .onSuccess { onDeleted() }
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to delete story." }
        }
    }

    private companion object {
        const val TAG = "StoriesViewModel"
    }
}

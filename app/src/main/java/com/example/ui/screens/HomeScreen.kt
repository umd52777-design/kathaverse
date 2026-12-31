package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.CuratedTemplates
import com.example.data.RoleplayAiService
import com.example.data.Story
import com.example.data.StoryGenre
import com.example.data.StoryRepository
import com.example.data.StoryTemplate
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.components.StoryCoverArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val HeroScrimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Black.copy(alpha = 0.14f),
        Color.Black.copy(alpha = 0.55f),
        Color.Black.copy(alpha = 0.90f),
    )
)
private val PosterScrimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Black.copy(alpha = 0.08f),
        Color.Black.copy(alpha = 0.42f),
        Color.Black.copy(alpha = 0.92f),
    )
)
private val SheetScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
)

private enum class HomeTab(val label: String) {
    DISCOVER("Discover"),
    MY_CHATS("My Chats"),
    PROFILE("Profile"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    currentUserId: String,
    userEmail: String?,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uid = currentUserId
    val context = LocalContext.current
    val storiesViewModel: StoriesViewModel = viewModel(
        key = "stories_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                StoriesViewModel(StoryRepository(app), uid)
            }
        },
    )

    val storiesState by storiesViewModel.storiesState.collectAsStateWithLifecycle()
    val selectedGenre by storiesViewModel.selectedGenre.collectAsStateWithLifecycle()
    val searchQuery by storiesViewModel.searchQuery.collectAsStateWithLifecycle()
    val actionError by storiesViewModel.actionError.collectAsStateWithLifecycle()
    val isBusy by storiesViewModel.isBusy.collectAsStateWithLifecycle()

    val sessionPrefs = remember(context) { ThemePreferences(context) }

    // Defer one-time local Room -> Firestore migration past initial frame on IO dispatcher.
    LaunchedEffect(uid) {
        if (uid.isNotBlank()) {
            delay(1_200L)
            withContext(Dispatchers.IO) {
                StoryRepository(context).migrateLocalRoomChatsOnce(context)
            }
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(HomeTab.DISCOVER) }
    var activeStoryId by rememberSaveable(uid) {
        mutableStateOf(sessionPrefs.loadLastActiveStoryId(uid))
    }
    var restoredCheckDone by remember(uid) { mutableStateOf(false) }
    var showCreateEditor by rememberSaveable { mutableStateOf(false) }
    var editingStory by remember { mutableStateOf<Story?>(null) }
    var editingOpeningMessage by remember { mutableStateOf("") }
    var deletingStory by remember { mutableStateOf<Story?>(null) }
    var previewTemplate by remember { mutableStateOf<StoryTemplate?>(null) }

    fun openStory(id: String) {
        activeStoryId = id
        sessionPrefs.saveLastActiveStoryId(uid, id)
    }

    fun closeStory() {
        activeStoryId = null
        sessionPrefs.saveLastActiveStoryId(uid, null)
    }

    val allStories = (storiesState as? StoriesUiState.Success)?.stories.orEmpty()
    val cachedActiveStory = remember(allStories, activeStoryId) {
        allStories.firstOrNull { it.id == activeStoryId }
    }

    fun findExistingStoryFor(tpl: StoryTemplate): Story? =
        allStories.firstOrNull {
            it.title.equals(tpl.title, ignoreCase = true) &&
                it.characterName.equals(tpl.characterName, ignoreCase = true)
        }

    fun openOrStartTemplate(tpl: StoryTemplate) {
        val existing = findExistingStoryFor(tpl)
        if (existing != null) {
            openStory(existing.id)
        } else {
            storiesViewModel.startFromTemplate(tpl) { createdId ->
                openStory(createdId)
            }
        }
    }

    // Validate restored story once on launch so a deleted story never leaves an empty screen
    LaunchedEffect(storiesState, restoredCheckDone) {
        if (!restoredCheckDone && storiesState is StoriesUiState.Success) {
            restoredCheckDone = true
            val restoredId = activeStoryId
            if (restoredId != null && allStories.none { it.id == restoredId }) {
                closeStory()
            }
        }
    }

    if (showCreateEditor) {
        StoryEditorScreen(
            existingStory = null,
            isSaving = isBusy,
            onDismiss = { showCreateEditor = false },
            onSave = { draft ->
                storiesViewModel.createStory(draft) { createdId ->
                    showCreateEditor = false
                    openStory(createdId)
                }
            },
        )
        return
    }

    val storyToEdit = editingStory
    if (storyToEdit != null) {
        StoryEditorScreen(
            existingStory = storyToEdit,
            initialOpeningMessage = editingOpeningMessage,
            isSaving = isBusy,
            onDismiss = {
                editingStory = null
                editingOpeningMessage = ""
            },
            onSave = { draft ->
                if (storyToEdit.id.isBlank()) {
                    storiesViewModel.createStory(draft) { createdId ->
                        editingStory = null
                        editingOpeningMessage = ""
                        openStory(createdId)
                    }
                } else {
                    storiesViewModel.updateStory(storyToEdit.id, draft, storyToEdit.pinned) {
                        editingStory = null
                        editingOpeningMessage = ""
                    }
                }
            },
        )
        return
    }

    deletingStory?.let { story ->
        AlertDialog(
            onDismissRequest = { deletingStory = null },
            title = { Text("Delete \"${story.title}\"?") },
            text = { Text("This will permanently remove this story and all its saved messages.") },
            confirmButton = {
                TextButton(onClick = {
                    val delId = story.id
                    deletingStory = null
                    sessionPrefs.clearStorySession(uid, delId)
                    storiesViewModel.deleteStory(delId) {
                        if (activeStoryId == delId) closeStory()
                    }
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStory = null }) { Text("Cancel") }
            },
        )
    }

    previewTemplate?.let { tpl ->
        val existingMatch = findExistingStoryFor(tpl)
        TemplatePreviewSheet(
            template = tpl,
            hasExistingChat = existingMatch != null,
            isBusy = isBusy,
            onDismiss = { previewTemplate = null },
            onPlay = {
                previewTemplate = null
                openOrStartTemplate(tpl)
            },
            onCustomize = {
                previewTemplate = null
                editingOpeningMessage = tpl.openingMessage
                editingStory = Story(
                    title = tpl.title,
                    genre = tpl.genre.name,
                    coverKey = tpl.coverKey.name,
                    characterName = tpl.characterName,
                    userRole = tpl.userRole,
                    setting = tpl.setting,
                    aiInstructions = tpl.aiInstructions,
                    language = tpl.language.name,
                    mood = tpl.mood.name,
                )
            },
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 720.dp
        val isLargeScreen = maxWidth >= 1040.dp

        val compactChatId = activeStoryId
        if (!isExpanded && compactChatId != null) {
            val chatStoryId = compactChatId
            val chatVm: ChatViewModel = viewModel(
                key = "chat_${uid}_$chatStoryId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        ChatViewModel(
                            repository = StoryRepository(app),
                            aiService = RoleplayAiService(),
                            currentUserId = uid,
                            storyId = chatStoryId,
                            initialStory = cachedActiveStory,
                        )
                    }
                },
            )
            ChatScreen(
                viewModel = chatVm,
                userId = uid,
                storyId = chatStoryId,
                sessionPrefs = sessionPrefs,
                showBackButton = true,
                onBack = ::closeStory,
            )
            return@BoxWithConstraints
        }

        val navContent: @Composable () -> Unit = {
            val filteredStories = remember(allStories, selectedGenre, searchQuery) {
                allStories.filter { s ->
                    val matchesGenre = selectedGenre == null || s.genreEnum == selectedGenre
                    val q = searchQuery.trim().lowercase()
                    val matchesQuery = q.isEmpty() ||
                        s.title.lowercase().contains(q) ||
                        s.characterName.lowercase().contains(q) ||
                        s.genreEnum.label.lowercase().contains(q)
                    matchesGenre && matchesQuery
                }
            }

            when (currentTab) {
                HomeTab.DISCOVER -> DiscoverCatalogContent(
                    activeStories = allStories,
                    selectedGenre = selectedGenre,
                    isBusy = isBusy,
                    actionError = actionError,
                    isBigScreen = isLargeScreen,
                    onGenreSelected = storiesViewModel::setGenreFilter,
                    onClearError = storiesViewModel::clearError,
                    onResumeStory = { openStory(it.id) },
                    onPreviewTemplate = { previewTemplate = it },
                    onQuickPlayTemplate = ::openOrStartTemplate,
                    onSeeAllChats = { currentTab = HomeTab.MY_CHATS },
                )

                HomeTab.MY_CHATS -> MyChatsContent(
                    storiesState = storiesState,
                    stories = filteredStories,
                    searchQuery = searchQuery,
                    isBusy = isBusy,
                    actionError = actionError,
                    onSearchChange = storiesViewModel::setSearchQuery,
                    onClearError = storiesViewModel::clearError,
                    onOpenStory = { openStory(it.id) },
                    onTogglePin = storiesViewModel::togglePin,
                    onEditStory = {
                        editingOpeningMessage = ""
                        editingStory = it
                    },
                    onDeleteStory = { deletingStory = it },
                    onBrowseDiscover = { currentTab = HomeTab.DISCOVER },
                )

                HomeTab.PROFILE -> ProfileTabContent(
                    userEmail = userEmail,
                    storyCount = allStories.size,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onSignOut = onSignOut,
                )
            }
        }

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    windowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Spacer(Modifier.height(12.dp))
                    HomeTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { TabIcon(tab, currentTab == tab) },
                            label = { Text(tab.label) },
                        )
                    }
                }
                Scaffold(
                    modifier = Modifier
                        .weight(if (isLargeScreen) 0.42f else 0.46f)
                        .fillMaxHeight(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                            ),
                        )
                    },
                    floatingActionButton = {
                        if (currentTab != HomeTab.PROFILE) {
                            ExtendedFloatingActionButton(
                                onClick = { showCreateEditor = true },
                                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                text = { Text(stringResource(R.string.new_story)) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("new_story_fab"),
                            )
                        }
                    },
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) { navContent() }
                }

                VerticalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                )

                Box(
                    modifier = Modifier
                        .weight(if (isLargeScreen) 0.58f else 0.54f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                ) {
                    val selectedId = activeStoryId
                    if (selectedId != null) {
                        val chatVm: ChatViewModel = viewModel(
                            key = "chat_${uid}_$selectedId",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY])
                                    ChatViewModel(
                                        repository = StoryRepository(app),
                                        aiService = RoleplayAiService(),
                                        currentUserId = uid,
                                        storyId = selectedId,
                                        initialStory = cachedActiveStory,
                                    )
                                }
                            },
                        )
                        ChatScreen(
                            viewModel = chatVm,
                            userId = uid,
                            storyId = selectedId,
                            sessionPrefs = sessionPrefs,
                            showBackButton = false,
                            onBack = ::closeStory,
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                    modifier = Modifier.size(52.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Pick a playable story to begin",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = when (currentTab) {
                                    HomeTab.DISCOVER -> stringResource(R.string.app_name)
                                    HomeTab.MY_CHATS -> "My Story Chats"
                                    HomeTab.PROFILE -> "Profile & Theme"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (currentTab == HomeTab.DISCOVER) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground,
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                },
                floatingActionButton = {
                    if (currentTab != HomeTab.PROFILE) {
                        ExtendedFloatingActionButton(
                            onClick = { showCreateEditor = true },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.new_story)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("new_story_fab"),
                        )
                    }
                },
                bottomBar = {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        HomeTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { TabIcon(tab, currentTab == tab) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(Modifier.padding(innerPadding)) { navContent() }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: HomeTab, selected: Boolean) {
    val icon = when (tab) {
        HomeTab.DISCOVER -> if (selected) Icons.Rounded.Explore else Icons.Outlined.Explore
        HomeTab.MY_CHATS -> if (selected) Icons.Rounded.AutoStories else Icons.Outlined.AutoStories
        HomeTab.PROFILE -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
    }
    Icon(icon, contentDescription = tab.label)
}

@Composable
private fun DiscoverCatalogContent(
    activeStories: List<Story>,
    selectedGenre: StoryGenre?,
    isBusy: Boolean,
    actionError: String?,
    isBigScreen: Boolean,
    onGenreSelected: (StoryGenre?) -> Unit,
    onClearError: () -> Unit,
    onResumeStory: (Story) -> Unit,
    onPreviewTemplate: (StoryTemplate) -> Unit,
    onQuickPlayTemplate: (StoryTemplate) -> Unit,
    onSeeAllChats: () -> Unit,
) {
    var catalogQuery by rememberSaveable { mutableStateOf("") }
    val heroTemplates = remember { CuratedTemplates.featuredHero }
    val pagerState = rememberPagerState(pageCount = { heroTemplates.size })
    val filteredCatalog = remember(selectedGenre, catalogQuery) {
        val q = catalogQuery.trim().lowercase()
        CuratedTemplates.all.filter { tpl ->
            val matchesGenre = selectedGenre == null || tpl.genre == selectedGenre
            val matchesQuery = q.isEmpty() ||
                tpl.title.lowercase().contains(q) ||
                tpl.characterName.lowercase().contains(q) ||
                tpl.trope.lowercase().contains(q) ||
                tpl.tagline.lowercase().contains(q)
            matchesGenre && matchesQuery
        }
    }
    val featuredSchool = remember(filteredCatalog) {
        filteredCatalog.filter { it.shelf == CuratedTemplates.SHELF_SCHOOL }
    }
    val benchShelf = remember(filteredCatalog) {
        filteredCatalog.filter { it.shelf == CuratedTemplates.SHELF_BENCH }
    }
    val rivalsShelf = remember(filteredCatalog) {
        filteredCatalog.filter { it.shelf == CuratedTemplates.SHELF_RIVALS }
    }
    val rainShelf = remember(filteredCatalog) {
        filteredCatalog.filter { it.shelf == CuratedTemplates.SHELF_RAIN }
    }
    val festShelf = remember(filteredCatalog) {
        filteredCatalog.filter { it.shelf == CuratedTemplates.SHELF_FEST }
    }
    val dramaShelf = remember(filteredCatalog) {
        filteredCatalog.filter { it.shelf == CuratedTemplates.SHELF_DRAMA }
    }
    val worldShelf = remember(filteredCatalog) {
        filteredCatalog.filter { it.shelf == CuratedTemplates.SHELF_WORLDS }
    }
    val schoolCount = remember {
        CuratedTemplates.all.count { it.genre == StoryGenre.SCHOOL_LOVE }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = isBusy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (actionError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                actionError,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onClearError) { Text("OK") }
                        }
                    }
                }
            }

            // Full-bleed Featured Playable Story Hero Pager
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isBigScreen) 270.dp else 226.dp),
                    ) { page ->
                        val tpl = heroTemplates[page]
                        FeaturedHeroCard(
                            template = tpl,
                            onPreview = { onPreviewTemplate(tpl) },
                            onPlay = { onQuickPlayTemplate(tpl) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(heroTemplates.size) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(if (selected) 20.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                }
            }

            // Search across all 60+ stories
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = catalogQuery,
                        onValueChange = { catalogQuery = it },
                        placeholder = { Text("Search $schoolCount+ School Love stories, tropes, names…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("discover_search_input"),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = selectedGenre == null,
                                onClick = { onGenreSelected(null) },
                                label = { Text("All (${CuratedTemplates.all.size})") },
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                            )
                        }
                        items(StoryGenre.entries, key = { it.name }) { genre ->
                            FilterChip(
                                selected = selectedGenre == genre,
                                onClick = { onGenreSelected(if (selectedGenre == genre) null else genre) },
                                label = {
                                    Text(
                                        if (genre == StoryGenre.SCHOOL_LOVE) "${genre.label} ($schoolCount)"
                                        else genre.label
                                    )
                                },
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                            )
                        }
                    }
                }
            }

            // Active Chats Quick-Resume Avatar Strip
            if (activeStories.isNotEmpty() && catalogQuery.isBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Continue Playing", style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = onSeeAllChats) { Text("All Chats") }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(activeStories.take(8), key = { it.id }) { story ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(72.dp)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { onResumeStory(story) },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            .padding(3.dp)
                                            .clip(CircleShape),
                                    ) {
                                        StoryCoverArt(
                                            coverKey = story.coverKeyEnum,
                                            genre = story.genreEnum,
                                            contentDescription = story.characterName,
                                            showCenterIcon = false,
                                            sizePx = 160,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = story.characterName,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredCatalog.isEmpty()) {
                item {
                    Text(
                        text = "No stories matched \"$catalogQuery\". Try another keyword!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                }
            }

            // Portrait 3:4 Story Shelves (50+ School Love Stories organized cleanly!)
            if (featuredSchool.isNotEmpty()) {
                item {
                    StoryPosterShelf(
                        title = CuratedTemplates.SHELF_SCHOOL,
                        isFeaturedSchool = true,
                        isBigScreen = isBigScreen,
                        templates = featuredSchool,
                        onPreview = onPreviewTemplate,
                    )
                }
            }
            if (benchShelf.isNotEmpty()) {
                item {
                    StoryPosterShelf(
                        title = CuratedTemplates.SHELF_BENCH,
                        isFeaturedSchool = true,
                        isBigScreen = isBigScreen,
                        templates = benchShelf,
                        onPreview = onPreviewTemplate,
                    )
                }
            }
            if (rivalsShelf.isNotEmpty()) {
                item {
                    StoryPosterShelf(
                        title = CuratedTemplates.SHELF_RIVALS,
                        isFeaturedSchool = true,
                        isBigScreen = isBigScreen,
                        templates = rivalsShelf,
                        onPreview = onPreviewTemplate,
                    )
                }
            }
            if (rainShelf.isNotEmpty()) {
                item {
                    StoryPosterShelf(
                        title = CuratedTemplates.SHELF_RAIN,
                        isFeaturedSchool = true,
                        isBigScreen = isBigScreen,
                        templates = rainShelf,
                        onPreview = onPreviewTemplate,
                    )
                }
            }
            if (festShelf.isNotEmpty()) {
                item {
                    StoryPosterShelf(
                        title = CuratedTemplates.SHELF_FEST,
                        isFeaturedSchool = true,
                        isBigScreen = isBigScreen,
                        templates = festShelf,
                        onPreview = onPreviewTemplate,
                    )
                }
            }
            if (dramaShelf.isNotEmpty()) {
                item {
                    StoryPosterShelf(
                        title = CuratedTemplates.SHELF_DRAMA,
                        isFeaturedSchool = false,
                        isBigScreen = isBigScreen,
                        templates = dramaShelf,
                        onPreview = onPreviewTemplate,
                    )
                }
            }
            if (worldShelf.isNotEmpty()) {
                item {
                    StoryPosterShelf(
                        title = CuratedTemplates.SHELF_WORLDS,
                        isFeaturedSchool = false,
                        isBigScreen = isBigScreen,
                        templates = worldShelf,
                        onPreview = onPreviewTemplate,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedHeroCard(
    template: StoryTemplate,
    onPreview: () -> Unit,
    onPlay: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxSize()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onPreview)
            .testTag("hero_card_${template.id}"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoryCoverArt(
                coverKey = template.coverKey,
                genre = template.genre,
                contentDescription = template.title,
                showCenterIcon = false,
                sizePx = 640,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(HeroScrimBrush)
            )
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
            ) {
                Text(
                    text = "${template.genre.label} • ${template.trope}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
            ) {
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = template.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onPlay,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play Story", style = MaterialTheme.typography.labelLarge)
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "with ${template.characterName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryPosterShelf(
    title: String,
    isFeaturedSchool: Boolean,
    isBigScreen: Boolean,
    templates: List<StoryTemplate>,
    onPreview: (StoryTemplate) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isFeaturedSchool) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = "${templates.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isBigScreen) 14.dp else 12.dp),
        ) {
            items(templates, key = { it.id }) { tpl ->
                VerticalPosterCard(
                    template = tpl,
                    isBigScreen = isBigScreen,
                    onClick = { onPreview(tpl) },
                )
            }
        }
    }
}

@Composable
private fun VerticalPosterCard(
    template: StoryTemplate,
    isBigScreen: Boolean,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .width(if (isBigScreen) 182.dp else 156.dp)
            .height(if (isBigScreen) 254.dp else 218.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
            .testTag("poster_card_${template.id}"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoryCoverArt(
                coverKey = template.coverKey,
                genre = template.genre,
                contentDescription = template.title,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PosterScrimBrush)
            )
            Surface(
                color = Color.Black.copy(alpha = 0.56f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                Text(
                    text = template.trope,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFDEAF),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(12.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = template.characterName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplatePreviewSheet(
    template: StoryTemplate,
    hasExistingChat: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onCustomize: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                StoryCoverArt(
                    coverKey = template.coverKey,
                    genre = template.genre,
                    contentDescription = template.title,
                    showCenterIcon = false,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SheetScrimBrush)
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                ) {
                    Text(
                        text = template.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Text(
                        text = "Lead: ${template.characterName}  •  You: ${template.userRole}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFDEAF),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        template.genre.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        template.trope,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        template.language.label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = template.setting,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = template.openingMessage.replace("*", ""),
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onCustomize,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.42f)
                        .height(50.dp),
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Customize")
                }
                Button(
                    onClick = onPlay,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.58f)
                        .height(50.dp)
                        .testTag("preview_play_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (hasExistingChat) "Continue Story" else "Play Story")
                }
            }
        }
    }
}

@Composable
private fun MyChatsContent(
    storiesState: StoriesUiState,
    stories: List<Story>,
    searchQuery: String,
    isBusy: Boolean,
    actionError: String?,
    onSearchChange: (String) -> Unit,
    onClearError: () -> Unit,
    onOpenStory: (Story) -> Unit,
    onTogglePin: (Story) -> Unit,
    onEditStory: (Story) -> Unit,
    onDeleteStory: (Story) -> Unit,
    onBrowseDiscover: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 96.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (actionError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                actionError,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onClearError) { Text("OK") }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.search_stories)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("search_stories_input"),
                )
            }

            when (storiesState) {
                is StoriesUiState.Loading -> {
                    item {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                is StoriesUiState.Error -> {
                    item {
                        Text(
                            text = storiesState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                is StoriesUiState.Success -> {
                    if (stories.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.empty_stories_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Start a School Love story from Discover or tap New Story.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Button(onClick = onBrowseDiscover, shape = RoundedCornerShape(14.dp)) {
                                        Text("Explore Stories")
                                    }
                                }
                            }
                        }
                    } else {
                        items(stories, key = { it.id }) { story ->
                            StoryRowCard(
                                story = story,
                                onClick = { onOpenStory(story) },
                                onTogglePin = { onTogglePin(story) },
                                onEdit = { onEditStory(story) },
                                onDelete = { onDeleteStory(story) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryRowCard(
    story: Story,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
            .testTag("story_item_card_${story.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StoryCoverArt(
                coverKey = story.coverKeyEnum,
                genre = story.genreEnum,
                contentDescription = story.title,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = story.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (story.pinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    text = "${story.characterName} • ${story.genreEnum.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = story.lastMessagePreview.ifBlank { story.setting.ifBlank { "Tap to begin roleplay…" } },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (story.pinned) "Unpin story" else "Pin story",
                        tint = if (story.pinned) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit story",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete story",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTabContent(
    userEmail: String?,
    storyCount: Int,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = (userEmail?.firstOrNull()?.uppercaseChar() ?: 'K').toString(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cloud Sync Active",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = userEmail?.takeIf { it.isNotBlank() } ?: "Google account connected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$storyCount synced stories • Auto-backup on",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (!userEmail.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("sign_out_button"),
                        ) {
                            Text(stringResource(R.string.sign_out))
                        }
                    }
                }
            }

            Text("Appearance", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == themeMode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Playable Story Tips", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "• Tap AI suggestion chips above the chat box for instant tailored replies",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "• Use ⚡ Fast mode for instant chat or ✨ Deep mode for richer prose",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "• Press Enter or Send to deliver your line and automatically tuck the keyboard away",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

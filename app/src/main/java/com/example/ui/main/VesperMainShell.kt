package com.example.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AccentPreset
import com.example.data.model.DarkModePreset
import com.example.data.model.PrivateChallenge
import com.example.data.model.UiState
import com.example.data.model.VideoStory
import com.example.data.preferences.WellbeingPrefs
import com.example.ui.ai.AiStudioScreen
import com.example.ui.ai.AiStudioViewModel
import com.example.ui.auth.signOutUser
import com.example.ui.stories.StoriesAndChallengesScreen
import com.example.ui.stories.VideoEditorDialog
import com.example.ui.theme.LocalVesperColors
import com.example.ui.wellbeing.WellbeingBreakOverlay
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VesperMainShell(
  viewModel: VesperViewModel,
  activeDarkMode: DarkModePreset,
  activeAccent: AccentPreset,
  activeE2eeDefault: Boolean,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val snackbarHostState = remember { SnackbarHostState() }
  val vesperColors = LocalVesperColors.current
  val aiViewModel: AiStudioViewModel = viewModel(
    key = "ai_studio_${viewModel.currentUserId}",
    factory = AiStudioViewModel.provideFactory(context.applicationContext),
  )

  val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
  val chatsUi by viewModel.chatsState.collectAsStateWithLifecycle()
  val contactsUi by viewModel.contactsState.collectAsStateWithLifecycle()
  val messagesUi by viewModel.activeMessagesState.collectAsStateWithLifecycle()
  val storiesUi by viewModel.storiesState.collectAsStateWithLifecycle()
  val challengesUi by viewModel.challengesState.collectAsStateWithLifecycle()
  val feedSortMode by viewModel.feedSortMode.collectAsStateWithLifecycle()
  val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val foundUser by viewModel.foundDirectoryUser.collectAsStateWithLifecycle()
  val directoryPeers by viewModel.directoryPeers.collectAsStateWithLifecycle()
  val profileError by viewModel.profileError.collectAsStateWithLifecycle()
  val wellbeingPrefs by viewModel.wellbeingPrefs.collectAsStateWithLifecycle()

  var selectedTab by remember { mutableIntStateOf(0) }
  var showNewChatSheet by remember { mutableStateOf(false) }
  var showProfileScreen by remember { mutableStateOf(false) }

  var showVideoEditor by remember { mutableStateOf(false) }
  var editorChallenge by remember { mutableStateOf<PrivateChallenge?>(null) }
  var editorDuetParent by remember { mutableStateOf<VideoStory?>(null) }
  var editorInitialVideoUri by remember { mutableStateOf<String?>(null) }
  var focusedStoryId by remember { mutableStateOf<String?>(null) }

  val lifecycleOwner = LocalLifecycleOwner.current
  var isForeground by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> isForeground = true
        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isForeground = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  var nowTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val latestWellbeing by rememberUpdatedState(wellbeingPrefs)

  LaunchedEffect(isForeground) {
    if (!isForeground) return@LaunchedEffect
    var accumulatedSec = 0L
    try {
      while (isActive) {
        delay(1000L)
        val now = System.currentTimeMillis()
        nowTickMs = now
        val wb = latestWellbeing
        val todayKey = WellbeingPrefs.currentDateKey(now)
        if (wb.enabled && !wb.isLocked(now, todayKey)) {
          accumulatedSec += 1L
          val projectedUsed = wb.effectiveUsedSeconds(todayKey) + accumulatedSec
          val totalAllowed = wb.effectiveTotalAllowedSeconds(todayKey)
          if (accumulatedSec >= 5L || projectedUsed >= totalAllowed) {
            val delta = accumulatedSec
            accumulatedSec = 0L
            viewModel.recordActiveUsageSeconds(delta, todayKey)
          }
        } else if (accumulatedSec > 0L) {
          val delta = accumulatedSec
          accumulatedSec = 0L
          viewModel.recordActiveUsageSeconds(delta, todayKey)
        }
      }
    } finally {
      if (accumulatedSec > 0L) {
        val delta = accumulatedSec
        val todayKey = WellbeingPrefs.currentDateKey()
        withContext(NonCancellable) {
          viewModel.recordActiveUsageSeconds(delta, todayKey)
        }
      }
    }
  }

  LaunchedEffect(statusBanner) {
    statusBanner?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearBanner()
    }
  }

  val profile = (profileUi as? UiState.Success)?.data
  val contacts = (contactsUi as? UiState.Success)?.data.orEmpty()
  val chats = (chatsUi as? UiState.Success)?.data.orEmpty()
  val stories = (storiesUi as? UiState.Success)?.data.orEmpty()
  val selectedChat = chats.firstOrNull { it.id == selectedChatId }
  val isWellbeingLocked = wellbeingPrefs.isLocked(nowTickMs)

  val openStoryEditor: (PrivateChallenge?, VideoStory?) -> Unit = { ch, duet ->
    editorChallenge = ch
    editorDuetParent = duet
    editorInitialVideoUri = null
    showVideoEditor = true
  }

  val openStoryEditorWithVideo: (String) -> Unit = { videoUri ->
    editorChallenge = null
    editorDuetParent = null
    editorInitialVideoUri = videoUri
    showVideoEditor = true
  }

  if (isWellbeingLocked) {
    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
      WellbeingBreakOverlay(
        wellbeing = wellbeingPrefs,
        nowMs = nowTickMs,
        onGrantExtraFiveMinutes = viewModel::grantExtraFiveMinutes,
        onClearFocusPause = viewModel::clearFocusPause,
        onOpenSystemSettingsFeedback = { msg ->
          scope.launch { snackbarHostState.showSnackbar(msg) }
        },
        modifier = Modifier.padding(innerPadding),
      )
    }
    return
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 720.dp

    if (showProfileScreen) {
      Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
      ) { innerPadding ->
        UserProfileScreen(
          currentUserId = viewModel.currentUserId,
          profile = profile,
          isBusy = isBusy,
          profileError = profileError,
          onBack = {
            viewModel.clearProfileError()
            showProfileScreen = false
          },
          onSaveProfile = { displayName, phone, pendingPhotoUri, removePhoto ->
            viewModel.saveUserProfile(
              displayName = displayName,
              rawPhone = phone,
              selectedPhotoUri = pendingPhotoUri,
              contentResolver = context.contentResolver,
              removePhoto = removePhoto,
              onSuccess = { showProfileScreen = false },
            )
          },
          onClearError = viewModel::clearProfileError,
          onCopyUid = { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
          },
          modifier = Modifier.padding(innerPadding),
        )
      }
    } else if (isExpanded) {
      // Adaptive Tablet / Landscape Canonical Layout: NavigationRail + 4 clean tabs
      Row(modifier = Modifier.fillMaxSize()) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          NavigationRailItem(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            icon = {
              Icon(
                if (selectedTab == 0) Icons.Rounded.Forum else Icons.Outlined.Forum,
                contentDescription = "Messages",
              )
            },
            label = { Text("Messages") },
            modifier = Modifier.testTag("nav_messages"),
          )
          NavigationRailItem(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            icon = {
              Icon(
                if (selectedTab == 1) Icons.Rounded.PlayCircle else Icons.Outlined.PlayCircle,
                contentDescription = "Stories",
              )
            },
            label = { Text("Stories") },
            modifier = Modifier.testTag("nav_stories"),
          )
          NavigationRailItem(
            selected = selectedTab == 3,
            onClick = { selectedTab = 3 },
            icon = {
              Icon(
                if (selectedTab == 3) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                contentDescription = "Studio IA",
              )
            },
            label = { Text("Studio IA") },
            modifier = Modifier.testTag("nav_ai_studio"),
          )
          NavigationRailItem(
            selected = selectedTab == 2,
            onClick = { selectedTab = 2 },
            icon = {
              Icon(
                if (selectedTab == 2) Icons.Rounded.Shield else Icons.Outlined.Shield,
                contentDescription = "Sécurité",
              )
            },
            label = { Text("Sécurité") },
            modifier = Modifier.testTag("nav_security"),
          )
        }
        VerticalDivider(color = vesperColors.subtleDivider)

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
          ) { innerPadding ->
            when (selectedTab) {
              3 -> {
                AiStudioScreen(
                  aiViewModel = aiViewModel,
                  currentUserId = viewModel.currentUserId,
                  chats = chats,
                  onSendMessageToChat = { chat, text ->
                    viewModel.sendMessage(chat, text)
                    viewModel.openChat(chat.id)
                    selectedTab = 0
                  },
                  onUseVideoInStory = openStoryEditorWithVideo,
                  onShowFeedback = { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                  },
                  modifier = Modifier.padding(innerPadding),
                )
              }
              2 -> {
                SecurityAndThemeScreen(
                  currentUserId = viewModel.currentUserId,
                  profile = profile,
                  darkModePreset = activeDarkMode,
                  accentPreset = activeAccent,
                  e2eeDefault = activeE2eeDefault,
                  isBusy = isBusy,
                  onSelectTheme = { dark, accent -> viewModel.updateTheme(dark, accent) },
                  onToggleDefaultE2ee = { viewModel.updateDefaultE2ee(it) },
                  onSaveProfile = { phone, name -> viewModel.updatePhoneAndName(phone, name) },
                  onRotateKeys = { viewModel.rotateKeys() },
                  onCopyUid = { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                  },
                  onSignOut = {
                    viewModel.openChat(null)
                    signOutUser(credentialManager, scope)
                  },
                  onOpenProfileScreen = { showProfileScreen = true },
                  wellbeingPrefs = wellbeingPrefs,
                  nowTickMs = nowTickMs,
                  onSetWellbeingConfig = viewModel::setWellbeingConfig,
                  onActivateFocusPause = viewModel::activateFocusPause,
                  onResetWellbeingToday = viewModel::resetTodayWellbeingUsage,
                  modifier = Modifier.padding(innerPadding),
                )
              }
              1 -> {
                StoriesAndChallengesScreen(
                  currentUserId = viewModel.currentUserId,
                  storiesState = storiesUi,
                  challengesState = challengesUi,
                  contacts = contacts,
                  sortMode = feedSortMode,
                  initialStoryId = focusedStoryId,
                  isBusy = isBusy,
                  onChangeSortMode = viewModel::setFeedSortMode,
                  onStoryViewed = viewModel::recordLocalStoryView,
                  onToggleLike = viewModel::toggleStoryLike,
                  onDeleteStory = viewModel::deleteStory,
                  onOpenNewStory = { openStoryEditor(null, null) },
                  onOpenDuet = { parent -> openStoryEditor(null, parent) },
                  onJoinChallenge = { ch -> openStoryEditor(ch, null) },
                  onReplyInChat = { story, text ->
                    viewModel.replyToStoryInPrivateChat(story, text) {
                      selectedTab = 0
                    }
                  },
                  onCreateChallenge = viewModel::createChallenge,
                  onDeleteChallenge = viewModel::deleteChallenge,
                  modifier = Modifier.padding(innerPadding),
                )
              }
              else -> {
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                  ChatsListScreen(
                    currentUserId = viewModel.currentUserId,
                    chatsState = chatsUi,
                    contacts = contacts,
                    stories = stories,
                    selectedChatId = selectedChatId,
                    searchQuery = searchQuery,
                    activePreset = activeDarkMode,
                    resolvePreview = { viewModel.resolveChatPreview(it) },
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSelectChat = { viewModel.openChat(it) },
                    onOpenNewChat = { showNewChatSheet = true },
                    onOpenStory = { storyId ->
                      focusedStoryId = storyId
                      selectedTab = 1
                    },
                    onCreateStory = { openStoryEditor(null, null) },
                    currentUserProfile = profile,
                    directoryPeers = directoryPeers,
                    onOpenProfile = { showProfileScreen = true },
                    wellbeingPrefs = wellbeingPrefs,
                    nowTickMs = nowTickMs,
                    onOpenWellbeing = { selectedTab = 2 },
                    modifier = Modifier.width(360.dp).fillMaxHeight(),
                  )
                  VerticalDivider(color = vesperColors.subtleDivider)
                  if (selectedChat != null) {
                    val peerUid = selectedChat.peerUid(viewModel.currentUserId)
                    val isVerified = contacts.firstOrNull { it.contactUid == peerUid }?.verifiedKey == true
                    val peerPhotoUrl = if (selectedChat.isSelfChat(viewModel.currentUserId)) {
                      profile?.photoUrl.orEmpty()
                    } else {
                      contacts.firstOrNull { it.contactUid == peerUid }?.photoUrl
                        ?.takeIf { it.isNotBlank() }
                        ?: directoryPeers[peerUid]?.photoUrl.orEmpty()
                    }
                    ChatDetailScreen(
                      currentUserId = viewModel.currentUserId,
                      chat = selectedChat,
                      messagesState = messagesUi,
                      safetyNumber = viewModel.computeSafetyNumberForChat(selectedChat),
                      isContactVerified = isVerified,
                      showBackButton = false,
                      onBack = { viewModel.openChat(null) },
                      onSendMessage = { viewModel.sendMessage(selectedChat, it) },
                      onUpdateSecurity = { e2ee, hours ->
                        viewModel.updateChatSecurity(selectedChat.id, e2ee, hours)
                      },
                      onToggleContactVerified = { verified ->
                        viewModel.toggleContactVerified(peerUid, verified)
                      },
                      onDeleteMessage = { msgId ->
                        viewModel.deleteMessage(selectedChat.id, msgId)
                      },
                      peerPhotoUrl = peerPhotoUrl,
                      aiViewModel = aiViewModel,
                      modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                  } else {
                    Box(
                      modifier = Modifier.weight(1f).fillMaxHeight(),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = "Sélectionnez une discussion",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    } else {
      // Compact Handheld Layout: Fullscreen ChatDetail or 3-tab Simplified Bottom Navigation
      if (selectedChat != null) {
        BackHandler { viewModel.openChat(null) }
        val peerUid = selectedChat.peerUid(viewModel.currentUserId)
        val isVerified = contacts.firstOrNull { it.contactUid == peerUid }?.verifiedKey == true
        val peerPhotoUrl = if (selectedChat.isSelfChat(viewModel.currentUserId)) {
          profile?.photoUrl.orEmpty()
        } else {
          contacts.firstOrNull { it.contactUid == peerUid }?.photoUrl
            ?.takeIf { it.isNotBlank() }
            ?: directoryPeers[peerUid]?.photoUrl.orEmpty()
        }
        Scaffold(
          snackbarHost = { SnackbarHost(snackbarHostState) },
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
          ChatDetailScreen(
            currentUserId = viewModel.currentUserId,
            chat = selectedChat,
            messagesState = messagesUi,
            safetyNumber = viewModel.computeSafetyNumberForChat(selectedChat),
            isContactVerified = isVerified,
            showBackButton = true,
            onBack = { viewModel.openChat(null) },
            onSendMessage = { viewModel.sendMessage(selectedChat, it) },
            onUpdateSecurity = { e2ee, hours ->
              viewModel.updateChatSecurity(selectedChat.id, e2ee, hours)
            },
            onToggleContactVerified = { verified ->
              viewModel.toggleContactVerified(peerUid, verified)
            },
            onDeleteMessage = { msgId ->
              viewModel.deleteMessage(selectedChat.id, msgId)
            },
            peerPhotoUrl = peerPhotoUrl,
            aiViewModel = aiViewModel,
            modifier = Modifier.padding(innerPadding),
          )
        }
      } else {
        if (selectedTab != 0) {
          BackHandler { selectedTab = 0 }
        }
        Scaffold(
          snackbarHost = { SnackbarHost(snackbarHostState) },
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          bottomBar = {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              windowInsets = WindowInsets.navigationBars,
            ) {
              NavigationBarItem(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                icon = {
                  Icon(
                    if (selectedTab == 0) Icons.Rounded.Forum else Icons.Outlined.Forum,
                    contentDescription = "Messages",
                  )
                },
                label = { Text("Messages") },
                modifier = Modifier.testTag("nav_messages"),
              )
              NavigationBarItem(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                icon = {
                  Icon(
                    if (selectedTab == 1) Icons.Rounded.PlayCircle else Icons.Outlined.PlayCircle,
                    contentDescription = "Stories & Défis",
                  )
                },
                label = { Text("Stories") },
                modifier = Modifier.testTag("nav_stories"),
              )
              NavigationBarItem(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                icon = {
                  Icon(
                    if (selectedTab == 3) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                    contentDescription = "Studio IA",
                  )
                },
                label = { Text("Studio IA") },
                modifier = Modifier.testTag("nav_ai_studio"),
              )
              NavigationBarItem(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                icon = {
                  Icon(
                    if (selectedTab == 2) Icons.Rounded.Shield else Icons.Outlined.Shield,
                    contentDescription = "Sécurité & Thème",
                  )
                },
                label = { Text("Sécurité") },
                modifier = Modifier.testTag("nav_security"),
              )
            }
          },
        ) { innerPadding ->
          when (selectedTab) {
            0 -> {
              ChatsListScreen(
                currentUserId = viewModel.currentUserId,
                chatsState = chatsUi,
                contacts = contacts,
                stories = stories,
                selectedChatId = selectedChatId,
                searchQuery = searchQuery,
                activePreset = activeDarkMode,
                resolvePreview = { viewModel.resolveChatPreview(it) },
                onSearchQueryChange = viewModel::updateSearchQuery,
                onSelectChat = { viewModel.openChat(it) },
                onOpenNewChat = { showNewChatSheet = true },
                onOpenStory = { storyId ->
                  focusedStoryId = storyId
                  selectedTab = 1
                },
                onCreateStory = { openStoryEditor(null, null) },
                currentUserProfile = profile,
                directoryPeers = directoryPeers,
                onOpenProfile = { showProfileScreen = true },
                wellbeingPrefs = wellbeingPrefs,
                nowTickMs = nowTickMs,
                onOpenWellbeing = { selectedTab = 2 },
                modifier = Modifier.padding(innerPadding),
              )
            }
            1 -> {
              StoriesAndChallengesScreen(
                currentUserId = viewModel.currentUserId,
                storiesState = storiesUi,
                challengesState = challengesUi,
                contacts = contacts,
                sortMode = feedSortMode,
                initialStoryId = focusedStoryId,
                isBusy = isBusy,
                onChangeSortMode = viewModel::setFeedSortMode,
                onStoryViewed = viewModel::recordLocalStoryView,
                onToggleLike = viewModel::toggleStoryLike,
                onDeleteStory = viewModel::deleteStory,
                onOpenNewStory = { openStoryEditor(null, null) },
                onOpenDuet = { parent -> openStoryEditor(null, parent) },
                onJoinChallenge = { ch -> openStoryEditor(ch, null) },
                onReplyInChat = { story, text ->
                  viewModel.replyToStoryInPrivateChat(story, text) {
                    selectedTab = 0
                  }
                },
                onCreateChallenge = viewModel::createChallenge,
                onDeleteChallenge = viewModel::deleteChallenge,
                modifier = Modifier.padding(innerPadding),
              )
            }
            3 -> {
              AiStudioScreen(
                aiViewModel = aiViewModel,
                currentUserId = viewModel.currentUserId,
                chats = chats,
                onSendMessageToChat = { chat, text ->
                  viewModel.sendMessage(chat, text)
                  viewModel.openChat(chat.id)
                  selectedTab = 0
                },
                onUseVideoInStory = openStoryEditorWithVideo,
                onShowFeedback = { msg ->
                  scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                modifier = Modifier.padding(innerPadding),
              )
            }
            else -> {
              SecurityAndThemeScreen(
                currentUserId = viewModel.currentUserId,
                profile = profile,
                darkModePreset = activeDarkMode,
                accentPreset = activeAccent,
                e2eeDefault = activeE2eeDefault,
                isBusy = isBusy,
                onSelectTheme = { dark, accent -> viewModel.updateTheme(dark, accent) },
                onToggleDefaultE2ee = { viewModel.updateDefaultE2ee(it) },
                onSaveProfile = { phone, name -> viewModel.updatePhoneAndName(phone, name) },
                onRotateKeys = { viewModel.rotateKeys() },
                onCopyUid = { msg ->
                  scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                onSignOut = {
                  viewModel.openChat(null)
                  signOutUser(credentialManager, scope)
                },
                onOpenProfileScreen = { showProfileScreen = true },
                wellbeingPrefs = wellbeingPrefs,
                nowTickMs = nowTickMs,
                onSetWellbeingConfig = viewModel::setWellbeingConfig,
                onActivateFocusPause = viewModel::activateFocusPause,
                onResetWellbeingToday = viewModel::resetTodayWellbeingUsage,
                modifier = Modifier.padding(innerPadding),
              )
            }
          }
        }
      }
    }
  }

  if (showNewChatSheet) {
    NewChatSheet(
      myUid = viewModel.currentUserId,
      foundUser = foundUser,
      isBusy = isBusy,
      onDismiss = {
        showNewChatSheet = false
        viewModel.clearFoundFriend()
      },
      onSearch = { viewModel.searchFriendByPhoneOrId(it) },
      onStartChatWithUser = { entry ->
        viewModel.startChatWithDirectoryEntry(entry) {
          showNewChatSheet = false
          selectedTab = 0
        }
      },
      onOpenSelfVault = {
        viewModel.startSelfChat {
          showNewChatSheet = false
          selectedTab = 0
        }
      },
    )
  }

  if (showVideoEditor) {
    val myName = profile?.displayName?.ifBlank { null }
      ?: Firebase.auth.currentUser?.displayName
      ?: "Moi"
    VideoEditorDialog(
      authorName = myName,
      contacts = contacts,
      activeChallenge = editorChallenge,
      duetParentStory = editorDuetParent,
      initialVideoUri = editorInitialVideoUri,
      isBusy = isBusy,
      onDismiss = {
        showVideoEditor = false
        editorChallenge = null
        editorDuetParent = null
        editorInitialVideoUri = null
      },
      onPublish = { allowedUids, caption, subs, filter, effect, arMask, sticker, sound, startMs, endMs, speed, dataSaver, frames, localUri ->
        viewModel.publishStory(
          allowedContactUids = allowedUids,
          caption = caption,
          subtitles = subs,
          filter = filter,
          effect = effect,
          arMask = arMask,
          stickerText = sticker,
          sound = sound,
          trimStartMs = startMs,
          trimEndMs = endMs,
          playbackSpeed = speed,
          dataSaverMode = dataSaver,
          framesBase64 = frames,
          localVideoUri = localUri,
          challengeId = editorChallenge?.id,
          challengeTitle = editorChallenge?.title,
          duetParentStory = editorDuetParent,
          onSuccess = {
            showVideoEditor = false
            editorChallenge = null
            editorDuetParent = null
            editorInitialVideoUri = null
            selectedTab = 1
          },
        )
      },
    )
  }
}

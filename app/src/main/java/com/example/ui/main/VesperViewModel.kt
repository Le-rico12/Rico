package com.example.ui.main

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.E2eeCryptoManager
import com.example.data.model.AccentPreset
import com.example.data.model.ArMaskPreset
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ContactEntry
import com.example.data.model.DarkModePreset
import com.example.data.model.DecryptedMessage
import com.example.data.model.DirectoryEntry
import com.example.data.model.PrivateChallenge
import com.example.data.model.PrivateUserProfile
import com.example.data.model.RoyaltyFreeSound
import com.example.data.model.StoryFeedSortMode
import com.example.data.model.UiState
import com.example.data.model.VideoEffectPreset
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoStory
import com.example.data.preferences.ThemePreferencesStore
import com.example.data.preferences.WellbeingPrefs
import com.example.data.repository.VesperRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class VesperViewModel(
  private val repository: VesperRepository,
  private val prefsStore: ThemePreferencesStore,
  val currentUserId: String,
) : ViewModel() {

  private val _selectedChatId = MutableStateFlow<String?>(null)
  val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _foundDirectoryUser = MutableStateFlow<DirectoryEntry?>(null)
  val foundDirectoryUser: StateFlow<DirectoryEntry?> = _foundDirectoryUser.asStateFlow()

  private val _feedSortMode = MutableStateFlow(StoryFeedSortMode.CHRONOLOGICAL)
  val feedSortMode: StateFlow<StoryFeedSortMode> = _feedSortMode.asStateFlow()

  private val _profileError = MutableStateFlow<String?>(null)
  val profileError: StateFlow<String?> = _profileError.asStateFlow()

  private val peerDirectoryCache = MutableStateFlow<Map<String, DirectoryEntry>>(emptyMap())
  val directoryPeers: StateFlow<Map<String, DirectoryEntry>> = peerDirectoryCache.asStateFlow()

  val localAffinityScores: StateFlow<Map<String, Int>> = prefsStore.localAffinityScores
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = emptyMap(),
    )

  val wellbeingPrefs: StateFlow<WellbeingPrefs> = prefsStore.wellbeingPreferences
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = WellbeingPrefs(),
    )

  val storiesState: StateFlow<UiState<List<VideoStory>>> =
    combine(
      repository.observeStories(currentUserId),
      _feedSortMode,
      localAffinityScores,
    ) { stories, sortMode, affinity ->
      val sorted = when (sortMode) {
        StoryFeedSortMode.CHRONOLOGICAL -> stories
        StoryFeedSortMode.LOCAL_AFFINITY -> stories.sortedWith(
          compareByDescending<VideoStory> { affinity[it.authorUid] ?: 0 }
            .thenByDescending { it.createdAt?.seconds ?: 0L }
        )
      }
      UiState.Success(sorted) as UiState<List<VideoStory>>
    }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing stories", rootError)
        emit(UiState.Error(rootError.message ?: "Erreur chargement stories"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val challengesState: StateFlow<UiState<List<PrivateChallenge>>> =
    repository.observeChallenges(currentUserId)
      .map<List<PrivateChallenge>, UiState<List<PrivateChallenge>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing challenges", rootError)
        emit(UiState.Error(rootError.message ?: "Erreur chargement défis"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val profileState: StateFlow<UiState<PrivateUserProfile?>> =
    repository.observeUserProfile(currentUserId)
      .map<PrivateUserProfile?, UiState<PrivateUserProfile?>> { profile ->
        if (profile != null && prefsStore.isWhiteMigrationDone()) {
          prefsStore.saveAppearance(
            DarkModePreset.safeValueOf(profile.darkModePreset),
            AccentPreset.safeValueOf(profile.accentPreset),
          )
          prefsStore.saveE2eeDefault(profile.e2eeDefault)
        }
        UiState.Success(profile)
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing profile", rootError)
        emit(UiState.Error(rootError.message ?: "Erreur chargement profil"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val contactsState: StateFlow<UiState<List<ContactEntry>>> =
    repository.observeContacts(currentUserId)
      .map<List<ContactEntry>, UiState<List<ContactEntry>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing contacts", rootError)
        emit(UiState.Error(rootError.message ?: "Erreur chargement contacts"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val chatsState: StateFlow<UiState<List<ChatThread>>> =
    repository.observeChats(currentUserId)
      .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing chats", rootError)
        emit(UiState.Error(rootError.message ?: "Erreur chargement discussions"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val activeMessagesState: StateFlow<UiState<List<DecryptedMessage>>> =
    combine(_selectedChatId, chatsState, peerDirectoryCache, contactsState, profileState) {
      chatId, chatsUi, cache, contactsUi, profileUi ->
      Triple(chatId, chatsUi, Triple(cache, contactsUi, profileUi))
    }.flatMapLatest { (chatId, chatsUi, meta) ->
      if (chatId.isNullOrBlank()) {
        flowOf(UiState.Success(emptyList()))
      } else {
        val (cache, contactsUi, profileUi) = meta
        val activeChat = (chatsUi as? UiState.Success)?.data?.firstOrNull { it.id == chatId }
        val peerUid = activeChat?.peerUid(currentUserId) ?: currentUserId
        val myPub = (profileUi as? UiState.Success)?.data?.publicKey
          ?: repository.getMyPublicKey(currentUserId).first
        val peerPub = when {
          peerUid == currentUserId -> myPub
          else -> (contactsUi as? UiState.Success)?.data
            ?.firstOrNull { it.contactUid == peerUid }?.publicKey
            ?.takeIf { it.isNotBlank() }
            ?: cache[peerUid]?.publicKey
        }

        repository.observeMessages(currentUserId, chatId)
          .map<List<ChatMessage>, UiState<List<DecryptedMessage>>> { rawList ->
            val nowMs = System.currentTimeMillis()
            val decrypted = rawList
              .filter { msg ->
                if (msg.ephemeralHours > 0L && msg.createdAt != null) {
                  val ageMs = nowMs - msg.createdAt.toDate().time
                  ageMs < msg.ephemeralHours * 3600_000L
                } else true
              }
              .map { msg ->
                if (!msg.encrypted) {
                  DecryptedMessage(raw = msg, displayText = msg.content)
                } else {
                  val text = repository.decryptText(
                    uid = currentUserId,
                    peerPublicKey = peerPub,
                    chatId = chatId,
                    ciphertext = msg.content,
                    iv = msg.iv,
                  )
                  if (text != null) {
                    DecryptedMessage(raw = msg, displayText = text)
                  } else {
                    DecryptedMessage(
                      raw = msg,
                      displayText = "Message chiffré (clé du pair requise)",
                      decryptionFailed = true,
                    )
                  }
                }
              }
            UiState.Success(decrypted)
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing messages", rootError)
            emit(UiState.Error(rootError.message ?: "Erreur chargement messages"))
          }
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = UiState.Loading,
    )

  init {
    bootstrapCurrentUser()
  }

  private fun bootstrapCurrentUser() {
    viewModelScope.launch {
      val user = Firebase.auth.currentUser ?: return@launch
      val pendingPhone = prefsStore.getPendingPhoneNumber().takeIf { it.length >= 8 }
      val pendingName = prefsStore.getPendingDisplayName().takeIf { it.isNotBlank() }
      repository.ensureUserBootstrap(
        defaultDisplayName = pendingName ?: user.displayName.orEmpty(),
        defaultPhone = user.phoneNumber ?: pendingPhone,
        defaultEmail = user.email,
      ).onSuccess { profile ->
        if (!prefsStore.isWhiteMigrationDone()) {
          prefsStore.markWhiteMigrationDone()
          if (profile.darkModePreset != DarkModePreset.LIGHT.name) {
            repository.updateThemePreferences(
              DarkModePreset.LIGHT,
              AccentPreset.safeValueOf(profile.accentPreset),
            )
          }
        }
      }.onFailure { err ->
        _statusBanner.value = "Synchronisation profil : ${err.localizedMessage ?: "erreur"}"
      }
    }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun clearBanner() {
    _statusBanner.value = null
  }

  fun clearFoundFriend() {
    _foundDirectoryUser.value = null
  }

  fun openChat(chatId: String?) {
    _selectedChatId.value = chatId
    if (!chatId.isNullOrBlank()) {
      val chats = (chatsState.value as? UiState.Success)?.data.orEmpty()
      val chat = chats.firstOrNull { it.id == chatId }
      val peerUid = chat?.peerUid(currentUserId)
      if (!peerUid.isNullOrBlank() && peerUid != currentUserId) {
        fetchPeerDirectoryIfNeeded(peerUid)
      }
    }
  }

  fun fetchPeerDirectoryIfNeeded(peerUid: String) {
    if (peerDirectoryCache.value.containsKey(peerUid)) return
    viewModelScope.launch {
      repository.getDirectoryEntry(peerUid).onSuccess { entry ->
        if (entry != null) {
          peerDirectoryCache.value = peerDirectoryCache.value + (peerUid to entry)
        }
      }
    }
  }

  fun resolveChatPreview(chat: ChatThread): String {
    if (!chat.lastMessageEncrypted || chat.lastMessageCiphertext.isBlank()) {
      return chat.lastMessagePreview
    }
    val peerUid = chat.peerUid(currentUserId)
    val peerPub = resolvePeerPublicKey(peerUid)
    return repository.decryptText(
      uid = currentUserId,
      peerPublicKey = peerPub,
      chatId = chat.id,
      ciphertext = chat.lastMessageCiphertext,
      iv = chat.lastMessageIv,
    ) ?: "Message chiffré E2EE"
  }

  fun resolvePeerPublicKey(peerUid: String): String? {
    if (peerUid == currentUserId) {
      return (profileState.value as? UiState.Success)?.data?.publicKey
        ?: repository.getMyPublicKey(currentUserId).first
    }
    val fromContacts = (contactsState.value as? UiState.Success)?.data
      ?.firstOrNull { it.contactUid == peerUid }?.publicKey
      ?.takeIf { it.isNotBlank() }
    if (fromContacts != null) return fromContacts
    return peerDirectoryCache.value[peerUid]?.publicKey?.takeIf { it.isNotBlank() }
  }

  fun resolvePeerFingerprint(peerUid: String): String? {
    if (peerUid == currentUserId) {
      return (profileState.value as? UiState.Success)?.data?.keyFingerprint
        ?: repository.getMyPublicKey(currentUserId).second
    }
    val fromContacts = (contactsState.value as? UiState.Success)?.data
      ?.firstOrNull { it.contactUid == peerUid }?.keyFingerprint
      ?.takeIf { it.isNotBlank() }
    return fromContacts ?: peerDirectoryCache.value[peerUid]?.keyFingerprint
  }

  fun computeSafetyNumberForChat(chat: ChatThread): String? {
    val myPub = (profileState.value as? UiState.Success)?.data?.publicKey
      ?: repository.getMyPublicKey(currentUserId).first
    val peerPub = resolvePeerPublicKey(chat.peerUid(currentUserId)) ?: return null
    return E2eeCryptoManager.computeSafetyNumber(myPub, peerPub)
  }

  fun searchFriendByPhoneOrId(input: String) {
    val clean = input.trim()
    if (clean.isEmpty()) {
      _statusBanner.value = "Saisissez un numéro de téléphone ou un identifiant Vesper."
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      _foundDirectoryUser.value = null
      val looksLikePhone = clean.startsWith("+") || clean.count { it.isDigit() } >= 6
      if (looksLikePhone) {
        val res = repository.findUserByPhone(clean)
        res.onSuccess { phoneEntry ->
          if (phoneEntry == null) {
            _statusBanner.value = "Aucun compte Vesper trouvé pour ce numéro."
          } else {
            val dir = repository.getDirectoryEntry(phoneEntry.userId).getOrNull()
            _foundDirectoryUser.value = dir ?: DirectoryEntry(
              userId = phoneEntry.userId,
              displayName = phoneEntry.displayName,
              publicKey = phoneEntry.publicKey,
              keyFingerprint = phoneEntry.keyFingerprint,
            )
          }
        }.onFailure {
          _statusBanner.value = it.localizedMessage ?: "Recherche par numéro impossible."
        }
      } else {
        repository.getDirectoryEntry(clean).onSuccess { entry ->
          if (entry == null) {
            _statusBanner.value = "Aucun utilisateur trouvé pour cet identifiant."
          } else {
            _foundDirectoryUser.value = entry
          }
        }.onFailure {
          _statusBanner.value = "Identifiant invalide ou introuvable."
        }
      }
      _isBusy.value = false
    }
  }

  fun startChatWithDirectoryEntry(entry: DirectoryEntry, onChatReady: (String) -> Unit) {
    val profile = (profileState.value as? UiState.Success)?.data ?: PrivateUserProfile(
      userId = currentUserId,
      displayName = Firebase.auth.currentUser?.displayName ?: "Moi",
    )
    viewModelScope.launch {
      _isBusy.value = true
      repository.addContactAndStartChat(
        myProfile = profile,
        targetUid = entry.userId,
        targetName = entry.displayName,
        maskedPhone = entry.maskedPhone,
        targetPublicKey = entry.publicKey,
        targetFingerprint = entry.keyFingerprint,
        targetPhotoUrl = entry.photoUrl,
      ).onSuccess { chatId ->
        _foundDirectoryUser.value = null
        _selectedChatId.value = chatId
        onChatReady(chatId)
      }.onFailure {
        _statusBanner.value = it.localizedMessage ?: "Impossible d'ouvrir la discussion."
      }
      _isBusy.value = false
    }
  }

  fun startSelfChat(onChatReady: (String) -> Unit) {
    val profile = (profileState.value as? UiState.Success)?.data ?: PrivateUserProfile(
      userId = currentUserId,
      displayName = Firebase.auth.currentUser?.displayName ?: "Moi",
    )
    val myKeys = repository.getMyPublicKey(currentUserId)
    viewModelScope.launch {
      _isBusy.value = true
      repository.addContactAndStartChat(
        myProfile = profile,
        targetUid = currentUserId,
        targetName = "Notes chiffrées",
        maskedPhone = "",
        targetPublicKey = profile.publicKey.ifBlank { myKeys.first },
        targetFingerprint = profile.keyFingerprint.ifBlank { myKeys.second },
      ).onSuccess { chatId ->
        _selectedChatId.value = chatId
        onChatReady(chatId)
      }.onFailure {
        _statusBanner.value = it.localizedMessage ?: "Erreur ouverture notes chiffrées."
      }
      _isBusy.value = false
    }
  }

  fun sendMessage(chat: ChatThread, plaintext: String) {
    val profile = (profileState.value as? UiState.Success)?.data
    val senderName = profile?.displayName?.ifBlank { null }
      ?: Firebase.auth.currentUser?.displayName
      ?: "Moi"
    val peerUid = chat.peerUid(currentUserId)
    val peerPub = resolvePeerPublicKey(peerUid)

    viewModelScope.launch {
      repository.sendMessage(
        chat = chat,
        peerPublicKey = peerPub,
        senderName = senderName,
        plaintext = plaintext,
      ).onFailure { err ->
        _statusBanner.value = "Échec d'envoi : ${err.localizedMessage ?: "erreur réseau"}"
      }
    }
  }

  fun updateChatSecurity(chatId: String, e2eeEnabled: Boolean, ephemeralHours: Long) {
    viewModelScope.launch {
      repository.updateChatSecurityOptions(chatId, e2eeEnabled, ephemeralHours)
        .onSuccess {
          _statusBanner.value = if (e2eeEnabled) {
            "Chiffrement E2EE activé pour cette discussion"
          } else {
            "Mode standard activé pour cette discussion"
          }
        }
        .onFailure {
          _statusBanner.value = "Impossible de mettre à jour la sécurité."
        }
    }
  }

  fun toggleContactVerified(contactUid: String, verified: Boolean) {
    viewModelScope.launch {
      repository.toggleContactVerified(contactUid, verified)
        .onSuccess {
          _statusBanner.value = if (verified) {
            "Empreinte de sécurité vérifiée"
          } else {
            "Vérification retirée"
          }
        }
    }
  }

  fun updateTheme(darkModePreset: DarkModePreset, accentPreset: AccentPreset) {
    viewModelScope.launch {
      prefsStore.saveAppearance(darkModePreset, accentPreset)
      repository.updateThemePreferences(darkModePreset, accentPreset)
    }
  }

  fun updateDefaultE2ee(enabled: Boolean) {
    viewModelScope.launch {
      prefsStore.saveE2eeDefault(enabled)
      repository.updateE2eeDefault(enabled)
    }
  }

  fun setWellbeingConfig(enabled: Boolean, dailyLimitMinutes: Int) {
    viewModelScope.launch {
      prefsStore.setWellbeingConfig(enabled, dailyLimitMinutes)
    }
  }

  suspend fun recordActiveUsageSeconds(deltaSeconds: Long, todayKey: String) {
    prefsStore.recordActiveUsageSeconds(deltaSeconds, todayKey)
  }

  fun activateFocusPause(durationMinutes: Int) {
    viewModelScope.launch {
      prefsStore.activateFocusPause(durationMinutes)
      _statusBanner.value = "Pause Focus activée pour $durationMinutes minutes"
    }
  }

  fun clearFocusPause() {
    viewModelScope.launch {
      prefsStore.clearFocusPause()
      _statusBanner.value = "Pause Focus terminée"
    }
  }

  fun grantExtraFiveMinutes() {
    viewModelScope.launch {
      prefsStore.grantExtraMinutesToday(5)
      _statusBanner.value = "+5 minutes accordées pour aujourd'hui"
    }
  }

  fun resetTodayWellbeingUsage() {
    viewModelScope.launch {
      prefsStore.resetTodayUsage()
      _statusBanner.value = "Compteur du jour réinitialisé"
    }
  }

  fun clearProfileError() {
    _profileError.value = null
  }

  fun updatePhoneAndName(phone: String, displayName: String) {
    viewModelScope.launch {
      _isBusy.value = true
      repository.updatePhoneAndName(phone, displayName)
        .onSuccess {
          _statusBanner.value = "Profil et numéro mis à jour"
        }
        .onFailure {
          _statusBanner.value = it.localizedMessage ?: "Mise à jour impossible"
        }
      _isBusy.value = false
    }
  }

  fun saveUserProfile(
    displayName: String,
    rawPhone: String,
    selectedPhotoUri: Uri?,
    contentResolver: ContentResolver,
    removePhoto: Boolean,
    onSuccess: () -> Unit = {},
  ) {
    val cleanName = displayName.trim()
    if (cleanName.isEmpty()) {
      _profileError.value = "Veuillez saisir un nom d'affichage."
      return
    }
    val currentProfile = (profileState.value as? UiState.Success)?.data
    viewModelScope.launch {
      _isBusy.value = true
      _profileError.value = null
      repository.updateUserProfile(
        displayName = cleanName,
        rawPhone = rawPhone,
        currentProfile = currentProfile,
        newPhotoUri = selectedPhotoUri,
        contentResolver = contentResolver,
        removePhoto = removePhoto,
      ).onSuccess {
        _statusBanner.value = "Profil mis à jour"
        onSuccess()
      }.onFailure { err ->
        val msg = err.localizedMessage ?: "Impossible d'enregistrer le profil."
        _profileError.value = msg
        _statusBanner.value = msg
      }
      _isBusy.value = false
    }
  }

  fun rotateKeys() {
    val profile = (profileState.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      _isBusy.value = true
      repository.rotateEncryptionKeys(profile)
        .onSuccess { (_, fp) ->
          _statusBanner.value = "Nouvelles clés ECDH générées ($fp)"
        }
        .onFailure {
          _statusBanner.value = "Rotation des clés impossible"
        }
      _isBusy.value = false
    }
  }

  fun deleteMessage(chatId: String, messageId: String) {
    viewModelScope.launch {
      repository.deleteMessage(chatId, messageId)
    }
  }

  fun setFeedSortMode(mode: StoryFeedSortMode) {
    _feedSortMode.value = mode
  }

  fun recordLocalStoryView(authorUid: String) {
    if (authorUid == currentUserId) return
    viewModelScope.launch {
      prefsStore.incrementLocalAffinity(authorUid, delta = 1)
    }
  }

  fun publishStory(
    allowedContactUids: List<String>,
    caption: String,
    subtitles: List<String>,
    filter: VideoFilterPreset,
    effect: VideoEffectPreset,
    arMask: ArMaskPreset,
    stickerText: String,
    sound: RoyaltyFreeSound,
    trimStartMs: Long,
    trimEndMs: Long,
    playbackSpeed: Double,
    dataSaverMode: Boolean,
    framesBase64: List<String>,
    localVideoUri: String?,
    challengeId: String?,
    challengeTitle: String?,
    duetParentStory: VideoStory?,
    onSuccess: () -> Unit,
  ) {
    val profile = (profileState.value as? UiState.Success)?.data
    val authorName = profile?.displayName?.ifBlank { null }
      ?: Firebase.auth.currentUser?.displayName
      ?: "Moi"
    viewModelScope.launch {
      _isBusy.value = true
      repository.publishStory(
        authorName = authorName,
        allowedContactUids = allowedContactUids,
        caption = caption,
        subtitles = subtitles,
        filter = filter,
        effect = effect,
        arMask = arMask,
        stickerText = stickerText,
        sound = sound,
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        playbackSpeed = playbackSpeed,
        dataSaverMode = dataSaverMode,
        framesBase64 = framesBase64,
        localVideoUri = localVideoUri,
        challengeId = challengeId,
        challengeTitle = challengeTitle,
        duetParentStory = duetParentStory,
      ).onSuccess {
        _statusBanner.value = if (duetParentStory != null) {
          "Duo vidéo partagé en privé !"
        } else {
          "Story vidéo publiée pour vos proches !"
        }
        onSuccess()
      }.onFailure { err ->
        _statusBanner.value = "Publication impossible : ${err.localizedMessage ?: "erreur"}"
      }
      _isBusy.value = false
    }
  }

  fun toggleStoryLike(story: VideoStory) {
    viewModelScope.launch {
      if (currentUserId !in story.likedByUids && story.authorUid != currentUserId) {
        prefsStore.incrementLocalAffinity(story.authorUid, delta = 3)
      }
      repository.toggleStoryLike(story).onFailure {
        _statusBanner.value = "Impossible de réagir à cette story."
      }
    }
  }

  fun deleteStory(storyId: String) {
    viewModelScope.launch {
      repository.deleteStory(storyId).onSuccess {
        _statusBanner.value = "Story supprimée"
      }
    }
  }

  fun createChallenge(
    title: String,
    description: String,
    badgeEmoji: String,
    durationDays: Long,
    invitedContactUids: List<String>,
    onSuccess: () -> Unit,
  ) {
    val profile = (profileState.value as? UiState.Success)?.data
    val creatorName = profile?.displayName?.ifBlank { null }
      ?: Firebase.auth.currentUser?.displayName
      ?: "Moi"
    viewModelScope.launch {
      _isBusy.value = true
      repository.createChallenge(
        creatorName = creatorName,
        title = title,
        description = description,
        badgeEmoji = badgeEmoji,
        durationDays = durationDays,
        invitedContactUids = invitedContactUids,
      ).onSuccess {
        _statusBanner.value = "Défi privé lancé auprès de vos amis !"
        onSuccess()
      }.onFailure { err ->
        _statusBanner.value = err.localizedMessage ?: "Création du défi impossible"
      }
      _isBusy.value = false
    }
  }

  fun deleteChallenge(challengeId: String) {
    viewModelScope.launch {
      repository.deleteChallenge(challengeId).onSuccess {
        _statusBanner.value = "Défi privé supprimé"
      }
    }
  }

  fun replyToStoryInPrivateChat(
    story: VideoStory,
    replyText: String,
    onChatOpened: (String) -> Unit,
  ) {
    val profile = (profileState.value as? UiState.Success)?.data ?: PrivateUserProfile(
      userId = currentUserId,
      displayName = Firebase.auth.currentUser?.displayName ?: "Moi",
    )
    viewModelScope.launch {
      _isBusy.value = true
      val dir = repository.getDirectoryEntry(story.authorUid).getOrNull()
      val targetName = dir?.displayName ?: story.authorName
      val targetPub = dir?.publicKey ?: resolvePeerPublicKey(story.authorUid).orEmpty()
      val targetFp = dir?.keyFingerprint ?: resolvePeerFingerprint(story.authorUid).orEmpty()

      repository.addContactAndStartChat(
        myProfile = profile,
        targetUid = story.authorUid,
        targetName = targetName,
        maskedPhone = dir?.maskedPhone.orEmpty(),
        targetPublicKey = targetPub,
        targetFingerprint = targetFp,
        targetPhotoUrl = dir?.photoUrl.orEmpty(),
      ).onSuccess { chatId ->
        val chats = (chatsState.value as? UiState.Success)?.data.orEmpty()
        val existingChat = chats.firstOrNull { it.id == chatId }
          ?: ChatThread(
            id = chatId,
            participantUids = if (story.authorUid == currentUserId) listOf(currentUserId) else listOf(currentUserId, story.authorUid).sorted(),
            participantNames = mapOf(currentUserId to profile.displayName, story.authorUid to targetName),
            e2eeEnabled = profile.e2eeDefault,
          )
        val formattedReply = "🎬 Réponse à votre story « ${story.caption.ifBlank { "Moment" }.take(30)} » : $replyText"
        repository.sendMessage(
          chat = existingChat,
          peerPublicKey = targetPub.takeIf { it.isNotBlank() },
          senderName = profile.displayName.ifBlank { "Moi" },
          plaintext = formattedReply,
        )
        _selectedChatId.value = chatId
        onChatOpened(chatId)
      }.onFailure {
        _statusBanner.value = "Impossible d'envoyer la réponse chiffrée."
      }
      _isBusy.value = false
    }
  }

  private companion object {
    const val TAG = "VesperVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}

package com.example.ui.stories

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ContactEntry
import com.example.data.model.PrivateChallenge
import com.example.data.model.RoyaltyFreeSound
import com.example.data.model.StoryFeedSortMode
import com.example.data.model.UiState
import com.example.data.model.VideoStory
import com.example.media.VideoProcessingManager
import com.example.ui.main.VesperAvatar

@Composable
fun StoriesAndChallengesScreen(
  currentUserId: String,
  storiesState: UiState<List<VideoStory>>,
  challengesState: UiState<List<PrivateChallenge>>,
  contacts: List<ContactEntry>,
  sortMode: StoryFeedSortMode,
  initialSubTab: Int = 0,
  initialStoryId: String? = null,
  isBusy: Boolean,
  onChangeSortMode: (StoryFeedSortMode) -> Unit,
  onStoryViewed: (String) -> Unit,
  onToggleLike: (VideoStory) -> Unit,
  onDeleteStory: (String) -> Unit,
  onOpenNewStory: () -> Unit,
  onOpenDuet: (VideoStory) -> Unit,
  onJoinChallenge: (PrivateChallenge) -> Unit,
  onReplyInChat: (VideoStory, String) -> Unit,
  onCreateChallenge: (String, String, String, Long, List<String>, () -> Unit) -> Unit,
  onDeleteChallenge: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var activeSubTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
  var isMuted by remember { mutableStateOf(false) }
  var replyTargetStory by remember { mutableStateOf<VideoStory?>(null) }
  var showNewChallengeSheet by remember { mutableStateOf(false) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding(),
    ) {
      // Compact Header with Sub-Mode Selector
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = activeSubTab == 0,
            onClick = { activeSubTab = 0 },
            leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Stories") },
            modifier = Modifier.testTag("subtab_stories"),
          )
          FilterChip(
            selected = activeSubTab == 1,
            onClick = { activeSubTab = 1 },
            leadingIcon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Défis privés") },
            modifier = Modifier.testTag("subtab_challenges"),
          )
        }

        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable {
              if (activeSubTab == 0) onOpenNewStory() else showNewChallengeSheet = true
            }
            .testTag("create_moment_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Rounded.Add,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (activeSubTab == 0) "Créer" else "Nouveau défi",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      if (activeSubTab == 0) {
        // Privacy-preserving sort selector (Chronological vs On-device Local Affinity)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StoryFeedSortMode.entries.forEach { mode ->
            FilterChip(
              selected = sortMode == mode,
              onClick = { onChangeSortMode(mode) },
              label = { Text(mode.labelFr) },
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Rounded.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = sortMode.subtitleFr,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (storiesState) {
          is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }
          is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
              Text(storiesState.message, color = MaterialTheme.colorScheme.error)
            }
          }
          is UiState.Success -> {
            val stories = storiesState.data
            if (stories.isEmpty()) {
              EmptyStoriesState(onCreateStory = onOpenNewStory)
            } else {
              val initialPage = remember(initialStoryId, stories.size) {
                if (initialStoryId != null) stories.indexOfFirst { it.id == initialStoryId }.coerceAtLeast(0) else 0
              }
              val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { stories.size })

              LaunchedEffect(pagerState.currentPage, stories) {
                val activeStory = stories.getOrNull(pagerState.currentPage)
                if (activeStory != null) {
                  onStoryViewed(activeStory.authorUid)
                }
              }

              VerticalPager(
                state = pagerState,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 6.dp),
              ) { pageIdx ->
                val story = stories[pageIdx]
                val isActive = pageIdx == pagerState.currentPage
                val isLiked = currentUserId in story.likedByUids
                val isMine = story.authorUid == currentUserId

                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(28.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp)),
                ) {
                  StoryVideoPlayerSurface(
                    story = story,
                    isActivePage = isActive,
                    isMuted = isMuted,
                  )

                  // Top Author & Privacy Pill
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(top = 24.dp, start = 14.dp, end = 14.dp)
                      .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Surface(
                      color = Color.Black.copy(alpha = 0.56f),
                      shape = RoundedCornerShape(50),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        VesperAvatar(
                          name = story.authorName,
                          uid = story.authorUid,
                          size = 28.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                          Text(
                            text = story.authorName,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                          )
                          Text(
                            text = "Privé • ${story.allowedUids.size} proche(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6EE7B7),
                          )
                        }
                      }
                    }

                    IconButton(
                      onClick = { isMuted = !isMuted },
                      modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)),
                    ) {
                      Icon(
                        imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "Activer le son" else "Couper le son",
                        tint = Color.White,
                      )
                    }
                  }

                  // Right Vertical TikTok-style Action Rail
                  Column(
                    modifier = Modifier
                      .align(Alignment.BottomEnd)
                      .padding(end = 12.dp, bottom = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                  ) {
                    StoryRailButton(
                      icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                      label = "${story.likedByUids.size}",
                      tint = if (isLiked) Color(0xFFF43F5E) else Color.White,
                      onClick = { onToggleLike(story) },
                      testTag = "story_like_${story.id}",
                    )
                    StoryRailButton(
                      icon = Icons.Rounded.Splitscreen,
                      label = "Duo",
                      tint = Color.White,
                      onClick = { onOpenDuet(story) },
                      testTag = "story_duet_${story.id}",
                    )
                    StoryRailButton(
                      icon = Icons.AutoMirrored.Rounded.Chat,
                      label = "Répondre",
                      tint = Color.White,
                      onClick = { replyTargetStory = story },
                      testTag = "story_reply_${story.id}",
                    )
                    if (isMine) {
                      StoryRailButton(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Suppr.",
                        tint = Color(0xFFFCA5A5),
                        onClick = { onDeleteStory(story.id) },
                        testTag = "story_delete_${story.id}",
                      )
                    }
                  }

                  // Bottom Metadata & Caption Gradient
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .align(Alignment.BottomStart)
                      .background(
                        Brush.verticalGradient(
                          colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                        )
                      )
                      .padding(start = 16.dp, end = 80.dp, top = 28.dp, bottom = 18.dp),
                  ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                      if (story.challengeTitle.isNotBlank()) {
                        Surface(
                          shape = RoundedCornerShape(50),
                          color = MaterialTheme.colorScheme.primary,
                        ) {
                          Text(
                            text = "🏆 Défi : ${story.challengeTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                          )
                        }
                      }
                      if (story.isDuet()) {
                        Surface(
                          shape = RoundedCornerShape(50),
                          color = Color.White.copy(alpha = 0.2f),
                        ) {
                          Text(
                            text = "👥 Duo côte à côte avec ${story.duetParentAuthorName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                          )
                        }
                      }
                      if (story.caption.isNotBlank()) {
                        Text(
                          text = story.caption,
                          style = MaterialTheme.typography.bodyLarge,
                          color = Color.White,
                          fontWeight = FontWeight.Medium,
                        )
                      }
                      Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        val sound = story.soundPreset()
                        if (sound != RoyaltyFreeSound.NONE) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                              Icons.Rounded.MusicNote,
                              contentDescription = null,
                              tint = Color(0xFF6EE7B7),
                              modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                              text = sound.titleFr,
                              style = MaterialTheme.typography.labelSmall,
                              color = Color(0xFF6EE7B7),
                            )
                          }
                        }
                        if (story.dataSaverMode) {
                          Text(
                            text = "• Éco data",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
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
      } else {
        // SubTab 1: Private Weekly Challenges between friends
        val allStories = (storiesState as? UiState.Success)?.data.orEmpty()
        when (challengesState) {
          is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }
          is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
              Text(challengesState.message, color = MaterialTheme.colorScheme.error)
            }
          }
          is UiState.Success -> {
            val challenges = challengesState.data
            if (challenges.isEmpty()) {
              EmptyChallengesState(onCreateChallenge = { showNewChallengeSheet = true })
            } else {
              LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
              ) {
                items(challenges, key = { it.id }) { challenge ->
                  val linkedStories = allStories.filter { it.challengeId == challenge.id }
                  ChallengeCard(
                    challenge = challenge,
                    linkedStories = linkedStories,
                    isOwner = challenge.creatorUid == currentUserId,
                    onJoin = { onJoinChallenge(challenge) },
                    onDelete = { onDeleteChallenge(challenge.id) },
                  )
                }
              }
            }
          }
        }
      }
    }

    if (activeSubTab == 1) {
      FloatingActionButton(
        onClick = { showNewChallengeSheet = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = CircleShape,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(20.dp)
          .testTag("new_challenge_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Lancer un défi privé")
      }
    }
  }

  replyTargetStory?.let { target ->
    var replyText by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { replyTargetStory = null },
      title = { Text("Répondre en privé (E2EE)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Votre réponse sera chiffrée de bout en bout et envoyée dans votre discussion privée avec ${target.authorName}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = replyText,
            onValueChange = { replyText = it },
            label = { Text("Votre message...") },
            singleLine = false,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("story_reply_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val clean = replyText.trim()
            if (clean.isNotEmpty()) {
              onReplyInChat(target, clean)
              replyTargetStory = null
            }
          },
          enabled = replyText.isNotBlank(),
        ) {
          Text("Envoyer")
        }
      },
      dismissButton = {
        TextButton(onClick = { replyTargetStory = null }) { Text("Annuler") }
      },
    )
  }

  if (showNewChallengeSheet) {
    CreatePrivateChallengeSheet(
      contacts = contacts,
      isBusy = isBusy,
      onDismiss = { showNewChallengeSheet = false },
      onCreate = { title, desc, emoji, days, invitedUids ->
        onCreateChallenge(title, desc, emoji, days, invitedUids) {
          showNewChallengeSheet = false
        }
      },
    )
  }
}

@Composable
private fun StoryRailButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit,
  testTag: String,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(4.dp)
      .testTag(testTag),
  ) {
    Surface(
      shape = CircleShape,
      color = Color.Black.copy(alpha = 0.48f),
      modifier = Modifier.size(46.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
      }
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = Color.White,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
private fun EmptyStoriesState(onCreateStory: () -> Unit) {
  Column(
    modifier = Modifier.fillMaxSize().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer,
      modifier = Modifier.size(84.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          Icons.Rounded.PlayCircleOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(42.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(18.dp))
    Text(
      text = "Stories vidéo privées",
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = "Partagez des courtes vidéos avec effets AR, filtres, sous-titres et sons libres de droits, visibles uniquement par vos contacts.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(20.dp))
    Button(
      onClick = onCreateStory,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.height(50.dp).testTag("empty_create_story_button"),
    ) {
      Icon(Icons.Rounded.Videocam, contentDescription = null)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Créer une story vidéo")
    }
  }
}

@Composable
private fun EmptyChallengesState(onCreateChallenge: () -> Unit) {
  Column(
    modifier = Modifier.fillMaxSize().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer,
      modifier = Modifier.size(84.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          Icons.Rounded.EmojiEvents,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(42.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(18.dp))
    Text(
      text = "Défis privés entre amis",
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = "Lancez un défi vidéo de la semaine réservé uniquement à vos proches (zéro visibilité publique).",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(20.dp))
    Button(
      onClick = onCreateChallenge,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.height(50.dp),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = null)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Lancer un défi de la semaine")
    }
  }
}

@Composable
private fun ChallengeCard(
  challenge: PrivateChallenge,
  linkedStories: List<VideoStory>,
  isOwner: Boolean,
  onJoin: () -> Unit,
  onDelete: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(46.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(challenge.badgeEmoji, style = MaterialTheme.typography.titleLarge)
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(challenge.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
              text = "Par ${challenge.creatorName} • ${challenge.durationDays}j • ${challenge.participantUids.size} amis",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (isOwner) {
          IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer le défi", tint = MaterialTheme.colorScheme.error)
          }
        }
      }

      if (challenge.description.isNotBlank()) {
        Text(
          text = challenge.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      if (linkedStories.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          linkedStories.take(6).forEach { entry ->
            val bmp = remember(entry.framesBase64.firstOrNull()) {
              entry.framesBase64.firstOrNull()?.let { VideoProcessingManager.decodeBase64Frame(it) }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Box(
                modifier = Modifier
                  .size(width = 62.dp, height = 84.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant),
              ) {
                if (bmp != null) {
                  Image(
                    bitmap = bmp,
                    contentDescription = entry.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
              }
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = entry.authorName.take(10),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "${maxOf(challenge.submissionCount, linkedStories.size.toLong())} vidéo(s) partagée(s)",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Button(
          onClick = onJoin,
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Relever le défi")
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePrivateChallengeSheet(
  contacts: List<ContactEntry>,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onCreate: (String, String, String, Long, List<String>) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var title by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var selectedEmoji by remember { mutableStateOf("⚡") }
  var durationDays by remember { mutableLongStateOf(7L) }
  var invitedUids by remember(contacts) {
    mutableStateOf(contacts.map { it.contactUid }.toSet())
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 24.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Nouveau défi privé", style = MaterialTheme.typography.headlineSmall)
      Text(
        text = "Partagé exclusivement avec les amis invités.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("⚡", "☕", "🏃", "🎵", "🍳", "🎨").forEach { emoji ->
          FilterChip(
            selected = selectedEmoji == emoji,
            onClick = { selectedEmoji = emoji },
            label = { Text(emoji) },
          )
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it.take(80) },
        label = { Text("Titre du défi") },
        placeholder = { Text("Ex : Pause café en 5 secondes") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("challenge_title_input"),
      )

      OutlinedTextField(
        value = description,
        onValueChange = { description = it.take(300) },
        label = { Text("Règles du défi") },
        placeholder = { Text("Filmez votre moment avec un filtre ou masque AR !") },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1L to "24h", 3L to "3 jours", 7L to "7 jours", 14L to "14 jours").forEach { (d, lbl) ->
          FilterChip(
            selected = durationDays == d,
            onClick = { durationDays = d },
            label = { Text(lbl) },
          )
        }
      }

      if (contacts.isNotEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Amis invités (${invitedUids.size})", style = MaterialTheme.typography.labelLarge)
        }
        contacts.take(6).forEach { contact ->
          val checked = contact.contactUid in invitedUids
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(contact.displayName, style = MaterialTheme.typography.bodyMedium)
            Checkbox(
              checked = checked,
              onCheckedChange = {
                invitedUids = if (checked) invitedUids - contact.contactUid else invitedUids + contact.contactUid
              },
            )
          }
        }
      }

      Button(
        onClick = { onCreate(title, description, selectedEmoji, durationDays, invitedUids.toList()) },
        enabled = !isBusy && title.isNotBlank(),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_challenge_submit"),
      ) {
        Text("Lancer le défi privé")
      }
    }
  }
}

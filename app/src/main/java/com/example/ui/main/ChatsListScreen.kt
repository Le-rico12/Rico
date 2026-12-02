package com.example.ui.main

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChatThread
import com.example.data.model.ContactEntry
import com.example.data.model.DarkModePreset
import com.example.data.model.DirectoryEntry
import com.example.data.model.PrivateUserProfile
import com.example.data.model.UiState
import com.example.data.model.VideoStory
import com.example.data.preferences.WellbeingPrefs
import com.example.ui.theme.LocalVesperColors
import com.example.ui.wellbeing.formatDurationShortFr

@Composable
fun ChatsListScreen(
  currentUserId: String,
  chatsState: UiState<List<ChatThread>>,
  contacts: List<ContactEntry>,
  stories: List<VideoStory>,
  selectedChatId: String?,
  searchQuery: String,
  activePreset: DarkModePreset,
  resolvePreview: (ChatThread) -> String,
  onSearchQueryChange: (String) -> Unit,
  onSelectChat: (String) -> Unit,
  onOpenNewChat: () -> Unit,
  onOpenStory: (String) -> Unit,
  onCreateStory: () -> Unit,
  currentUserProfile: PrivateUserProfile? = null,
  directoryPeers: Map<String, DirectoryEntry> = emptyMap(),
  onOpenProfile: () -> Unit = {},
  wellbeingPrefs: WellbeingPrefs? = null,
  nowTickMs: Long = System.currentTimeMillis(),
  onOpenWellbeing: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val vesperColors = LocalVesperColors.current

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
      // Simplified streamlined header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "Vesper",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Thème ${activePreset.labelFr} • Temps réel",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = vesperColors.encryptedBadgeBg,
            modifier = Modifier.border(
              1.dp,
              MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
              RoundedCornerShape(50),
            ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = vesperColors.encryptedBadgeFg,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "E2EE",
                style = MaterialTheme.typography.labelMedium,
                color = vesperColors.encryptedBadgeFg,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .clickable(onClick = onOpenProfile)
              .testTag("header_profile_button"),
          ) {
            VesperAvatar(
              name = currentUserProfile?.displayName?.ifBlank { "Moi" } ?: "Moi",
              uid = currentUserId,
              size = 42.dp,
              photoUrl = currentUserProfile?.photoUrl.orEmpty(),
            )
          }
        }
      }

      if (wellbeingPrefs?.enabled == true) {
        val remSec = wellbeingPrefs.remainingSeconds(WellbeingPrefs.currentDateKey(nowTickMs))
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenWellbeing)
            .testTag("chats_wellbeing_pill"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.HourglassTop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Limiteur actif • ${formatDurationShortFr(remSec)} restantes aujourd'hui",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
            Text(
              text = "Régler",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      // Search bar
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text("Rechercher une discussion...") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchQueryChange("") }) {
              Icon(Icons.Rounded.Close, contentDescription = "Effacer la recherche")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedContainerColor = MaterialTheme.colorScheme.surface,
          focusedBorderColor = MaterialTheme.colorScheme.primary,
          unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .testTag("chats_search_input"),
      )

      Spacer(modifier = Modifier.height(12.dp))

      // Private Contact Video Stories Ring Strip
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        item {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = onCreateStory)
              .padding(horizontal = 4.dp, vertical = 2.dp)
              .testTag("story_strip_create"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Créer une story vidéo",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Ma Story",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
            )
          }
        }
        items(stories.take(12), key = { it.id }) { story ->
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .width(64.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable { onOpenStory(story.id) }
              .padding(vertical = 2.dp)
              .testTag("story_ring_${story.id}"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(54.dp)
                .border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                .padding(3.dp),
            ) {
              val storyPhotoUrl = if (story.authorUid == currentUserId) {
                currentUserProfile?.photoUrl.orEmpty()
              } else {
                contacts.firstOrNull { it.contactUid == story.authorUid }?.photoUrl
                  ?.takeIf { it.isNotBlank() }
                  ?: directoryPeers[story.authorUid]?.photoUrl.orEmpty()
              }
              VesperAvatar(
                name = story.authorName,
                uid = story.authorUid,
                size = 46.dp,
                photoUrl = storyPhotoUrl,
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = if (story.authorUid == currentUserId) "Moi" else story.authorName,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      when (chatsState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        }
        is UiState.Error -> {
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = chatsState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
          }
        }
        is UiState.Success -> {
          val filtered = chatsState.data.filter { chat ->
            if (searchQuery.isBlank()) true
            else chat.displayTitle(currentUserId).contains(searchQuery, ignoreCase = true)
          }

          if (filtered.isEmpty()) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_vesper_empty_chats_1795721286725),
                contentDescription = "Aucune conversation",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(160.dp)
                  .clip(RoundedCornerShape(28.dp)),
              )
              Spacer(modifier = Modifier.height(20.dp))
              Text(
                text = "Aucune discussion trouvée",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Appuyez sur + pour ajouter un ami via son numéro de téléphone et démarrer un échange chiffré.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            LazyColumn(
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              items(filtered, key = { it.id }) { chat ->
                val peerUid = chat.peerUid(currentUserId)
                val isSelf = chat.isSelfChat(currentUserId)
                val isVerified = contacts.firstOrNull { it.contactUid == peerUid }?.verifiedKey == true
                val isSelected = chat.id == selectedChatId
                val title = chat.displayTitle(currentUserId)
                val preview = resolvePreview(chat)

                val peerPhotoUrl = when {
                  isSelf -> currentUserProfile?.photoUrl.orEmpty()
                  else -> contacts.firstOrNull { it.contactUid == peerUid }?.photoUrl
                    ?.takeIf { it.isNotBlank() }
                    ?: directoryPeers[peerUid]?.photoUrl.orEmpty()
                }

                ChatRowCard(
                  title = title,
                  preview = preview,
                  timeLabel = formatMessageTime(chat.updatedAt ?: chat.createdAt),
                  peerUid = peerUid,
                  peerPhotoUrl = peerPhotoUrl,
                  isSelfVault = isSelf,
                  isVerified = isVerified,
                  e2eeEnabled = chat.e2eeEnabled,
                  ephemeralHours = chat.ephemeralHours,
                  isSelected = isSelected,
                  onClick = { onSelectChat(chat.id) },
                )
              }
            }
          }
        }
      }
    }

    FloatingActionButton(
      onClick = onOpenNewChat,
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      shape = CircleShape,
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(20.dp)
        .testTag("new_chat_fab"),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = "Nouvelle discussion")
    }
  }
}

@Composable
private fun ChatRowCard(
  title: String,
  preview: String,
  timeLabel: String,
  peerUid: String,
  peerPhotoUrl: String,
  isSelfVault: Boolean,
  isVerified: Boolean,
  e2eeEnabled: Boolean,
  ephemeralHours: Long,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val vesperColors = LocalVesperColors.current
  val borderColor = if (isSelected) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
  }
  val containerColor = if (isSelected) {
    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
  } else {
    MaterialTheme.colorScheme.surface
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = containerColor,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, borderColor, RoundedCornerShape(20.dp))
      .clip(RoundedCornerShape(20.dp))
      .clickable(onClick = onClick)
      .testTag("chat_item_$peerUid"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      VesperAvatar(
        name = title,
        uid = peerUid,
        size = 50.dp,
        photoUrl = peerPhotoUrl,
        isSelfVault = isSelfVault,
        isVerified = isVerified,
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = timeLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = if (e2eeEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            contentDescription = if (e2eeEnabled) "Chiffré" else "Standard",
            tint = if (e2eeEnabled) vesperColors.encryptedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = preview,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (ephemeralHours > 0L) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Timer,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = if (ephemeralHours == 24L) "24h" else "7j",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    }
  }
}

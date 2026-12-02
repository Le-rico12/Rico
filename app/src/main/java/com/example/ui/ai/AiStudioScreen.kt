package com.example.ui.ai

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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiStudioModule
import com.example.data.model.ChatThread
import com.example.ui.main.VesperAvatar
import com.example.ui.theme.LocalVesperColors

@Composable
fun AiStudioScreen(
  aiViewModel: AiStudioViewModel,
  currentUserId: String,
  chats: List<ChatThread>,
  onSendMessageToChat: (ChatThread, String) -> Unit,
  onUseVideoInStory: (String) -> Unit,
  onShowFeedback: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val vesperColors = LocalVesperColors.current
  val selectedModule by aiViewModel.selectedModule.collectAsStateWithLifecycle()
  var pendingShareText by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.background,
          )
        )
      )
      .statusBarsPadding(),
  ) {
    // Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = CircleShape,
        color = vesperColors.encryptedBadgeBg,
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = vesperColors.encryptedBadgeFg,
          )
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Studio IA Vesper",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Gemini • Lyria • Live API • Google Maps",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Horizontal feature selector pills
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      items(AiStudioModule.entries) { module ->
        FilterChip(
          selected = selectedModule == module,
          onClick = { aiViewModel.selectModule(module) },
          leadingIcon = {
            Icon(
              imageVector = iconForModule(module),
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = { Text(module.label) },
          modifier = Modifier.testTag("ai_module_${module.name.lowercase()}"),
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (selectedModule) {
        AiStudioModule.CHATBOT -> {
          AiChatbotModule(
            viewModel = aiViewModel,
            onShareTextToVesperChat = { pendingShareText = it },
            onShowFeedback = onShowFeedback,
          )
        }
        AiStudioModule.VOICE_LIVE -> {
          AiLiveVoiceModule(viewModel = aiViewModel)
        }
        AiStudioModule.IMAGE -> {
          AiImageModule(viewModel = aiViewModel)
        }
        AiStudioModule.VIDEO -> {
          AiVideoModule(
            viewModel = aiViewModel,
            onUseVideoInStory = onUseVideoInStory,
          )
        }
        AiStudioModule.MUSIC -> {
          AiMusicModule(
            viewModel = aiViewModel,
            onShareTrackInfo = { pendingShareText = it },
          )
        }
        AiStudioModule.TRANSCRIBE -> {
          AiTranscribeModule(
            viewModel = aiViewModel,
            onShareTranscription = { pendingShareText = it },
            onShowFeedback = onShowFeedback,
          )
        }
        AiStudioModule.MAPS -> {
          AiMapsModule(
            viewModel = aiViewModel,
            onSharePlaceInfo = { pendingShareText = it },
          )
        }
      }
    }
  }

  pendingShareText?.let { textToShare ->
    ShareAiOutputToChatSheet(
      currentUserId = currentUserId,
      chats = chats,
      previewText = textToShare,
      onDismiss = { pendingShareText = null },
      onSelectChat = { chat ->
        onSendMessageToChat(chat, textToShare)
        pendingShareText = null
      },
    )
  }
}

private fun iconForModule(module: AiStudioModule): ImageVector = when (module) {
  AiStudioModule.CHATBOT -> Icons.Rounded.SmartToy
  AiStudioModule.VOICE_LIVE -> Icons.Rounded.RecordVoiceOver
  AiStudioModule.IMAGE -> Icons.Rounded.Image
  AiStudioModule.VIDEO -> Icons.Rounded.Movie
  AiStudioModule.MUSIC -> Icons.Rounded.MusicNote
  AiStudioModule.TRANSCRIBE -> Icons.Rounded.Mic
  AiStudioModule.MAPS -> Icons.Rounded.LocationOn
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareAiOutputToChatSheet(
  currentUserId: String,
  chats: List<ChatThread>,
  previewText: String,
  onDismiss: () -> Unit,
  onSelectChat: (ChatThread) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val vesperColors = LocalVesperColors.current

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Envoyer dans une discussion Vesper",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = previewText,
          style = MaterialTheme.typography.bodySmall,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(12.dp),
        )
      }
      HorizontalDivider(color = vesperColors.subtleDivider)
      if (chats.isEmpty()) {
        Text(
          text = "Aucune discussion disponible. Créez d'abord une discussion dans l'onglet Messages.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.height(260.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(chats, key = { it.id }) { chat ->
            val title = chat.displayTitle(currentUserId)
            val peerUid = chat.peerUid(currentUserId)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onSelectChat(chat) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              VesperAvatar(
                name = title,
                uid = peerUid,
                size = 40.dp,
                isSelfVault = chat.isSelfChat(currentUserId),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
              )
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Envoyer à $title",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }
}

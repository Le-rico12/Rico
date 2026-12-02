package com.example.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatThread
import com.example.data.model.DecryptedMessage
import com.example.data.model.UiState
import com.example.ui.ai.AiStudioViewModel
import com.example.ui.ai.AiTranscribeModule
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVesperColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
  currentUserId: String,
  chat: ChatThread,
  messagesState: UiState<List<DecryptedMessage>>,
  safetyNumber: String?,
  isContactVerified: Boolean,
  showBackButton: Boolean,
  onBack: () -> Unit,
  onSendMessage: (String) -> Unit,
  onUpdateSecurity: (Boolean, Long) -> Unit,
  onToggleContactVerified: (Boolean) -> Unit,
  onDeleteMessage: (String) -> Unit,
  peerPhotoUrl: String = "",
  aiViewModel: AiStudioViewModel? = null,
  modifier: Modifier = Modifier,
) {
  val vesperColors = LocalVesperColors.current
  val listState = rememberLazyListState()
  var messageDraft by remember(chat.id) { mutableStateOf("") }
  var showSecuritySheet by remember { mutableStateOf(false) }
  var showTranscribeSheet by remember { mutableStateOf(false) }
  var inspectedMessage by remember { mutableStateOf<DecryptedMessage?>(null) }

  val title = chat.displayTitle(currentUserId)
  val peerUid = chat.peerUid(currentUserId)
  val isSelf = chat.isSelfChat(currentUserId)

  val messageCount = (messagesState as? UiState.Success)?.data?.size ?: 0
  LaunchedEffect(messageCount) {
    if (messageCount > 0) {
      listState.animateScrollToItem(messageCount - 1)
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.background,
          )
        )
      )
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding(),
  ) {
    // Chat Header
    Surface(
      color = vesperColors.surfaceGlass,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (showBackButton) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Retour aux discussions",
              )
            }
          } else {
            Spacer(modifier = Modifier.width(8.dp))
          }

          VesperAvatar(
            name = title,
            uid = peerUid,
            size = 42.dp,
            photoUrl = peerPhotoUrl,
            isSelfVault = isSelf,
            isVerified = isContactVerified,
          )
          Spacer(modifier = Modifier.width(12.dp))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = if (chat.e2eeEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = if (chat.e2eeEnabled) vesperColors.encryptedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (chat.e2eeEnabled) "Chiffré AES-256-GCM" else "Mode standard",
                style = MaterialTheme.typography.bodySmall,
                color = if (chat.e2eeEnabled) vesperColors.encryptedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (chat.ephemeralHours > 0L) {
                Text(
                  text = " • ${if (chat.ephemeralHours == 24L) "24h" else "7j"}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          IconButton(
            onClick = { showSecuritySheet = true },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("chat_security_options_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Security,
              contentDescription = "Options de chiffrement",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        HorizontalDivider(color = vesperColors.subtleDivider)
      }
    }

    // Messages Feed
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (messagesState) {
        is UiState.Loading -> {
          CircularProgressIndicator(
            modifier = Modifier.align(Alignment.Center),
            color = MaterialTheme.colorScheme.primary,
          )
        }
        is UiState.Error -> {
          Text(
            text = messagesState.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
          )
        }
        is UiState.Success -> {
          val messages = messagesState.data
          if (messages.isEmpty()) {
            Column(
              modifier = Modifier.align(Alignment.Center).padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Surface(
                shape = CircleShape,
                color = vesperColors.encryptedBadgeBg,
                modifier = Modifier.size(64.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.EnhancedEncryption,
                    contentDescription = null,
                    tint = vesperColors.encryptedBadgeFg,
                    modifier = Modifier.size(30.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(14.dp))
              Text(
                text = if (chat.e2eeEnabled) "Canal chiffré de bout en bout" else "Nouvelle discussion",
                style = MaterialTheme.typography.titleMedium,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Les messages sont chiffrés localement avec ECDH P-256 et AES-GCM avant d'être envoyés sur Firebase.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            LazyColumn(
              state = listState,
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              items(messages, key = { it.raw.id }) { msg ->
                val isMine = msg.raw.senderId == currentUserId
                MessageBubble(
                  message = msg,
                  isMine = isMine,
                  onInspect = { inspectedMessage = msg },
                )
              }
            }
          }
        }
      }
    }

    // Composer Bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 3.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        OutlinedTextField(
          value = messageDraft,
          onValueChange = { messageDraft = it },
          placeholder = {
            Text(
              if (chat.e2eeEnabled) "Message chiffré E2EE..." else "Écrire un message..."
            )
          },
          leadingIcon = {
            Icon(
              imageVector = if (chat.e2eeEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
              contentDescription = null,
              tint = if (chat.e2eeEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          },
          maxLines = 4,
          shape = RoundedCornerShape(24.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("message_input"),
        )
        if (aiViewModel != null) {
          Spacer(modifier = Modifier.width(4.dp))
          IconButton(
            onClick = { showTranscribeSheet = true },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("chat_mic_transcribe_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Mic,
              contentDescription = "Dicter un message avec Gemini",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Surface(
          shape = CircleShape,
          color = if (messageDraft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .size(50.dp)
            .clip(CircleShape),
        ) {
          IconButton(
            onClick = {
              val toSend = messageDraft.trim()
              if (toSend.isNotEmpty()) {
                onSendMessage(toSend)
                messageDraft = ""
              }
            },
            enabled = messageDraft.isNotBlank(),
            modifier = Modifier.fillMaxSize().testTag("send_message_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = "Envoyer le message",
              tint = if (messageDraft.isNotBlank()) {
                MaterialTheme.colorScheme.onPrimary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            )
          }
        }
      }
    }
  }

  if (showSecuritySheet) {
    ChatSecurityOptionsSheet(
      chat = chat,
      safetyNumber = safetyNumber,
      isSelf = isSelf,
      isContactVerified = isContactVerified,
      onDismiss = { showSecuritySheet = false },
      onUpdateSecurity = { e2ee, hours ->
        onUpdateSecurity(e2ee, hours)
      },
      onToggleVerified = onToggleContactVerified,
    )
  }

  if (showTranscribeSheet && aiViewModel != null) {
    val transcribeSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showTranscribeSheet = false },
      sheetState = transcribeSheetState,
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .height(520.dp)
          .navigationBarsPadding(),
      ) {
        AiTranscribeModule(
          viewModel = aiViewModel,
          onShareTranscription = { transcribed ->
            messageDraft = if (messageDraft.isBlank()) transcribed else "$messageDraft $transcribed"
            showTranscribeSheet = false
          },
          onShowFeedback = {},
        )
      }
    }
  }

  inspectedMessage?.let { msg ->
    AlertDialog(
      onDismissRequest = { inspectedMessage = null },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = if (msg.raw.encrypted) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Inspecteur E2EE")
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = if (msg.raw.encrypted) {
              "Statut : Chiffré de bout en bout (ECDH P-256 + AES-256-GCM)"
            } else {
              "Statut : Message standard (non chiffré)"
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          if (msg.raw.keyFingerprint.isNotBlank()) {
            Text(
              text = "Empreinte clé : ${msg.raw.keyFingerprint}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            )
          }
          if (msg.raw.encrypted) {
            Text(
              text = "Vecteur IV (Base64) : ${msg.raw.iv}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "Texte chiffré stocké sur Firebase :\n${msg.raw.content.take(120)}${if (msg.raw.content.length > 120) "..." else ""}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { inspectedMessage = null }) {
          Text("Fermer")
        }
      },
      dismissButton = {
        if (msg.raw.senderId == currentUserId) {
          TextButton(
            onClick = {
              onDeleteMessage(msg.raw.id)
              inspectedMessage = null
            }
          ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Supprimer", color = MaterialTheme.colorScheme.error)
          }
        }
      },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
  message: DecryptedMessage,
  isMine: Boolean,
  onInspect: () -> Unit,
) {
  val vesperColors = LocalVesperColors.current
  val bubbleShape = if (isMine) {
    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
  } else {
    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
  ) {
    Surface(
      shape = bubbleShape,
      color = if (isMine) vesperColors.outgoingBubble else vesperColors.incomingBubble,
      modifier = Modifier
        .widthIn(max = 310.dp)
        .clip(bubbleShape)
        .combinedClickable(
          onClick = onInspect,
          onLongClick = onInspect,
        ),
    ) {
      Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(
          text = message.displayText,
          style = MaterialTheme.typography.bodyLarge,
          color = if (message.decryptionFailed) {
            MaterialTheme.colorScheme.error
          } else if (isMine) {
            vesperColors.onOutgoingBubble
          } else {
            vesperColors.onIncomingBubble
          },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.align(Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (message.raw.encrypted) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = "Message chiffré",
              tint = if (isMine) {
                vesperColors.onOutgoingBubble.copy(alpha = 0.72f)
              } else {
                vesperColors.encryptedBadgeFg
              },
              modifier = Modifier.size(11.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
          }
          Text(
            text = formatMessageTime(message.raw.createdAt ?: message.raw.updatedAt),
            style = MaterialTheme.typography.labelSmall,
            color = if (isMine) {
              vesperColors.onOutgoingBubble.copy(alpha = 0.72f)
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatSecurityOptionsSheet(
  chat: ChatThread,
  safetyNumber: String?,
  isSelf: Boolean,
  isContactVerified: Boolean,
  onDismiss: () -> Unit,
  onUpdateSecurity: (Boolean, Long) -> Unit,
  onToggleVerified: (Boolean) -> Unit,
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
        .padding(horizontal = 24.dp, vertical = 8.dp)
        .padding(bottom = 24.dp),
    ) {
      Text(
        text = "Options de chiffrement",
        style = MaterialTheme.typography.headlineSmall,
      )
      Spacer(modifier = Modifier.height(16.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Chiffrement de bout en bout (E2EE)",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = "Chiffre chaque message avec ECDH P-256 + AES-256-GCM",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = chat.e2eeEnabled,
          onCheckedChange = { enabled ->
            onUpdateSecurity(enabled, chat.ephemeralHours)
          },
          modifier = Modifier.testTag("chat_e2ee_switch"),
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
      HorizontalDivider(color = vesperColors.subtleDivider)
      Spacer(modifier = Modifier.height(16.dp))

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Messages éphémères", style = MaterialTheme.typography.titleMedium)
      }
      Spacer(modifier = Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0L to "Désactivé", 24L to "24 heures", 168L to "7 jours").forEach { (hours, label) ->
          FilterChip(
            selected = chat.ephemeralHours == hours,
            onClick = { onUpdateSecurity(chat.e2eeEnabled, hours) },
            label = { Text(label) },
          )
        }
      }

      if (!safetyNumber.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(18.dp))
        HorizontalDivider(color = vesperColors.subtleDivider)
        Spacer(modifier = Modifier.height(16.dp))

        Text("Numéro de sécurité mutuel", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = safetyNumber,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(14.dp),
          )
        }
        if (!isSelf) {
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Marquer cette clé comme vérifiée", style = MaterialTheme.typography.bodyMedium)
            }
            Switch(
              checked = isContactVerified,
              onCheckedChange = onToggleVerified,
            )
          }
        }
      }
    }
  }
}

package com.example.ui.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiChatBubble
import com.example.ai.AiChatModel
import com.example.ai.AiChatRole
import com.example.ai.LiveVoiceOption
import com.example.ui.theme.LocalVesperColors

@Composable
fun AiChatbotModule(
  viewModel: AiStudioViewModel,
  onShareTextToVesperChat: (String) -> Unit,
  onShowFeedback: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val vesperColors = LocalVesperColors.current
  val clipboard = LocalClipboardManager.current

  val selectedModel by viewModel.chatModel.collectAsStateWithLifecycle()
  val selectedRole by viewModel.chatRole.collectAsStateWithLifecycle()
  val systemInstruction by viewModel.systemInstruction.collectAsStateWithLifecycle()
  val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
  val isBusy by viewModel.chatBusy.collectAsStateWithLifecycle()
  val errorMsg by viewModel.chatError.collectAsStateWithLifecycle()

  var promptInput by remember { mutableStateOf("") }
  var showRoleSettings by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.size - 1)
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    // Model + Role controls bar
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${selectedModel.label} • ${selectedModel.badge}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = selectedModel.description,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row {
            IconButton(
              onClick = { showRoleSettings = !showRoleSettings },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_chat_role_toggle"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Configurer le rôle système",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            if (messages.isNotEmpty()) {
              IconButton(
                onClick = viewModel::clearChatHistory,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_chat_clear"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteSweep,
                  contentDescription = "Effacer l'historique",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(AiChatModel.entries) { model ->
            FilterChip(
              selected = selectedModel == model,
              onClick = { viewModel.selectChatModel(model) },
              label = { Text(model.label.removePrefix("Gemini ")) },
              modifier = Modifier.testTag("chat_model_${model.name.lowercase()}"),
            )
          }
        }

        AnimatedVisibility(visible = showRoleSettings) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(AiChatRole.entries) { role ->
                FilterChip(
                  selected = selectedRole == role,
                  onClick = { viewModel.selectChatRole(role) },
                  label = { Text(role.label) },
                )
              }
            }
            OutlinedTextField(
              value = systemInstruction,
              onValueChange = viewModel::updateSystemInstruction,
              label = { Text("Instruction système du chatbot") },
              minLines = 2,
              maxLines = 4,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("ai_chat_system_instruction"),
            )
          }
        }
      }
    }

    if (!errorMsg.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        Text(
          text = errorMsg.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    // Scrollable conversation thread
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      if (messages.isEmpty()) {
        Column(
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Surface(
            shape = CircleShape,
            color = vesperColors.encryptedBadgeBg,
            modifier = Modifier.size(62.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = vesperColors.encryptedBadgeFg,
                modifier = Modifier.size(28.dp),
              )
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = "Chatbot Multi-Modèles Gemini",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Choisissez Carbon (raisonnement), Neon (complexe), Hydrogen (général) ou Flash-Lite (express) et conversez avec historique conservé.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(messages, key = { it.id }) { bubble ->
            AiChatThreadBubble(
              bubble = bubble,
              onCopy = {
                clipboard.setText(AnnotatedString(bubble.text))
                onShowFeedback("Réponse copiée")
              },
              onShareToVesper = { onShareTextToVesperChat(bubble.text) },
            )
          }
        }
      }
    }

    // Composer
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.Bottom,
    ) {
      OutlinedTextField(
        value = promptInput,
        onValueChange = { promptInput = it },
        placeholder = { Text("Demandez à ${selectedModel.label}...") },
        maxLines = 4,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.weight(1f).testTag("ai_chat_input"),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        shape = CircleShape,
        color = if (promptInput.isNotBlank() && !isBusy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(50.dp).clip(CircleShape),
      ) {
        IconButton(
          onClick = {
            val text = promptInput.trim()
            if (text.isNotEmpty()) {
              promptInput = ""
              viewModel.sendChatMessage(text)
            }
          },
          enabled = promptInput.isNotBlank() && !isBusy,
          modifier = Modifier.fillMaxSize().testTag("ai_chat_send"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
          } else {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = "Envoyer au chatbot Gemini",
              tint = if (promptInput.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AiChatThreadBubble(
  bubble: AiChatBubble,
  onCopy: () -> Unit,
  onShareToVesper: () -> Unit,
) {
  val vesperColors = LocalVesperColors.current
  val shape = if (bubble.isUser) {
    RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp)
  } else {
    RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp)
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (bubble.isUser) Arrangement.End else Arrangement.Start,
  ) {
    Surface(
      shape = shape,
      color = if (bubble.isUser) vesperColors.outgoingBubble else MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .widthIn(max = 320.dp)
        .then(
          if (!bubble.isUser) {
            Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
          } else {
            Modifier
          }
        ),
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        if (!bubble.isUser && bubble.modelLabel.isNotBlank()) {
          Text(
            text = bubble.modelLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
          Spacer(modifier = Modifier.height(4.dp))
        }
        Text(
          text = bubble.text.ifBlank { "..." },
          style = MaterialTheme.typography.bodyMedium,
          color = if (bubble.isUser) vesperColors.onOutgoingBubble else MaterialTheme.colorScheme.onSurface,
        )
        if (!bubble.isUser && !bubble.isStreaming && bubble.text.isNotBlank()) {
          Spacer(modifier = Modifier.height(6.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onCopy, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = "Copier", modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Copier", style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = onShareToVesper, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
              Icon(Icons.Rounded.Share, contentDescription = "Partager dans Vesper", modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Envoyer", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    }
  }
}

@Composable
fun AiLiveVoiceModule(
  viewModel: AiStudioViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val vesperColors = LocalVesperColors.current
  val selectedVoice by viewModel.liveVoice.collectAsStateWithLifecycle()
  val systemPrompt by viewModel.liveSystemPrompt.collectAsStateWithLifecycle()
  val isConnected by viewModel.liveConnected.collectAsStateWithLifecycle()
  val isConnecting by viewModel.liveConnecting.collectAsStateWithLifecycle()
  val transcripts by viewModel.liveTranscripts.collectAsStateWithLifecycle()
  val errorMsg by viewModel.liveError.collectAsStateWithLifecycle()

  var textNudge by remember { mutableStateOf("") }
  var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }

  val audioPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      permissionDeniedMsg = null
      viewModel.startLiveConversation()
    } else {
      permissionDeniedMsg = "Autorisation microphone requise pour démarrer la conversation vocale Gemini Live."
    }
  }

  val infinite = rememberInfiniteTransition(label = "live_orb")
  val pulse by infinite.animateFloat(
    initialValue = 1f,
    targetValue = if (isConnected) 1.14f else 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(700, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "orb_scale",
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Conversation Vocale Temps Réel • gemini-3.8-live",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )

        Box(
          modifier = Modifier
            .size(88.dp)
            .scale(pulse)
            .clip(CircleShape)
            .background(
              if (isConnected) MaterialTheme.colorScheme.primary
              else vesperColors.encryptedBadgeBg
            ),
          contentAlignment = Alignment.Center,
        ) {
          if (isConnecting) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
          } else {
            Icon(
              imageVector = if (isConnected) Icons.Rounded.GraphicEq else Icons.Rounded.RecordVoiceOver,
              contentDescription = if (isConnected) "Session Live active" else "Session Live en attente",
              tint = if (isConnected) MaterialTheme.colorScheme.onPrimary else vesperColors.encryptedBadgeFg,
              modifier = Modifier.size(36.dp),
            )
          }
        }

        Text(
          text = when {
            isConnecting -> "Connexion au flux bidirectionnel Live API..."
            isConnected -> "En écoute et réponse vocale directe (interruptions actives)"
            else -> "Appuyez pour démarrer un appel vocal avec Gemini Live"
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(LiveVoiceOption.entries) { voice ->
            FilterChip(
              selected = selectedVoice == voice,
              onClick = { if (!isConnected) viewModel.selectLiveVoice(voice) },
              enabled = !isConnected,
              label = { Text("Voix ${voice.label}") },
            )
          }
        }

        if (!isConnected) {
          OutlinedTextField(
            value = systemPrompt,
            onValueChange = viewModel::updateLiveSystemPrompt,
            label = { Text("Personnalité vocale") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Button(
          onClick = {
            if (isConnected) {
              viewModel.stopLiveConversation()
            } else {
              val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
              ) == PackageManager.PERMISSION_GRANTED
              if (hasPerm) {
                permissionDeniedMsg = null
                viewModel.startLiveConversation()
              } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            }
          },
          enabled = !isConnecting,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isConnected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("live_voice_toggle_button"),
        ) {
          Icon(
            imageVector = if (isConnected) Icons.Rounded.CallEnd else Icons.Rounded.Mic,
            contentDescription = null,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (isConnected) "Raccrocher la session Live" else "Démarrer la conversation vocale")
        }
      }
    }

    val activeErr = permissionDeniedMsg ?: errorMsg
    if (!activeErr.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = activeErr,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    // Live transcript log
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(transcripts, key = { it.id }) { line ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (line.isUser) vesperColors.encryptedBadgeBg else MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text(
              text = line.speaker,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = line.text,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      }
    }

    if (isConnected) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = textNudge,
          onValueChange = { textNudge = it },
          placeholder = { Text("Envoyer un texte pendant l'appel...") },
          singleLine = true,
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(
          onClick = {
            val txt = textNudge.trim()
            if (txt.isNotEmpty()) {
              textNudge = ""
              viewModel.sendLiveTextMessage(txt)
            }
          },
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Envoyer en session Live")
        }
      }
    }
  }
}

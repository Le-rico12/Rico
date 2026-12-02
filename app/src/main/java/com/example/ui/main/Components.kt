package com.example.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.DirectoryEntry
import com.example.ui.theme.AvatarColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVesperColors
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

@Composable
fun VesperAvatar(
  name: String,
  uid: String,
  size: Dp = 48.dp,
  photoUrl: String = "",
  isSelfVault: Boolean = false,
  isVerified: Boolean = false,
) {
  val color = AvatarColors[abs(uid.hashCode()) % AvatarColors.size]
  val initials = remember(name) {
    name.trim()
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercaseChar().toString() }
      .ifBlank { "V" }
  }

  Box(modifier = Modifier.size(size)) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .matchParentSize()
        .clip(CircleShape)
        .background(
          Brush.linearGradient(
            listOf(color.copy(alpha = 0.85f), color.copy(alpha = 0.45f))
          )
        )
        .border(1.dp, color.copy(alpha = 0.6f), CircleShape),
    ) {
      if (isSelfVault) {
        Icon(
          imageVector = Icons.Rounded.Lock,
          contentDescription = "Coffre chiffré",
          tint = Color.White,
          modifier = Modifier.size(size * 0.44f),
        )
      } else {
        Text(
          text = initials,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        if (photoUrl.isNotBlank()) {
          AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
              .data(photoUrl)
              .crossfade(true)
              .build(),
            contentDescription = "Photo de profil de $name",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .matchParentSize()
              .clip(CircleShape),
          )
        }
      }
    }

    if (isVerified) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .size(16.dp)
          .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = "Clé vérifiée",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(10.dp),
          )
        }
      }
    }
  }
}

fun formatMessageTime(timestamp: Timestamp?): String {
  if (timestamp == null) return ""
  val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
  return fmt.format(timestamp.toDate())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatSheet(
  myUid: String,
  foundUser: DirectoryEntry?,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onSearch: (String) -> Unit,
  onStartChatWithUser: (DirectoryEntry) -> Unit,
  onOpenSelfVault: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }
  val vesperColors = LocalVesperColors.current

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 8.dp)
        .padding(bottom = 24.dp),
    ) {
      Text(
        text = "Nouvelle discussion sécurisée",
        style = MaterialTheme.typography.headlineSmall,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Recherchez un ami par son numéro de téléphone (+33...) ou par son identifiant Vesper.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(16.dp))

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Numéro (+336...) ou ID Vesper") },
        leadingIcon = { Icon(Icons.Rounded.PersonSearch, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("friend_lookup_input"),
      )

      Spacer(modifier = Modifier.height(12.dp))

      Button(
        onClick = { onSearch(query) },
        enabled = !isBusy && query.isNotBlank(),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("friend_search_button"),
      ) {
        if (isBusy) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        } else {
          Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Rechercher cet ami")
        }
      }

      if (foundUser != null) {
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            VesperAvatar(
              name = foundUser.displayName,
              uid = foundUser.userId,
              size = 48.dp,
              photoUrl = foundUser.photoUrl,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = foundUser.displayName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (foundUser.keyFingerprint.isNotBlank()) {
                Text(
                  text = "Clé : ${foundUser.keyFingerprint}",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = vesperColors.encryptedBadgeFg,
                )
              }
            }
            Button(
              onClick = { onStartChatWithUser(foundUser) },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.testTag("start_found_chat_button"),
            ) {
              Text("Discuter")
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))
      HorizontalDivider(color = vesperColors.subtleDivider)
      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Notes chiffrées personnelles",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = "Votre espace E2EE privé synchronisé",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        OutlinedButton(
          onClick = onOpenSelfVault,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("open_self_vault_button"),
        ) {
          Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Ouvrir")
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = "Votre ID Vesper à partager : $myUid",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

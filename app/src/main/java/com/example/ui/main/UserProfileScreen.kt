package com.example.ui.main

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.PrivateUserProfile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVesperColors

@Composable
fun UserProfileScreen(
  currentUserId: String,
  profile: PrivateUserProfile?,
  isBusy: Boolean,
  profileError: String?,
  onBack: () -> Unit,
  onSaveProfile: (displayName: String, phone: String, pendingPhotoUri: Uri?, removePhoto: Boolean) -> Unit,
  onClearError: () -> Unit,
  onCopyUid: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(enabled = !isBusy, onBack = onBack)

  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val vesperColors = LocalVesperColors.current

  var displayName by remember { mutableStateOf(profile?.displayName.orEmpty()) }
  var phoneNumber by remember { mutableStateOf(profile?.phoneNumber.orEmpty()) }
  var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
  var removeExistingPhoto by remember { mutableStateOf(false) }

  LaunchedEffect(profile?.displayName, profile?.phoneNumber, profile?.photoUrl) {
    if (profile != null) {
      if (displayName.isBlank()) displayName = profile.displayName
      if (phoneNumber.isBlank()) phoneNumber = profile.phoneNumber
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      pendingPhotoUri = uri
      removeExistingPhoto = false
      onClearError()
    }
  }

  val effectiveRemotePhotoUrl = if (removeExistingPhoto) "" else profile?.photoUrl.orEmpty()
  val hasAnyPhoto = pendingPhotoUri != null || effectiveRemotePhotoUrl.isNotBlank()
  val cleanName = displayName.trim()

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding(),
  ) {
    // Top App Bar
    Surface(
      color = vesperColors.surfaceGlass,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onBack,
            enabled = !isBusy,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("profile_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Retour",
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Mon profil Vesper",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Nom d'affichage & photo synchronisée",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        HorizontalDivider(color = vesperColors.subtleDivider)
      }
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 560.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        // Profile Avatar & Picker Hero Card
        Surface(
          shape = RoundedCornerShape(28.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp)),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(132.dp),
            ) {
              if (pendingPhotoUri != null) {
                AsyncImage(
                  model = ImageRequest.Builder(context)
                    .data(pendingPhotoUri)
                    .crossfade(true)
                    .build(),
                  contentDescription = "Aperçu de la nouvelle photo de profil",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    .clickable(enabled = !isBusy) {
                      photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                )
              } else {
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !isBusy) {
                      photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                ) {
                  VesperAvatar(
                    name = cleanName.ifBlank { profile?.displayName ?: "Vesper" },
                    uid = currentUserId,
                    size = 124.dp,
                    photoUrl = effectiveRemotePhotoUrl,
                  )
                }
              }

              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                tonalElevation = 4.dp,
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .size(48.dp)
                  .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                  .clip(CircleShape)
                  .clickable(enabled = !isBusy) {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  }
                  .testTag("profile_avatar_camera_badge"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = "Choisir une photo de profil",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = cleanName.ifBlank { "Définissez votre nom" },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = if (hasAnyPhoto) Icons.Rounded.CheckCircle else Icons.Rounded.CloudUpload,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = when {
                    pendingPhotoUri != null -> "Nouvelle photo prête pour l'envoi vers Firebase Storage"
                    effectiveRemotePhotoUrl.isNotBlank() -> "Photo stockée dans Firebase Storage"
                    else -> "Aucune photo définie • Choisissez une image"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("pick_profile_photo_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PhotoLibrary,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (hasAnyPhoto) "Changer la photo" else "Choisir une photo")
              }

              if (hasAnyPhoto) {
                TextButton(
                  onClick = {
                    pendingPhotoUri = null
                    removeExistingPhoto = true
                    onClearError()
                  },
                  enabled = !isBusy,
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("remove_profile_photo_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Retirer", color = MaterialTheme.colorScheme.error)
                }
              }
            }
          }
        }

        // Identity Fields Card
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.width(10.dp))
              Text("Informations publiques", style = MaterialTheme.typography.titleMedium)
            }

            OutlinedTextField(
              value = displayName,
              onValueChange = {
                if (it.length <= 50) {
                  displayName = it
                  onClearError()
                }
              },
              label = { Text("Nom d'affichage") },
              placeholder = { Text("Ex: Camille Laurent") },
              leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
              supportingText = {
                Text("${displayName.trim().length}/50 caractères • Visible par vos contacts")
              },
              isError = cleanName.isEmpty(),
              singleLine = true,
              enabled = !isBusy,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("user_profile_display_name_input"),
            )

            OutlinedTextField(
              value = phoneNumber,
              onValueChange = {
                if (it.length <= 30) {
                  phoneNumber = it
                  onClearError()
                }
              },
              label = { Text("Numéro de téléphone (optionnel)") },
              placeholder = { Text("+33612345678") },
              leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
              supportingText = {
                Text("Utilisé uniquement via empreinte SHA-256 pour retrouver vos amis")
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
              singleLine = true,
              enabled = !isBusy,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("user_profile_phone_input"),
            )
          }
        }

        if (!profileError.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = profileError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        // Save Action
        Button(
          onClick = {
            onSaveProfile(
              cleanName,
              phoneNumber.trim(),
              pendingPhotoUri,
              removeExistingPhoto,
            )
          },
          enabled = !isBusy && cleanName.isNotEmpty(),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("save_user_profile_button"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("Enregistrement sur Firebase...")
          } else {
            Text(
              text = "Enregistrer le profil",
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        // Account & E2EE Fingerprint Details Card
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Identifiant Vesper", style = MaterialTheme.typography.labelMedium)
                Text(
                  text = currentUserId,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = {
                  clipboard.setText(AnnotatedString(currentUserId))
                  onCopyUid("Identifiant Vesper copié")
                },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copier l'identifiant")
              }
            }
            if (!profile?.keyFingerprint.isNullOrBlank()) {
              HorizontalDivider(color = vesperColors.subtleDivider)
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Key,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Empreinte E2EE : ${profile?.keyFingerprint}",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

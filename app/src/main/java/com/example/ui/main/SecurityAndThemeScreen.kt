package com.example.ui.main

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPreset
import com.example.data.model.DarkModePreset
import com.example.data.model.PrivateUserProfile
import com.example.data.preferences.WellbeingPrefs
import com.example.ui.privacy.PrivacyPolicySheet
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVesperColors
import com.example.ui.theme.VioletPrimary
import com.example.ui.wellbeing.formatDurationShortFr
import com.example.ui.wellbeing.openAndroidDigitalWellbeing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityAndThemeScreen(
  currentUserId: String,
  profile: PrivateUserProfile?,
  darkModePreset: DarkModePreset,
  accentPreset: AccentPreset,
  e2eeDefault: Boolean,
  isBusy: Boolean,
  onSelectTheme: (DarkModePreset, AccentPreset) -> Unit,
  onToggleDefaultE2ee: (Boolean) -> Unit,
  onSaveProfile: (String, String) -> Unit,
  onRotateKeys: () -> Unit,
  onCopyUid: (String) -> Unit,
  onSignOut: () -> Unit,
  onOpenProfileScreen: () -> Unit = {},
  wellbeingPrefs: WellbeingPrefs = WellbeingPrefs(),
  nowTickMs: Long = System.currentTimeMillis(),
  onSetWellbeingConfig: (Boolean, Int) -> Unit = { _, _ -> },
  onActivateFocusPause: (Int) -> Unit = {},
  onResetWellbeingToday: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val vesperColors = LocalVesperColors.current
  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current

  var displayNameInput by remember { mutableStateOf(profile?.displayName.orEmpty()) }
  var phoneInput by remember { mutableStateOf(profile?.phoneNumber.orEmpty()) }
  var showPrivacyPolicy by remember { mutableStateOf(false) }

  LaunchedEffect(profile?.displayName, profile?.phoneNumber) {
    if (profile != null) {
      if (displayNameInput.isBlank()) displayNameInput = profile.displayName
      if (phoneInput.isBlank()) phoneInput = profile.phoneNumber
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .verticalScroll(rememberScrollState())
      .statusBarsPadding()
      .padding(horizontal = 20.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Column {
      Text(
        text = "Sécurité & Apparence",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "Apparence claire/sombre, profil, clés E2EE et identité",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // 0. User Profile Summary Card -> Opens dedicated UserProfileScreen
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
        .clip(RoundedCornerShape(24.dp))
        .clickable(onClick = onOpenProfileScreen)
        .testTag("open_profile_screen_card"),
    ) {
      Row(
        modifier = Modifier.padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        VesperAvatar(
          name = profile?.displayName?.ifBlank { "Moi" } ?: "Moi",
          uid = currentUserId,
          size = 56.dp,
          photoUrl = profile?.photoUrl.orEmpty(),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = profile?.displayName?.ifBlank { "Mon profil Vesper" } ?: "Mon profil Vesper",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (profile?.photoUrl.isNullOrBlank()) {
              "Définir un nom d'affichage et une photo de profil"
            } else {
              "Photo Firebase Storage & nom d'affichage configurés"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(
          onClick = onOpenProfileScreen,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("open_profile_screen_button"),
        ) {
          Text("Modifier")
        }
      }
    }

    // 1. Theme Customization Card
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
    ) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(10.dp))
          Text("Apparence (Clair & Sombre)", style = MaterialTheme.typography.titleLarge)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          DarkModePreset.entries.forEach { preset ->
            val selected = preset == darkModePreset
            val previewSwatch = when (preset) {
              DarkModePreset.LIGHT -> Color(0xFFFFFFFF)
              DarkModePreset.OBSIDIAN -> Color(0xFF0A0E14)
              DarkModePreset.AMOLED -> Color(0xFF000000)
              DarkModePreset.MIDNIGHT_EMERALD -> Color(0xFF071210)
            }
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
              } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
              },
              modifier = Modifier
                .fillMaxWidth()
                .border(
                  width = if (selected) 1.5.dp else 1.dp,
                  color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                  shape = RoundedCornerShape(16.dp),
                )
                .clip(RoundedCornerShape(16.dp))
                .clickable { onSelectTheme(preset, accentPreset) }
                .testTag("theme_preset_${preset.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(previewSwatch)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(preset.labelFr, style = MaterialTheme.typography.titleMedium)
                  Text(
                    preset.subtitleFr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (selected) {
                  Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Thème actif",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }

        HorizontalDivider(color = vesperColors.subtleDivider)

        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(10.dp))
          Text("Couleur d'accentuation", style = MaterialTheme.typography.titleMedium)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          AccentPreset.entries.forEach { accent ->
            val swatchColor = when (accent) {
              AccentPreset.EMERALD -> EmeraldPrimary
              AccentPreset.CYAN -> CyanPrimary
              AccentPreset.AMBER -> AmberPrimary
              AccentPreset.VIOLET -> VioletPrimary
            }
            val selected = accent == accentPreset
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable { onSelectTheme(darkModePreset, accent) }
                .padding(8.dp)
                .testTag("accent_${accent.name.lowercase()}"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(swatchColor)
                  .border(
                    width = if (selected) 2.5.dp else 0.dp,
                    color = MaterialTheme.colorScheme.onBackground,
                    shape = CircleShape,
                  ),
              ) {
                if (selected) {
                  Icon(
                    Icons.Rounded.Check,
                    contentDescription = accent.labelFr,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(accent.labelFr, style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    }

    // 1b. Digital Wellbeing & App Usage Limiter Card
    val todayKey = WellbeingPrefs.currentDateKey(nowTickMs)
    val usedSec = wellbeingPrefs.effectiveUsedSeconds(todayKey)
    val allowedSec = wellbeingPrefs.effectiveTotalAllowedSeconds(todayKey)
    val remainingSec = wellbeingPrefs.remainingSeconds(todayKey)
    val progressFraction = (usedSec.toFloat() / allowedSec.toFloat()).coerceIn(0f, 1f)

    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
        .testTag("wellbeing_settings_card"),
    ) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(10.dp))
          Text("Bien-être & Limiteur de temps", style = MaterialTheme.typography.titleLarge)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Limiter mon temps sur Vesper", style = MaterialTheme.typography.titleMedium)
            Text(
              "Verrouille Vesper quand votre quota quotidien est atteint pour passer à autre chose.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = wellbeingPrefs.enabled,
            onCheckedChange = { enabled ->
              onSetWellbeingConfig(enabled, wellbeingPrefs.dailyLimitMinutes)
            },
            modifier = Modifier.testTag("wellbeing_enable_switch"),
          )
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Aujourd'hui : ${formatDurationShortFr(usedSec)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = if (wellbeingPrefs.enabled) {
                  "Reste ${formatDurationShortFr(remainingSec)}"
                } else {
                  "Objectif : ${wellbeingPrefs.dailyLimitMinutes} min"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            LinearProgressIndicator(
              progress = { progressFraction },
              modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            )
          }
        }

        Text("Quota quotidien Vesper", style = MaterialTheme.typography.titleMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(15, 30, 45, 60, 90, 120).forEach { mins ->
            FilterChip(
              selected = wellbeingPrefs.dailyLimitMinutes == mins,
              onClick = { onSetWellbeingConfig(true, mins) },
              label = { Text("${mins} min") },
              modifier = Modifier.testTag("wellbeing_limit_$mins"),
            )
          }
        }

        HorizontalDivider(color = vesperColors.subtleDivider)

        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.LockClock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Pause Focus immédiate", style = MaterialTheme.typography.titleMedium)
        }
        Text(
          "Verrouille Vesper dès maintenant pour la durée choisie.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(15, 30, 60).forEach { mins ->
            OutlinedButton(
              onClick = { onActivateFocusPause(mins) },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("wellbeing_focus_$mins"),
            ) {
              Text("${mins} min")
            }
          }
        }

        if (usedSec > 0L) {
          TextButton(
            onClick = onResetWellbeingToday,
            modifier = Modifier.height(48.dp).testTag("wellbeing_reset_today_button"),
          ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Réinitialiser le compteur du jour")
          }
        }

        HorizontalDivider(color = vesperColors.subtleDivider)

        OutlinedButton(
          onClick = {
            val opened = openAndroidDigitalWellbeing(context)
            if (!opened) {
              onCopyUid("Ouvrez Paramètres > Bien-être numérique sur votre appareil.")
            }
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("wellbeing_android_digital_wellbeing_button"),
        ) {
          Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Limiter d'autres apps (Bien-être Android)")
        }
      }
    }

    // 2. End-to-End Encryption Options Card
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
    ) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(10.dp))
          Text("Chiffrement de bout en bout", style = MaterialTheme.typography.titleLarge)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Chiffrer par défaut (ECDH + AES-256)", style = MaterialTheme.typography.titleMedium)
            Text(
              "Active l'E2EE automatiquement sur chaque nouvelle discussion.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = e2eeDefault,
            onCheckedChange = onToggleDefaultE2ee,
            modifier = Modifier.testTag("default_e2ee_switch"),
          )
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Rounded.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Empreinte publique locale", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = profile?.keyFingerprint?.ifBlank { "Génération..." } ?: "Génération...",
              style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        OutlinedButton(
          onClick = onRotateKeys,
          enabled = !isBusy,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("rotate_keys_button"),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Régénérer ma paire de clés ECDH")
        }
      }
    }

    // 3. Identity & Phone Number Card
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
    ) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(modifier = Modifier.width(10.dp))
          Text("Identité & Numéro de téléphone", style = MaterialTheme.typography.titleLarge)
        }

        OutlinedTextField(
          value = displayNameInput,
          onValueChange = { displayNameInput = it },
          label = { Text("Nom affiché") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
        )

        OutlinedTextField(
          value = phoneInput,
          onValueChange = { phoneInput = it },
          label = { Text("Numéro de téléphone (pour vos amis)") },
          placeholder = { Text("+33612345678") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("profile_phone_input"),
        )

        Button(
          onClick = { onSaveProfile(phoneInput, displayNameInput) },
          enabled = !isBusy && displayNameInput.isNotBlank(),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_button"),
        ) {
          Text("Enregistrer le profil")
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Mon ID Vesper", style = MaterialTheme.typography.labelMedium)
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
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = "Copier l'ID")
            }
          }
        }
      }
    }

    // 4. Privacy Policy Card
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
        .clip(RoundedCornerShape(24.dp))
        .clickable { showPrivacyPolicy = true }
        .testTag("open_privacy_policy_card"),
    ) {
      Row(
        modifier = Modifier.padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Policy,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Politique de confidentialité", style = MaterialTheme.typography.titleMedium)
          Text(
            "Consulter les engagements E2EE & protection des données Vesper",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    OutlinedButton(
      onClick = onSignOut,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp)
        .testTag("sign_out_button"),
    ) {
      Icon(
        Icons.AutoMirrored.Rounded.Logout,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        "Se déconnecter",
        color = MaterialTheme.colorScheme.error,
        fontWeight = FontWeight.SemiBold,
      )
    }

    Spacer(modifier = Modifier.height(16.dp))
  }

  if (showPrivacyPolicy) {
    PrivacyPolicySheet(onDismiss = { showPrivacyPolicy = false })
  }
}

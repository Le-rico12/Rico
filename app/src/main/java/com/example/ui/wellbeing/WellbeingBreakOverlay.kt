package com.example.ui.wellbeing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AddAlarm
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.preferences.WellbeingPrefs
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVesperColors

@Composable
fun WellbeingBreakOverlay(
  wellbeing: WellbeingPrefs,
  nowMs: Long,
  onGrantExtraFiveMinutes: () -> Unit,
  onClearFocusPause: () -> Unit,
  onOpenSystemSettingsFeedback: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  // Block in-app back navigation so the break screen isn't bypassed accidentally.
  // Users can still press the Android Home button or use "Quitter Vesper".
  BackHandler(enabled = true) {}

  val context = LocalContext.current
  val vesperColors = LocalVesperColors.current
  var showConfirmOverrideDialog by remember { mutableStateOf(false) }

  val isManualPause = wellbeing.isManualFocusLocked(nowMs)
  val pauseRemainingSec = ((wellbeing.lockUntilEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
  val usedSeconds = wellbeing.effectiveUsedSeconds(WellbeingPrefs.currentDateKey(nowMs))
  val allowedSeconds = wellbeing.effectiveTotalAllowedSeconds(WellbeingPrefs.currentDateKey(nowMs))

  val primaryColor = MaterialTheme.colorScheme.primary
  val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(
              MaterialTheme.colorScheme.background,
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
              MaterialTheme.colorScheme.background,
            )
          )
        )
        .statusBarsPadding()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 520.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = vesperColors.encryptedBadgeBg,
          modifier = Modifier.border(
            1.dp,
            primaryColor.copy(alpha = 0.35f),
            RoundedCornerShape(50),
          ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (isManualPause) Icons.Rounded.LockClock else Icons.Rounded.HourglassBottom,
              contentDescription = null,
              tint = vesperColors.encryptedBadgeFg,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (isManualPause) "PAUSE FOCUS ACTIVE" else "LIMITE QUOTIDIENNE ATTEINTE",
              style = MaterialTheme.typography.labelMedium,
              color = vesperColors.encryptedBadgeFg,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        // Visual Ring Indicator
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(168.dp),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 10.dp.toPx()
            drawArc(
              color = trackColor,
              startAngle = 0f,
              sweepAngle = 360f,
              useCenter = false,
              style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
              color = primaryColor,
              startAngle = -90f,
              sweepAngle = 360f,
              useCenter = false,
              style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
          }
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.size(132.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxSize(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.SelfImprovement,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(34.dp),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = if (isManualPause) {
                  formatSecondsAsClock(pauseRemainingSec)
                } else {
                  formatDurationShortFr(usedSeconds)
                },
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = if (isManualPause) {
              "Prenez une vraie pause"
            } else {
              "Votre temps Vesper du jour est écoulé"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
          )
          Text(
            text = if (isManualPause) {
              "Vesper est mis en pause volontairement pour vous aider à vous concentrer ou à passer à autre chose."
            } else {
              "Vous avez atteint votre objectif quotidien (${formatDurationShortFr(usedSeconds)} / ${formatDurationShortFr(allowedSeconds)}). Posez le téléphone et profitez de votre journée."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }

        // Primary CTA: Exit Vesper cleanly
        Button(
          onClick = { (context as? Activity)?.moveTaskToBack(true) },
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("wellbeing_exit_app_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Quitter Vesper maintenant", fontWeight = FontWeight.SemiBold)
        }

        // Secondary CTA: Open Android Digital Wellbeing to block other phone apps
        OutlinedButton(
          onClick = {
            val opened = openAndroidDigitalWellbeing(context)
            if (!opened) {
              onOpenSystemSettingsFeedback("Ouvrez Paramètres > Bien-être numérique sur votre téléphone.")
            }
          },
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("wellbeing_open_android_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PhoneAndroid,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Limiter aussi les autres apps (Android)")
        }

        // Mindful override option
        TextButton(
          onClick = { showConfirmOverrideDialog = true },
          modifier = Modifier
            .height(48.dp)
            .testTag("wellbeing_override_request_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.AddAlarm,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (isManualPause) {
              "Terminer la pause plus tôt"
            } else {
              "Besoin urgent ? +5 min exceptionnelles"
            }
          )
        }
      }
    }
  }

  if (showConfirmOverrideDialog) {
    AlertDialog(
      onDismissRequest = { showConfirmOverrideDialog = false },
      title = {
        Text(
          if (isManualPause) "Interrompre la pause ?" else "Prolonger de 5 minutes ?"
        )
      },
      text = {
        Text(
          if (isManualPause) {
            "Votre session de concentration est encore en cours. Souhaitez-vous vraiment déverrouiller Vesper maintenant ?"
          } else {
            "Vous avez déjà atteint votre limite quotidienne sur Vesper. Accorder 5 minutes supplémentaires exceptionnelles ?"
          }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showConfirmOverrideDialog = false
            if (isManualPause) {
              onClearFocusPause()
            } else {
              onGrantExtraFiveMinutes()
            }
          },
          modifier = Modifier.testTag("wellbeing_confirm_override_button"),
        ) {
          Text(if (isManualPause) "Déverrouiller" else "Accorder +5 min")
        }
      },
      dismissButton = {
        TextButton(onClick = { showConfirmOverrideDialog = false }) {
          Text("Rester en pause")
        }
      },
    )
  }
}

fun formatDurationShortFr(totalSeconds: Long): String {
  val safe = totalSeconds.coerceAtLeast(0L)
  val hours = safe / 3600L
  val minutes = (safe % 3600L) / 60L
  val secs = safe % 60L
  return when {
    hours > 0L -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
    minutes > 0L -> "${minutes}m ${secs.toString().padStart(2, '0')}s"
    else -> "${secs}s"
  }
}

fun formatSecondsAsClock(totalSeconds: Long): String {
  val safe = totalSeconds.coerceAtLeast(0L)
  val minutes = safe / 60L
  val secs = safe % 60L
  return "${minutes.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}

fun openAndroidDigitalWellbeing(context: Context): Boolean {
  val candidates = listOf(
    Intent("android.settings.DIGITAL_WELLBEING_SETTINGS"),
    Intent("com.google.android.apps.wellbeing.action.VIEW_SETTINGS"),
    Intent(Settings.ACTION_SETTINGS),
  )
  for (intent in candidates) {
    if (context !is Activity) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val ok = runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
    if (ok) return true
  }
  return false
}

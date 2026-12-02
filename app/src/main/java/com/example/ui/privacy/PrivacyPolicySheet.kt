package com.example.ui.privacy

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalVesperColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicySheet(
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
        .padding(horizontal = 24.dp)
        .padding(bottom = 24.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          shape = CircleShape,
          color = vesperColors.encryptedBadgeBg,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = vesperColors.encryptedBadgeFg,
            )
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text = "Politique de confidentialité",
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = "Vesper • Mise à jour : 26 novembre 2026",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      HorizontalDivider(color = vesperColors.subtleDivider)
      Spacer(modifier = Modifier.height(14.dp))

      Column(
        modifier = Modifier
          .weight(1f, fill = false)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PolicySectionCard(
          icon = Icons.Rounded.PhoneLocked,
          title = "1. Minimisation & numéro de téléphone",
          body = "Votre numéro de téléphone sert uniquement à créer votre compte et à permettre à vos amis qui possèdent déjà votre numéro de vous retrouver via une empreinte cryptographique SHA-256 irréversible. Votre numéro complet n'est jamais exposé publiquement dans l'annuaire.",
        )

        PolicySectionCard(
          icon = Icons.Rounded.EnhancedEncryption,
          title = "2. Chiffrement de bout en bout (E2EE)",
          body = "Par défaut, chaque message est chiffré localement sur votre appareil à l'aide d'ECDH (courbe P-256) et d'AES-256-GCM avant d'être transmis. Vos clés privées sont protégées dans l'Android Keystore de votre appareil et ne quittent jamais votre téléphone.",
        )

        PolicySectionCard(
          icon = Icons.Rounded.Storage,
          title = "3. Hébergement & isolation des données",
          body = "Les métadonnées techniques (profils privés, contacts et fils chiffrés) sont stockées sur Google Cloud Firestore avec des règles d'accès strictes : seuls les participants authentifiés d'une conversation peuvent accéder à ses messages. Aucune donnée n'est revendue ni utilisée pour la publicité.",
        )

        PolicySectionCard(
          icon = Icons.Rounded.DeleteSweep,
          title = "4. Messages éphémères & contrôle",
          body = "Vous pouvez activer l'effacement automatique par discussion (24h ou 7 jours), supprimer vos propres messages, vérifier les numéros de sécurité de vos contacts ou régénérer votre paire de clés ECDH à tout moment depuis l'onglet Sécurité.",
        )

        PolicySectionCard(
          icon = Icons.Rounded.Gavel,
          title = "5. Vos droits",
          body = "Vous disposez d'un droit d'accès, de rectification de votre nom ou numéro de téléphone, et de déconnexion/suppression de vos données locales. En continuant sur Vesper, vous acceptez ces engagements de confidentialité.",
        )

        PolicySectionCard(
          icon = Icons.Rounded.Videocam,
          title = "6. Stories vidéo privées, AR & tri local",
          body = "Vos stories, duos côte à côte et défis entre amis sont strictement limités à vos contacts autorisés (zéro fil public). Les effets de réalité augmentée, les sous-titres et l'ordre d'affinité (« Pour vous ») sont calculés exclusivement sur votre appareil, sans envoyer votre historique de visionnage aux serveurs.",
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("close_privacy_policy_button"),
      ) {
        Text("J'ai compris")
      }
    }
  }
}

@Composable
private fun PolicySectionCard(
  icon: ImageVector,
  title: String,
  body: String,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

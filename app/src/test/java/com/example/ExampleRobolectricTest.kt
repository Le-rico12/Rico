package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.crypto.E2eeCryptoManager
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Vesper", appName)
  }

  @Test
  fun `ecdh aes gcm end to end encryption roundtrip works across two users`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val crypto = E2eeCryptoManager(context)

    val aliceKeys = crypto.getOrCreateIdentityKeyPair("alice_test_uid")
    val bobKeys = crypto.getOrCreateIdentityKeyPair("bob_test_uid")
    val eveKeys = crypto.getOrCreateIdentityKeyPair("eve_test_uid")

    val chatId = "alice_test_uid_bob_test_uid"
    val secretMessage = "Rendez-vous ce soir à 20h !"

    val encrypted = crypto.encryptMessage(
      uid = "alice_test_uid",
      peerPublicKeyBase64 = bobKeys.publicKeyBase64,
      chatId = chatId,
      plaintext = secretMessage,
    )

    assertNotEquals(secretMessage, encrypted.ciphertextBase64)

    // Bob decrypts Alice's message using Alice's public key
    val decryptedByBob = crypto.decryptMessage(
      uid = "bob_test_uid",
      peerPublicKeyBase64 = aliceKeys.publicKeyBase64,
      chatId = chatId,
      ciphertextBase64 = encrypted.ciphertextBase64,
      ivBase64 = encrypted.ivBase64,
    )
    assertEquals(secretMessage, decryptedByBob)

    // Alice can also decrypt her own sent message
    val decryptedByAlice = crypto.decryptMessage(
      uid = "alice_test_uid",
      peerPublicKeyBase64 = bobKeys.publicKeyBase64,
      chatId = chatId,
      ciphertextBase64 = encrypted.ciphertextBase64,
      ivBase64 = encrypted.ivBase64,
    )
    assertEquals(secretMessage, decryptedByAlice)

    // Eve cannot decrypt the message
    val decryptedByEve = crypto.decryptMessage(
      uid = "eve_test_uid",
      peerPublicKeyBase64 = aliceKeys.publicKeyBase64,
      chatId = chatId,
      ciphertextBase64 = encrypted.ciphertextBase64,
      ivBase64 = encrypted.ivBase64,
    )
    assertNull(decryptedByEve)

    // Mutual safety numbers match identically
    val aliceSafety = E2eeCryptoManager.computeSafetyNumber(
      aliceKeys.publicKeyBase64,
      bobKeys.publicKeyBase64,
    )
    val bobSafety = E2eeCryptoManager.computeSafetyNumber(
      bobKeys.publicKeyBase64,
      aliceKeys.publicKeyBase64,
    )
    assertEquals(aliceSafety, bobSafety)
    assertNotEquals(
      aliceSafety,
      E2eeCryptoManager.computeSafetyNumber(aliceKeys.publicKeyBase64, eveKeys.publicKeyBase64),
    )
  }

  @Test
  fun `timed subtitle encode decode roundtrip preserves timing and text`() {
    val sub = com.example.data.model.TimedSubtitle(startSec = 1.5f, endSec = 4.0f, text = "Défi Vesper privé !")
    val encoded = sub.encode()
    val decoded = com.example.data.model.TimedSubtitle.decode(encoded)
    assertEquals(1.5f, decoded?.startSec ?: -1f, 0.01f)
    assertEquals(4.0f, decoded?.endSec ?: -1f, 0.01f)
    assertEquals("Défi Vesper privé !", decoded?.text)
  }

  @Test
  fun `royalty free audio engine generates valid wav track`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = com.example.media.RoyaltyFreeAudioEngine(context)
    val wavFile = engine.getOrCreateAudioFile(com.example.data.model.RoyaltyFreeSound.AUBE_EMERAUDE)
    org.junit.Assert.assertNotNull(wavFile)
    org.junit.Assert.assertTrue((wavFile?.length() ?: 0L) > 4096L)
  }

  @Test
  fun `ai models and video aspect ratios match required specifications`() {
    assertEquals(
      listOf("gemini-4-carbon", "gemini-4-neon", "gemini-4-hydrogen", "gemini-3.1-flash-lite"),
      com.example.ai.AiChatModel.entries.map { it.modelId },
    )
    assertEquals(
      listOf("lyria-3-clip-preview", "lyria-3-pro-preview"),
      com.example.ai.AiMusicModel.entries.map { it.modelId },
    )
    assertEquals(
      listOf("16:9", "9:16"),
      com.example.ai.VideoAspectOption.entries.map { it.ratioLabel },
    )
    assertEquals("gemini-nano-banana-2.1", com.example.ai.AiStudioRepository.MODEL_NANO_BANANA)
    assertEquals("gemini-3.8-live", com.example.ai.AiStudioRepository.MODEL_LIVE_VOICE)
    assertEquals("gemini-omni-1.2-flash", com.example.ai.AiStudioRepository.MODEL_VIDEO_OMNI)
    assertEquals("gemini-3.5-transcribe", com.example.ai.AiStudioRepository.MODEL_TRANSCRIBE)
    assertEquals("gemini-4-hydrogen", com.example.ai.AiStudioRepository.MODEL_MAPS_HYDROGEN)
  }

  @Test
  fun `configureAppCheck persists debug token synchronously when provided in intent`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val intent = android.content.Intent().putExtra(
      "FIREBASE_APPCHECK_DEBUG_TOKEN",
      "test-debug-token-1234",
    )
    com.example.ai.configureAppCheck(context, intent)
    val persistenceKey = com.google.firebase.FirebaseApp.getInstance().persistenceKey
    val prefs = context.getSharedPreferences(
      "com.google.firebase.appcheck.debug.store.$persistenceKey",
      Context.MODE_PRIVATE,
    )
    assertEquals(
      "test-debug-token-1234",
      prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null),
    )
  }

  @Test
  fun `user profile directory and contact models carry photoUrl cleanly`() {
    val defaultProfile = com.example.data.model.PrivateUserProfile()
    assertEquals("", defaultProfile.photoUrl)

    val customUrl = "https://firebasestorage.googleapis.com/v0/b/demo/o/users%2Fuid1%2Fprofile.jpg?alt=media"
    val profile = com.example.data.model.PrivateUserProfile(
      userId = "uid1",
      displayName = "Camille",
      photoUrl = customUrl,
    )
    val dir = com.example.data.model.DirectoryEntry(
      userId = "uid1",
      displayName = "Camille",
      photoUrl = customUrl,
    )
    val contact = com.example.data.model.ContactEntry(
      contactUid = "uid1",
      displayName = "Camille",
      photoUrl = customUrl,
    )
    assertEquals(customUrl, profile.photoUrl)
    assertEquals(customUrl, dir.photoUrl)
    assertEquals(customUrl, contact.photoUrl)
  }

  @Test
  fun `wellbeingPrefs calculations handle daily limit, extra minutes, manual pause and day rollover`() {
    val today = "2026-11-27"
    val yesterday = "2026-11-26"

    val prefs = com.example.data.preferences.WellbeingPrefs(
      enabled = true,
      dailyLimitMinutes = 30,
      usedSecondsToday = 1799L,
      trackedDateKey = today,
      extraMinutesGrantedToday = 0,
      lockUntilEpochMs = 0L,
    )
    assertEquals(false, prefs.isDailyLimitReached(today))
    assertEquals(1L, prefs.remainingSeconds(today))

    val reached = prefs.copy(usedSecondsToday = 1800L)
    assertEquals(true, reached.isDailyLimitReached(today))
    assertEquals(0L, reached.remainingSeconds(today))

    // Extra 5 minutes unlocks the day cleanly
    val extended = reached.copy(extraMinutesGrantedToday = 5)
    assertEquals(false, extended.isDailyLimitReached(today))
    assertEquals(300L, extended.remainingSeconds(today))

    // New day rolls over accumulated usage and extra minutes to zero
    assertEquals(0L, reached.effectiveUsedSeconds("2026-11-28"))
    assertEquals(false, reached.isDailyLimitReached("2026-11-28"))

    // Manual focus pause locks even when enabled = false
    val manualPause = com.example.data.preferences.WellbeingPrefs(
      enabled = false,
      dailyLimitMinutes = 60,
      usedSecondsToday = 10L,
      trackedDateKey = yesterday,
      lockUntilEpochMs = 5_000_000L,
    )
    assertEquals(true, manualPause.isManualFocusLocked(nowMs = 4_999_000L))
    assertEquals(false, manualPause.isManualFocusLocked(nowMs = 5_000_000L))
  }

  @Test
  fun `themePreferencesStore persists wellbeing config, usage seconds and focus pause`() =
    kotlinx.coroutines.test.runTest {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val store = com.example.data.preferences.ThemePreferencesStore(context)
      val today = com.example.data.preferences.WellbeingPrefs.currentDateKey()

      store.resetTodayUsage(today)
      store.setWellbeingConfig(enabled = true, dailyLimitMinutes = 15)
      store.recordActiveUsageSeconds(deltaSeconds = 900L, todayKey = today)

      val lockedState = store.wellbeingPreferences.first()
      assertEquals(true, lockedState.enabled)
      assertEquals(15, lockedState.dailyLimitMinutes)
      assertEquals(900L, lockedState.usedSecondsToday)
      assertEquals(true, lockedState.isDailyLimitReached(today))

      store.grantExtraMinutesToday(extraMinutes = 5, todayKey = today)
      val unlockedState = store.wellbeingPreferences.first()
      assertEquals(5, unlockedState.extraMinutesGrantedToday)
      assertEquals(false, unlockedState.isDailyLimitReached(today))
      assertEquals(300L, unlockedState.remainingSeconds(today))

      val nowMs = System.currentTimeMillis()
      store.activateFocusPause(durationMinutes = 15, nowMs = nowMs)
      val focusState = store.wellbeingPreferences.first()
      assertEquals(true, focusState.isManualFocusLocked(nowMs + 1000L))

      store.clearFocusPause()
      store.resetTodayUsage(today)
    }
}

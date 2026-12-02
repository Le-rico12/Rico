package com.example.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class IdentityKeys(
  val publicKeyBase64: String,
  val fingerprint: String,
)

data class EncryptedPayload(
  val ciphertextBase64: String,
  val ivBase64: String,
  val fingerprint: String,
)

/**
 * Client-side End-to-End Encryption manager using ECDH (P-256 / secp256r1) + SHA-256 key
 * derivation + AES-256-GCM authenticated encryption.
 *
 * Private keys never leave the device and are encrypted at rest via AndroidKeyStore when available.
 */
class E2eeCryptoManager(private val context: Context) {

  private val secureRandom = SecureRandom()

  fun getOrCreateIdentityKeyPair(uid: String): IdentityKeys {
    val existingPrivate = loadPrivateKeyBytes(uid)
    val existingPublic = loadPublicKeyBytes(uid)
    if (existingPrivate != null && existingPublic != null) {
      val pubB64 = Base64.encodeToString(existingPublic, Base64.NO_WRAP)
      return IdentityKeys(pubB64, computeFingerprint(existingPublic))
    }
    return regenerateIdentityKeyPair(uid)
  }

  fun regenerateIdentityKeyPair(uid: String): IdentityKeys {
    val generator = KeyPairGenerator.getInstance("EC")
    generator.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
    val pair = generator.generateKeyPair()
    val privBytes = pair.private.encoded
    val pubBytes = pair.public.encoded
    saveKeyBytes(uid, privBytes, pubBytes)
    val pubB64 = Base64.encodeToString(pubBytes, Base64.NO_WRAP)
    return IdentityKeys(pubB64, computeFingerprint(pubBytes))
  }

  fun encryptMessage(
    uid: String,
    peerPublicKeyBase64: String,
    chatId: String,
    plaintext: String,
  ): EncryptedPayload {
    val keys = getOrCreateIdentityKeyPair(uid)
    val privateKey = decodePrivateKey(
      loadPrivateKeyBytes(uid) ?: error("Private key missing for user $uid")
    )
    val peerPublicKey = decodePublicKey(Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP))
    val aesKey = deriveSharedAesKey(privateKey, peerPublicKey, chatId)

    val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
    cipher.updateAAD(chatId.toByteArray(Charsets.UTF_8))
    val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

    return EncryptedPayload(
      ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
      ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
      fingerprint = keys.fingerprint,
    )
  }

  fun decryptMessage(
    uid: String,
    peerPublicKeyBase64: String,
    chatId: String,
    ciphertextBase64: String,
    ivBase64: String,
  ): String? {
    return try {
      val privBytes = loadPrivateKeyBytes(uid) ?: return null
      val privateKey = decodePrivateKey(privBytes)
      val peerPublicKey = decodePublicKey(Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP))
      val aesKey = deriveSharedAesKey(privateKey, peerPublicKey, chatId)

      val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
      val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
      cipher.updateAAD(chatId.toByteArray(Charsets.UTF_8))
      String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    } catch (_: Exception) {
      null
    }
  }

  private fun deriveSharedAesKey(
    privateKey: PrivateKey,
    peerPublicKey: PublicKey,
    chatId: String,
  ): SecretKeySpec {
    val agreement = KeyAgreement.getInstance("ECDH")
    agreement.init(privateKey)
    agreement.doPhase(peerPublicKey, true)
    val sharedSecret = agreement.generateSecret()

    val digest = MessageDigest.getInstance("SHA-256")
    digest.update(sharedSecret)
    digest.update(chatId.toByteArray(Charsets.UTF_8))
    val keyBytes = digest.digest()
    return SecretKeySpec(keyBytes, "AES")
  }

  private fun decodePrivateKey(bytes: ByteArray): PrivateKey {
    val kf = KeyFactory.getInstance("EC")
    return kf.generatePrivate(PKCS8EncodedKeySpec(bytes))
  }

  private fun decodePublicKey(bytes: ByteArray): PublicKey {
    val kf = KeyFactory.getInstance("EC")
    return kf.generatePublic(X509EncodedKeySpec(bytes))
  }

  private fun prefs(uid: String) =
    context.applicationContext.getSharedPreferences("vesper_e2ee_$uid", Context.MODE_PRIVATE)

  private fun saveKeyBytes(uid: String, privateBytes: ByteArray, publicBytes: ByteArray) {
    val wrappedPrivate = wrapWithKeystore(uid, privateBytes)
    prefs(uid).edit()
      .putString(KEY_PRIV, Base64.encodeToString(wrappedPrivate, Base64.NO_WRAP))
      .putString(KEY_PUB, Base64.encodeToString(publicBytes, Base64.NO_WRAP))
      .apply()
  }

  private fun loadPrivateKeyBytes(uid: String): ByteArray? {
    val encoded = prefs(uid).getString(KEY_PRIV, null) ?: return null
    val raw = Base64.decode(encoded, Base64.NO_WRAP)
    return unwrapWithKeystore(uid, raw)
  }

  private fun loadPublicKeyBytes(uid: String): ByteArray? {
    val encoded = prefs(uid).getString(KEY_PUB, null) ?: return null
    return Base64.decode(encoded, Base64.NO_WRAP)
  }

  private fun getOrCreateMasterKey(uid: String): SecretKey? {
    return try {
      val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
      val alias = "vesper_master_$uid"
      if (ks.containsAlias(alias)) {
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey
      } else {
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(
          KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
          )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        )
        kg.generateKey()
      }
    } catch (_: Exception) {
      // Fallback for JVM/Robolectric tests without AndroidKeyStore provider
      null
    }
  }

  private fun wrapWithKeystore(uid: String, plaintext: ByteArray): ByteArray {
    val masterKey = getOrCreateMasterKey(uid)
      ?: return ByteArray(1 + plaintext.size).apply {
        this[0] = FORMAT_RAW
        System.arraycopy(plaintext, 0, this, 1, plaintext.size)
      }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, masterKey)
    val iv = cipher.iv
    val encrypted = cipher.doFinal(plaintext)
    return ByteBuffer.allocate(1 + 4 + iv.size + encrypted.size)
      .put(FORMAT_KEYSTORE)
      .putInt(iv.size)
      .put(iv)
      .put(encrypted)
      .array()
  }

  private fun unwrapWithKeystore(uid: String, data: ByteArray): ByteArray? {
    if (data.isEmpty()) return null
    return when (data[0]) {
      FORMAT_RAW -> data.copyOfRange(1, data.size)
      FORMAT_KEYSTORE -> {
        val masterKey = getOrCreateMasterKey(uid) ?: return null
        val buffer = ByteBuffer.wrap(data, 1, data.size - 1)
        val ivLen = buffer.int
        if (ivLen <= 0 || ivLen > 32) return null
        val iv = ByteArray(ivLen)
        buffer.get(iv)
        val encrypted = ByteArray(buffer.remaining())
        buffer.get(encrypted)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.doFinal(encrypted)
      }
      else -> null
    }
  }

  companion object {
    private const val KEY_PRIV = "ecdh_priv"
    private const val KEY_PUB = "ecdh_pub"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128
    private const val FORMAT_RAW: Byte = 0x01
    private const val FORMAT_KEYSTORE: Byte = 0x02

    fun computeFingerprint(publicKeyBytes: ByteArray): String {
      val hash = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
      return hash.take(8).joinToString("") { "%02X".format(it) }
        .chunked(4)
        .joinToString("-")
    }

    fun computeSafetyNumber(pubKeyABase64: String, pubKeyBBase64: String): String {
      val sorted = listOf(pubKeyABase64, pubKeyBBase64).sorted()
      val digest = MessageDigest.getInstance("SHA-256")
      sorted.forEach { digest.update(it.toByteArray(Charsets.UTF_8)) }
      val hash = digest.digest()
      return hash.take(18)
        .chunked(3)
        .joinToString(" ") { bytes ->
          val num = ((bytes[0].toInt() and 0xFF) shl 16) or
            ((bytes[1].toInt() and 0xFF) shl 8) or
            (bytes[2].toInt() and 0xFF)
          (num % 100000).toString().padStart(5, '0')
        }
    }

    fun normalizePhoneNumber(raw: String): String {
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) return ""
      val hasPlus = trimmed.startsWith("+")
      val digits = trimmed.filter { it.isDigit() }
      if (digits.isEmpty()) return ""
      return if (hasPlus) "+$digits" else "+$digits"
    }

    fun maskPhoneNumber(e164: String): String {
      val digits = e164.filter { it.isDigit() }
      return if (digits.length >= 4) {
        val last4 = digits.takeLast(4)
        "•• ${last4.substring(0, 2)} ${last4.substring(2, 4)}"
      } else {
        "•• ••"
      }
    }

    fun hashPhoneNumber(normalizedPhone: String): String {
      if (normalizedPhone.isBlank()) return ""
      val hash = MessageDigest.getInstance("SHA-256")
        .digest(normalizedPhone.toByteArray(Charsets.UTF_8))
      return hash.joinToString("") { "%02x".format(it) }
    }
  }
}

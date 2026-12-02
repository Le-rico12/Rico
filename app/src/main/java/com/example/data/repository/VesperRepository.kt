package com.example.data.repository

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.R
import com.example.crypto.E2eeCryptoManager
import com.example.data.model.AccentPreset
import com.example.data.model.ArMaskPreset
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ContactEntry
import com.example.data.model.DarkModePreset
import com.example.data.model.DirectoryEntry
import com.example.data.model.PhoneIndexEntry
import com.example.data.model.PrivateChallenge
import com.example.data.model.PrivateUserProfile
import com.example.data.model.RoyaltyFreeSound
import com.example.data.model.VideoEffectPreset
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoStory
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class VesperRepository(
  private val db: FirebaseFirestore,
  private val crypto: E2eeCryptoManager,
  private val auth: FirebaseAuth = Firebase.auth,
  private val storage: FirebaseStorage = Firebase.storage,
) {
  constructor(context: Context) : this(
    db = FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    ),
    crypto = E2eeCryptoManager(context.applicationContext),
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Utilisateur non authentifié.")
  }

  fun observeUserProfile(userId: String): Flow<PrivateUserProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Accès profil inter-utilisateur interdit." }
    val path = "users/$userId"
    emitAll(
      db.collection("users").document(userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(
            PrivateUserProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeContacts(userId: String): Flow<List<ContactEntry>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Accès contacts inter-utilisateur interdit." }
    val path = "users/$userId/contacts"
    emitAll(
      db.collection("users").document(userId).collection("contacts")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ContactEntry::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedBy { it.displayName.lowercase() }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeChats(userId: String): Flow<List<ChatThread>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Accès conversations inter-utilisateur interdit." }
    val path = "chats"
    emitAll(
      db.collection("chats")
        .whereArrayContains("participantUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ChatThread::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeMessages(userId: String, chatId: String): Flow<List<ChatMessage>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Accès messages inter-utilisateur interdit." }
    require(chatId.isNotBlank()) { "Identifiant de conversation manquant" }
    val path = "chats/$chatId/messages"
    emitAll(
      db.collection("chats").document(chatId).collection("messages")
        .whereArrayContains("participantUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ChatMessage::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0) }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun ensureUserBootstrap(
    defaultDisplayName: String,
    defaultPhone: String?,
    defaultEmail: String?,
  ): Result<PrivateUserProfile> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val identityKeys = crypto.getOrCreateIdentityKeyPair(uid)
      val userRef = db.collection("users").document(uid)
      path = userRef.path
      val existingUserSnap = userRef.get().await()

      val cleanName = (defaultDisplayName.ifBlank {
        defaultPhone?.takeIf { it.isNotBlank() } ?: "Utilisateur Vesper"
      }).take(50)
      val normalizedPhone = E2eeCryptoManager.normalizePhoneNumber(defaultPhone.orEmpty()).take(30)
      val cleanEmail = defaultEmail.orEmpty().trim().take(120)
      val avatarColorIndex = abs(uid.hashCode() % 6).toLong()

      if (!existingUserSnap.exists()) {
        val createPayload = mapOf(
          "userId" to uid,
          "displayName" to cleanName,
          "phoneNumber" to normalizedPhone.takeIf { it.isNotEmpty() },
          "email" to cleanEmail.takeIf { it.isNotEmpty() },
          "publicKey" to identityKeys.publicKeyBase64,
          "keyFingerprint" to identityKeys.fingerprint,
          "e2eeDefault" to true,
          "darkModePreset" to DarkModePreset.LIGHT.name,
          "accentPreset" to AccentPreset.EMERALD.name,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
        userRef.set(createPayload).await()
      } else {
        val existingKey = existingUserSnap.getString("publicKey").orEmpty()
        val existingPhone = existingUserSnap.getString("phoneNumber").orEmpty()
        val updateMap = mutableMapOf<String, Any>(
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (existingKey != identityKeys.publicKeyBase64) {
          updateMap["publicKey"] = identityKeys.publicKeyBase64
          updateMap["keyFingerprint"] = identityKeys.fingerprint
        }
        if (existingPhone.isBlank() && normalizedPhone.isNotBlank()) {
          updateMap["phoneNumber"] = normalizedPhone
        }
        if (updateMap.size > 1) {
          userRef.update(updateMap).await()
        }
      }

      val finalUserSnap = userRef.get().await()
      val profile = finalUserSnap.toObject(
        PrivateUserProfile::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
      ) ?: PrivateUserProfile(
        id = uid,
        userId = uid,
        displayName = cleanName,
        phoneNumber = normalizedPhone,
        email = cleanEmail,
        publicKey = identityKeys.publicKeyBase64,
        keyFingerprint = identityKeys.fingerprint,
      )

      syncPublicDirectoryAndPhoneIndex(
        uid = uid,
        displayName = profile.displayName.ifBlank { cleanName },
        normalizedPhone = E2eeCryptoManager.normalizePhoneNumber(profile.phoneNumber),
        publicKey = identityKeys.publicKeyBase64,
        keyFingerprint = identityKeys.fingerprint,
        avatarColorIndex = avatarColorIndex,
        photoUrl = profile.photoUrl.takeIf { it.isNotBlank() },
      )

      // Ensure personal encrypted vault ("Notes chiffrées") exists so user has an active E2EE thread immediately
      val selfChatId = buildChatId(uid, uid)
      val selfChatRef = db.collection("chats").document(selfChatId)
      if (!selfChatRef.get().await().exists()) {
        val selfChatPayload = mapOf(
          "participantUids" to listOf(uid),
          "participantNames" to mapOf(uid to profile.displayName.ifBlank { cleanName }),
          "lastMessagePreview" to "Coffre personnel chiffré prêt",
          "lastMessageEncrypted" to false,
          "lastSenderId" to uid,
          "e2eeEnabled" to true,
          "ephemeralHours" to 0L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        selfChatRef.set(selfChatPayload).await()
      }

      Result.success(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private suspend fun syncPublicDirectoryAndPhoneIndex(
    uid: String,
    displayName: String,
    normalizedPhone: String,
    publicKey: String,
    keyFingerprint: String,
    avatarColorIndex: Long,
    photoUrl: String? = null,
  ) {
    val phoneHash = E2eeCryptoManager.hashPhoneNumber(normalizedPhone)
    val maskedPhone = if (normalizedPhone.isNotBlank()) {
      E2eeCryptoManager.maskPhoneNumber(normalizedPhone)
    } else ""

    val dirRef = db.collection("directory").document(uid)
    val dirSnap = dirRef.get().await()
    if (!dirSnap.exists()) {
      val dirPayload = mapOf(
        "userId" to uid,
        "displayName" to displayName.take(50),
        "photoUrl" to photoUrl?.takeIf { it.isNotBlank() }?.take(1024),
        "maskedPhone" to maskedPhone.takeIf { it.isNotEmpty() },
        "phoneHash" to phoneHash.takeIf { it.isNotEmpty() },
        "publicKey" to publicKey,
        "keyFingerprint" to keyFingerprint,
        "avatarColorIndex" to avatarColorIndex,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null } as Map<String, Any>
      dirRef.set(dirPayload).await()
    } else {
      val dirUpdate = mapOf(
        "displayName" to displayName.take(50),
        "photoUrl" to photoUrl?.take(1024),
        "maskedPhone" to maskedPhone.takeIf { it.isNotEmpty() },
        "phoneHash" to phoneHash.takeIf { it.isNotEmpty() },
        "publicKey" to publicKey,
        "keyFingerprint" to keyFingerprint,
        "avatarColorIndex" to avatarColorIndex,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null } as Map<String, Any>
      dirRef.update(dirUpdate).await()
    }

    if (phoneHash.length == 64) {
      val idxRef = db.collection("phone_index").document(phoneHash)
      val idxSnap = idxRef.get().await()
      if (!idxSnap.exists()) {
        idxRef.set(
          mapOf(
            "userId" to uid,
            "displayName" to displayName.take(50),
            "publicKey" to publicKey,
            "keyFingerprint" to keyFingerprint,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else if (idxSnap.getString("userId") == uid) {
        idxRef.update(
          mapOf(
            "displayName" to displayName.take(50),
            "publicKey" to publicKey,
            "keyFingerprint" to keyFingerprint,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    }
  }

  suspend fun getDirectoryEntry(targetUid: String): Result<DirectoryEntry?> {
    val path = "directory/$targetUid"
    return try {
      requireUserId()
      val cleanId = targetUid.trim()
      require(cleanId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
        "Identifiant Vesper invalide"
      }
      val snap = db.collection("directory").document(cleanId).get().await()
      val entry = snap.toObject(
        DirectoryEntry::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
      )
      Result.success(entry)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun findUserByPhone(rawPhone: String): Result<PhoneIndexEntry?> {
    val normalized = E2eeCryptoManager.normalizePhoneNumber(rawPhone)
    val hash = E2eeCryptoManager.hashPhoneNumber(normalized)
    val path = "phone_index/$hash"
    return try {
      requireUserId()
      require(hash.length == 64) { "Numéro de téléphone invalide (ex: +33612345678)" }
      val snap = db.collection("phone_index").document(hash).get().await()
      val entry = snap.toObject(
        PhoneIndexEntry::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
      )
      Result.success(entry)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun addContactAndStartChat(
    myProfile: PrivateUserProfile,
    targetUid: String,
    targetName: String,
    maskedPhone: String,
    targetPublicKey: String,
    targetFingerprint: String,
    targetPhotoUrl: String = "",
  ): Result<String> {
    var path = "chats"
    return try {
      val uid = requireUserId()
      val cleanTargetUid = targetUid.trim()
      require(cleanTargetUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
        "Identifiant du contact invalide"
      }

      if (cleanTargetUid != uid) {
        val contactRef = db.collection("users").document(uid)
          .collection("contacts").document(cleanTargetUid)
        path = contactRef.path
        val contactSnap = contactRef.get().await()
        val colorIdx = abs(cleanTargetUid.hashCode() % 6).toLong()
        if (!contactSnap.exists()) {
          val payload = mapOf(
            "contactUid" to cleanTargetUid,
            "displayName" to targetName.trim().ifBlank { "Ami Vesper" }.take(50),
            "photoUrl" to targetPhotoUrl.takeIf { it.isNotBlank() }?.take(1024),
            "maskedPhone" to maskedPhone.takeIf { it.isNotBlank() }?.take(30),
            "publicKey" to targetPublicKey.takeIf { it.isNotBlank() }?.take(300),
            "keyFingerprint" to targetFingerprint.takeIf { it.isNotBlank() }?.take(80),
            "verifiedKey" to false,
            "avatarColorIndex" to colorIdx,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null } as Map<String, Any>
          contactRef.set(payload).await()
        } else {
          val updateMap = mapOf(
            "displayName" to targetName.trim().ifBlank { "Ami Vesper" }.take(50),
            "photoUrl" to targetPhotoUrl.take(1024),
            "maskedPhone" to maskedPhone.takeIf { it.isNotBlank() }?.take(30),
            "publicKey" to targetPublicKey.takeIf { it.isNotBlank() }?.take(300),
            "keyFingerprint" to targetFingerprint.takeIf { it.isNotBlank() }?.take(80),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null } as Map<String, Any>
          contactRef.update(updateMap).await()
        }
      }

      val chatId = buildChatId(uid, cleanTargetUid)
      val chatRef = db.collection("chats").document(chatId)
      path = chatRef.path
      val chatSnap = chatRef.get().await()
      val participants = if (cleanTargetUid == uid) listOf(uid) else listOf(uid, cleanTargetUid).sorted()
      val namesMap = if (cleanTargetUid == uid) {
        mapOf(uid to myProfile.displayName.ifBlank { "Moi" }.take(50))
      } else {
        mapOf(
          uid to myProfile.displayName.ifBlank { "Moi" }.take(50),
          cleanTargetUid to targetName.trim().ifBlank { "Ami Vesper" }.take(50),
        )
      }

      if (!chatSnap.exists()) {
        chatRef.set(
          mapOf(
            "participantUids" to participants,
            "participantNames" to namesMap,
            "lastMessagePreview" to "Nouvelle conversation sécurisée",
            "lastMessageEncrypted" to false,
            "lastSenderId" to uid,
            "e2eeEnabled" to myProfile.e2eeDefault,
            "ephemeralHours" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(chatId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun sendMessage(
    chat: ChatThread,
    peerPublicKey: String?,
    senderName: String,
    plaintext: String,
  ): Result<Unit> {
    val cleanText = plaintext.trim()
    if (cleanText.isEmpty()) return Result.success(Unit)
    var path = "chats/${chat.id}/messages"
    return try {
      val uid = requireUserId()
      val chatId = chat.id
      require(chatId.isNotBlank()) { "Conversation invalide" }
      val myKeys = crypto.getOrCreateIdentityKeyPair(uid)

      val useE2ee = chat.e2eeEnabled && !peerPublicKey.isNullOrBlank()
      val contentToStore: String
      val ivToStore: String
      val fingerprintToStore: String
      val previewToStore: String
      val lastCiphertext: String?
      val lastIv: String?

      if (useE2ee) {
        val encrypted = crypto.encryptMessage(
          uid = uid,
          peerPublicKeyBase64 = peerPublicKey!!,
          chatId = chatId,
          plaintext = cleanText.take(4000),
        )
        contentToStore = encrypted.ciphertextBase64.take(8192)
        ivToStore = encrypted.ivBase64.take(64)
        fingerprintToStore = encrypted.fingerprint.take(80)
        previewToStore = "Message chiffré E2EE"
        lastCiphertext = contentToStore.take(4096)
        lastIv = ivToStore
      } else {
        contentToStore = cleanText.take(8192)
        ivToStore = ""
        fingerprintToStore = myKeys.fingerprint
        previewToStore = cleanText.take(120)
        lastCiphertext = null
        lastIv = null
      }

      val msgRef = db.collection("chats").document(chatId).collection("messages").document()
      path = msgRef.path
      val msgPayload = mapOf(
        "chatId" to chatId,
        "senderId" to uid,
        "senderName" to senderName.ifBlank { "Moi" }.take(50),
        "participantUids" to chat.participantUids,
        "content" to contentToStore,
        "iv" to ivToStore,
        "keyFingerprint" to fingerprintToStore,
        "encrypted" to useE2ee,
        "ephemeralHours" to chat.ephemeralHours,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      msgRef.set(msgPayload).await()

      val chatRef = db.collection("chats").document(chatId)
      path = chatRef.path
      val chatUpdate = mapOf(
        "lastMessagePreview" to previewToStore,
        "lastMessageCiphertext" to lastCiphertext,
        "lastMessageIv" to lastIv,
        "lastMessageEncrypted" to useE2ee,
        "lastSenderId" to uid,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null } as Map<String, Any>
      chatRef.update(chatUpdate).await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateChatSecurityOptions(
    chatId: String,
    e2eeEnabled: Boolean,
    ephemeralHours: Long,
  ): Result<Unit> {
    val path = "chats/$chatId"
    return try {
      requireUserId()
      require(ephemeralHours in listOf(0L, 24L, 168L)) { "Durée éphémère invalide" }
      db.collection("chats").document(chatId).update(
        mapOf(
          "e2eeEnabled" to e2eeEnabled,
          "ephemeralHours" to ephemeralHours,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleContactVerified(contactUid: String, verified: Boolean): Result<Unit> {
    var path = "users/unknown/contacts/$contactUid"
    return try {
      val uid = requireUserId()
      path = "users/$uid/contacts/$contactUid"
      db.collection("users").document(uid)
        .collection("contacts").document(contactUid)
        .update(
          mapOf(
            "verifiedKey" to verified,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateThemePreferences(
    darkModePreset: DarkModePreset,
    accentPreset: AccentPreset,
  ): Result<Unit> {
    var path = "users/unknown"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      db.collection("users").document(uid).update(
        mapOf(
          "darkModePreset" to darkModePreset.name,
          "accentPreset" to accentPreset.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateE2eeDefault(enabled: Boolean): Result<Unit> {
    var path = "users/unknown"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      db.collection("users").document(uid).update(
        mapOf(
          "e2eeDefault" to enabled,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updatePhoneAndName(
    rawPhone: String,
    displayName: String,
  ): Result<Unit> {
    var path = "users/unknown"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      val cleanName = displayName.trim().ifBlank { "Utilisateur Vesper" }.take(50)
      val normalizedPhone = E2eeCryptoManager.normalizePhoneNumber(rawPhone).take(30)
      val keys = crypto.getOrCreateIdentityKeyPair(uid)

      val userUpdate = mapOf(
        "displayName" to cleanName,
        "phoneNumber" to normalizedPhone.takeIf { it.isNotBlank() },
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null } as Map<String, Any>
      db.collection("users").document(uid).update(userUpdate).await()

      syncPublicDirectoryAndPhoneIndex(
        uid = uid,
        displayName = cleanName,
        normalizedPhone = normalizedPhone,
        publicKey = keys.publicKeyBase64,
        keyFingerprint = keys.fingerprint,
        avatarColorIndex = abs(uid.hashCode() % 6).toLong(),
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun uploadProfilePhoto(
    imageUri: Uri,
    contentResolver: ContentResolver,
  ): Result<String> {
    return try {
      val uid = requireUserId()
      val jpegBytes = withContext(Dispatchers.IO) {
        decodeAndCompressProfileImage(contentResolver, imageUri)
      }
      val photoRef = storage.reference.child("users/$uid/profile.jpg")
      val metadata = storageMetadata {
        contentType = "image/jpeg"
      }
      photoRef.putBytes(jpegBytes, metadata).await()
      val downloadUrl = photoRef.downloadUrl.await().toString().take(1024)
      require(downloadUrl.isNotBlank()) { "URL de téléchargement Firebase Storage vide." }
      Result.success(downloadUrl)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun updateUserProfile(
    displayName: String,
    rawPhone: String,
    currentProfile: PrivateUserProfile?,
    newPhotoUri: Uri?,
    contentResolver: ContentResolver?,
    removePhoto: Boolean,
  ): Result<String> {
    var path = "users/unknown"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      val cleanName = displayName.trim()
      require(cleanName.isNotEmpty()) { "Le nom d'affichage est obligatoire." }
      val cappedName = cleanName.take(50)
      val normalizedPhone = E2eeCryptoManager.normalizePhoneNumber(rawPhone).take(30)
      val keys = crypto.getOrCreateIdentityKeyPair(uid)

      val finalPhotoUrl = when {
        newPhotoUri != null && contentResolver != null -> {
          uploadProfilePhoto(newPhotoUri, contentResolver).getOrThrow()
        }
        removePhoto -> {
          runCatching {
            storage.reference.child("users/$uid/profile.jpg").delete().await()
          }
          ""
        }
        else -> currentProfile?.photoUrl.orEmpty().take(1024)
      }

      val userUpdate = mutableMapOf<String, Any>(
        "displayName" to cappedName,
        "photoUrl" to finalPhotoUrl,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (normalizedPhone.isNotBlank() || !currentProfile?.phoneNumber.isNullOrBlank()) {
        userUpdate["phoneNumber"] = normalizedPhone
      }
      db.collection("users").document(uid).update(userUpdate).await()

      syncPublicDirectoryAndPhoneIndex(
        uid = uid,
        displayName = cappedName,
        normalizedPhone = normalizedPhone,
        publicKey = keys.publicKeyBase64,
        keyFingerprint = keys.fingerprint,
        avatarColorIndex = abs(uid.hashCode() % 6).toLong(),
        photoUrl = finalPhotoUrl,
      )
      Result.success(finalPhotoUrl)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  private fun decodeAndCompressProfileImage(
    contentResolver: ContentResolver,
    imageUri: Uri,
  ): ByteArray {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(imageUri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, boundsOpts)
    } ?: throw IllegalArgumentException("Impossible de lire l'image sélectionnée.")

    val rawW = boundsOpts.outWidth
    val rawH = boundsOpts.outHeight
    if (rawW <= 0 || rawH <= 0) {
      throw IllegalArgumentException("Fichier image invalide.")
    }

    var sampleSize = 1
    while (rawW / sampleSize > 1024 || rawH / sampleSize > 1024) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = contentResolver.openInputStream(imageUri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: throw IllegalArgumentException("Impossible de décoder la photo sélectionnée.")

    val maxDim = 512
    val scaled = if (decoded.width > maxDim || decoded.height > maxDim) {
      val ratio = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height)
      val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
      val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
      Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
        if (it !== decoded) decoded.recycle()
      }
    } else {
      decoded
    }

    return try {
      val out = ByteArrayOutputStream()
      scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
      out.toByteArray()
    } finally {
      scaled.recycle()
    }
  }

  suspend fun rotateEncryptionKeys(currentProfile: PrivateUserProfile): Result<Pair<String, String>> {
    var path = "users/unknown"
    return try {
      val uid = requireUserId()
      path = "users/$uid"
      val newKeys = crypto.regenerateIdentityKeyPair(uid)
      db.collection("users").document(uid).update(
        mapOf(
          "publicKey" to newKeys.publicKeyBase64,
          "keyFingerprint" to newKeys.fingerprint,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      syncPublicDirectoryAndPhoneIndex(
        uid = uid,
        displayName = currentProfile.displayName.ifBlank { "Utilisateur Vesper" },
        normalizedPhone = E2eeCryptoManager.normalizePhoneNumber(currentProfile.phoneNumber),
        publicKey = newKeys.publicKeyBase64,
        keyFingerprint = newKeys.fingerprint,
        avatarColorIndex = abs(uid.hashCode() % 6).toLong(),
      )
      Result.success(newKeys.publicKeyBase64 to newKeys.fingerprint)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteMessage(chatId: String, messageId: String): Result<Unit> {
    val path = "chats/$chatId/messages/$messageId"
    return try {
      requireUserId()
      db.collection("chats").document(chatId)
        .collection("messages").document(messageId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  fun decryptText(
    uid: String,
    peerPublicKey: String?,
    chatId: String,
    ciphertext: String,
    iv: String,
  ): String? {
    if (peerPublicKey.isNullOrBlank() || iv.isBlank()) return null
    return crypto.decryptMessage(
      uid = uid,
      peerPublicKeyBase64 = peerPublicKey,
      chatId = chatId,
      ciphertextBase64 = ciphertext,
      ivBase64 = iv,
    )
  }

  fun getMyPublicKey(uid: String): Pair<String, String> {
    val keys = crypto.getOrCreateIdentityKeyPair(uid)
    return keys.publicKeyBase64 to keys.fingerprint
  }

  fun observeStories(userId: String): Flow<List<VideoStory>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Accès stories inter-utilisateur interdit." }
    val path = "stories"
    emitAll(
      db.collection("stories")
        .whereArrayContains("allowedUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            VideoStory::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeChallenges(userId: String): Flow<List<PrivateChallenge>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Accès défis inter-utilisateur interdit." }
    val path = "challenges"
    emitAll(
      db.collection("challenges")
        .whereArrayContains("participantUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            PrivateChallenge::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun publishStory(
    authorName: String,
    allowedContactUids: List<String>,
    caption: String,
    subtitles: List<String>,
    filter: VideoFilterPreset,
    effect: VideoEffectPreset,
    arMask: ArMaskPreset,
    stickerText: String,
    sound: RoyaltyFreeSound,
    trimStartMs: Long,
    trimEndMs: Long,
    playbackSpeed: Double,
    dataSaverMode: Boolean,
    framesBase64: List<String>,
    localVideoUri: String?,
    challengeId: String?,
    challengeTitle: String?,
    duetParentStory: VideoStory?,
  ): Result<String> {
    var path = "stories"
    return try {
      val uid = requireUserId()
      val storyRef = db.collection("stories").document()
      path = storyRef.path

      val scopedUids = (listOf(uid) + allowedContactUids)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(50)

      val cleanFrames = framesBase64.filter { it.isNotBlank() }.take(8)
      require(cleanFrames.isNotEmpty()) { "Aucune image vidéo extraite." }

      val safeStart = trimStartMs.coerceIn(0L, 60_000L)
      val safeEnd = trimEndMs.coerceIn(safeStart + 1000L, 60_000L).coerceAtLeast(1000L)
      val safeSpeed = playbackSpeed.coerceIn(0.5, 2.0)

      val payload = mapOf(
        "authorUid" to uid,
        "authorName" to authorName.trim().ifBlank { "Moi" }.take(50),
        "allowedUids" to scopedUids,
        "caption" to caption.trim().take(300),
        "subtitles" to subtitles.take(20),
        "filterId" to filter.name,
        "effectId" to effect.name,
        "arMaskId" to arMask.name,
        "stickerText" to stickerText.trim().take(40),
        "soundId" to sound.name,
        "trimStartMs" to safeStart,
        "trimEndMs" to safeEnd,
        "playbackSpeed" to safeSpeed,
        "dataSaverMode" to dataSaverMode,
        "framesBase64" to cleanFrames,
        "localVideoUri" to localVideoUri?.takeIf { it.isNotBlank() }?.take(500),
        "challengeId" to challengeId?.takeIf { it.isNotBlank() }?.take(128),
        "challengeTitle" to challengeTitle?.takeIf { it.isNotBlank() }?.take(80),
        "duetParentStoryId" to duetParentStory?.id?.takeIf { it.isNotBlank() }?.take(128),
        "duetParentAuthorName" to duetParentStory?.authorName?.takeIf { it.isNotBlank() }?.take(50),
        "duetParentFramesBase64" to duetParentStory?.framesBase64?.take(4)?.takeIf { it.isNotEmpty() },
        "likedByUids" to emptyList<String>(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null } as Map<String, Any>

      storyRef.set(payload).await()

      if (!challengeId.isNullOrBlank()) {
        val chRef = db.collection("challenges").document(challengeId)
        path = chRef.path
        chRef.update(
          mapOf(
            "submissionCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      Result.success(storyRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleStoryLike(story: VideoStory): Result<Unit> {
    val path = "stories/${story.id}"
    return try {
      val uid = requireUserId()
      val currentlyLiked = uid in story.likedByUids
      val nextLikes = if (currentlyLiked) {
        story.likedByUids.filter { it != uid }
      } else {
        (story.likedByUids + uid).distinct().take(50)
      }
      db.collection("stories").document(story.id).update(
        mapOf(
          "likedByUids" to nextLikes,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteStory(storyId: String): Result<Unit> {
    val path = "stories/$storyId"
    return try {
      requireUserId()
      db.collection("stories").document(storyId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createChallenge(
    creatorName: String,
    title: String,
    description: String,
    badgeEmoji: String,
    durationDays: Long,
    invitedContactUids: List<String>,
  ): Result<String> {
    var path = "challenges"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim().take(80)
      require(cleanTitle.isNotEmpty()) { "Le titre du défi est requis." }
      val safeDays = if (durationDays in listOf(1L, 3L, 7L, 14L)) durationDays else 7L
      val scopedParticipants = (listOf(uid) + invitedContactUids)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(50)

      val chRef = db.collection("challenges").document()
      path = chRef.path
      chRef.set(
        mapOf(
          "creatorUid" to uid,
          "creatorName" to creatorName.trim().ifBlank { "Moi" }.take(50),
          "title" to cleanTitle,
          "description" to description.trim().take(300),
          "badgeEmoji" to badgeEmoji.trim().ifBlank { "⚡" }.take(16),
          "participantUids" to scopedParticipants,
          "submissionCount" to 0L,
          "durationDays" to safeDays,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(chRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteChallenge(challengeId: String): Result<Unit> {
    val path = "challenges/$challengeId"
    return try {
      requireUserId()
      db.collection("challenges").document(challengeId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  companion object {
    fun buildChatId(uidA: String, uidB: String): String {
      return if (uidA == uidB) "${uidA}_${uidA}"
      else listOf(uidA, uidB).sorted().joinToString("_")
    }
  }
}

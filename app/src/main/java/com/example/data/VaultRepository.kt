package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VaultRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Vault.")
    }

    fun observeBookmarks(): Flow<List<EncryptedBookmark>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EncryptedBookmark::class.java,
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
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeVaultProfile(): Flow<VaultProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/vaultProfiles/$PRIMARY_PROFILE_ID"
        emitAll(
            db.collection("users").document(uid)
                .collection("vaultProfiles").document(PRIMARY_PROFILE_ID)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            VaultProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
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

    suspend fun addEncryptedBookmark(
        cipherPayload: String,
        iv: String,
        keyFingerprint: String,
        cipherSuite: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks"
        return try {
            val uid = requireUserId()
            require(cipherPayload.length in 16..8192) { "Encrypted payload size out of bounds" }
            require(iv.length in 12..64) { "IV size out of bounds" }
            require(keyFingerprint.length in 8..128) { "Key fingerprint size out of bounds" }
            require(cipherSuite.length in 4..64) { "Cipher suite size out of bounds" }

            val docRef = db.collection("users").document(uid).collection("bookmarks").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "cipherPayload" to cipherPayload,
                "iv" to iv,
                "keyFingerprint" to keyFingerprint,
                "cipherSuite" to cipherSuite,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBookmark(bookmarkId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            require(bookmarkId.isNotBlank()) { "Bookmark ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("bookmarks").document(bookmarkId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveVaultProfile(profile: VaultProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vaultProfiles/$PRIMARY_PROFILE_ID"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("vaultProfiles").document(PRIMARY_PROFILE_ID)
            docPath = docRef.path
            val existing = docRef.get().await()

            if (!existing.exists()) {
                val createMap = mapOf(
                    "userId" to uid,
                    "defaultSearchEngine" to profile.defaultSearchEngine.take(32),
                    "adBlockEnabled" to profile.adBlockEnabled,
                    "cookieIsolationEnabled" to profile.cookieIsolationEnabled,
                    "httpsOnlyEnabled" to profile.httpsOnlyEnabled,
                    "antiMitmGuardEnabled" to profile.antiMitmGuardEnabled,
                    "dohEnabled" to profile.dohEnabled,
                    "screenShieldEnabled" to profile.screenShieldEnabled,
                    "guardPageLockEnabled" to profile.guardPageLockEnabled,
                    "guardPinHash" to profile.guardPinHash?.take(128),
                    "compactMemoryEnabled" to profile.compactMemoryEnabled,
                    "backgroundShieldEnabled" to profile.backgroundShieldEnabled,
                    "darkModeWebEnabled" to profile.darkModeWebEnabled,
                    "kdfSalt" to profile.kdfSalt?.take(256),
                    "passphraseVerifier" to profile.passphraseVerifier?.take(256),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(createMap).await()
            } else {
                val updateMap = mapOf(
                    "defaultSearchEngine" to profile.defaultSearchEngine.take(32),
                    "adBlockEnabled" to profile.adBlockEnabled,
                    "cookieIsolationEnabled" to profile.cookieIsolationEnabled,
                    "httpsOnlyEnabled" to profile.httpsOnlyEnabled,
                    "antiMitmGuardEnabled" to profile.antiMitmGuardEnabled,
                    "dohEnabled" to profile.dohEnabled,
                    "screenShieldEnabled" to profile.screenShieldEnabled,
                    "guardPageLockEnabled" to profile.guardPageLockEnabled,
                    "guardPinHash" to profile.guardPinHash?.take(128),
                    "compactMemoryEnabled" to profile.compactMemoryEnabled,
                    "backgroundShieldEnabled" to profile.backgroundShieldEnabled,
                    "darkModeWebEnabled" to profile.darkModeWebEnabled,
                    "kdfSalt" to profile.kdfSalt?.take(256),
                    "passphraseVerifier" to profile.passphraseVerifier?.take(256),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val PRIMARY_PROFILE_ID = "primary"
    }
}

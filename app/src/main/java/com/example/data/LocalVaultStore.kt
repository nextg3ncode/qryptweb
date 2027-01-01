package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.qryptVaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "qryptweb_local_zk_vault"
)

/**
 * Device-local encrypted vault store used when browsing without Google Sign-In.
 * Bookmarks are still encrypted client-side by ZeroKnowledgeVault (AES-256-GCM) before
 * being serialized here, and zero Firestore requests are made while unauthenticated.
 */
class LocalVaultStore(private val context: Context) {

    fun observeProfile(): Flow<VaultProfile> = context.qryptVaultDataStore.data.map { prefs ->
        VaultProfile(
            userId = "local",
            defaultSearchEngine = prefs[KEY_SEARCH_ENGINE] ?: "startpage",
            adBlockEnabled = prefs[KEY_ADBLOCK] ?: true,
            cookieIsolationEnabled = prefs[KEY_COOKIE_ISOLATION] ?: true,
            httpsOnlyEnabled = prefs[KEY_HTTPS_ONLY] ?: true,
            antiMitmGuardEnabled = prefs[KEY_ANTI_MITM] ?: true,
            dohEnabled = prefs[KEY_DOH_ENABLED] ?: true,
            screenShieldEnabled = prefs[KEY_SCREEN_SHIELD] ?: true,
            guardPageLockEnabled = prefs[KEY_GUARD_LOCK] ?: true,
            guardPinHash = prefs[KEY_GUARD_PIN_HASH],
            compactMemoryEnabled = prefs[KEY_COMPACT_MEMORY] ?: true,
            backgroundShieldEnabled = prefs[KEY_BACKGROUND_SHIELD] ?: true,
            darkModeWebEnabled = prefs[KEY_DARK_WEB] ?: true,
            kdfSalt = prefs[KEY_KDF_SALT],
            passphraseVerifier = prefs[KEY_PASSPHRASE_VERIFIER],
        )
    }

    suspend fun saveProfile(profile: VaultProfile) {
        context.qryptVaultDataStore.edit { prefs ->
            prefs[KEY_SEARCH_ENGINE] = profile.defaultSearchEngine
            prefs[KEY_ADBLOCK] = profile.adBlockEnabled
            prefs[KEY_COOKIE_ISOLATION] = profile.cookieIsolationEnabled
            prefs[KEY_HTTPS_ONLY] = profile.httpsOnlyEnabled
            prefs[KEY_ANTI_MITM] = profile.antiMitmGuardEnabled
            prefs[KEY_DOH_ENABLED] = profile.dohEnabled
            prefs[KEY_SCREEN_SHIELD] = profile.screenShieldEnabled
            prefs[KEY_GUARD_LOCK] = profile.guardPageLockEnabled
            if (profile.guardPinHash != null) prefs[KEY_GUARD_PIN_HASH] = profile.guardPinHash
            else prefs.remove(KEY_GUARD_PIN_HASH)
            prefs[KEY_COMPACT_MEMORY] = profile.compactMemoryEnabled
            prefs[KEY_BACKGROUND_SHIELD] = profile.backgroundShieldEnabled
            prefs[KEY_DARK_WEB] = profile.darkModeWebEnabled
            if (profile.kdfSalt != null) prefs[KEY_KDF_SALT] = profile.kdfSalt
            else prefs.remove(KEY_KDF_SALT)
            if (profile.passphraseVerifier != null) prefs[KEY_PASSPHRASE_VERIFIER] = profile.passphraseVerifier
            else prefs.remove(KEY_PASSPHRASE_VERIFIER)
        }
    }

    fun observeEncryptedBookmarks(): Flow<List<EncryptedBookmark>> =
        context.qryptVaultDataStore.data.map { prefs ->
            val raw = prefs[KEY_BOOKMARKS_JSON] ?: return@map emptyList()
            parseBookmarksJson(raw)
        }

    suspend fun addEncryptedBookmark(
        cipherPayload: String,
        iv: String,
        keyFingerprint: String,
        cipherSuite: String,
    ) {
        context.qryptVaultDataStore.edit { prefs ->
            val existing = prefs[KEY_BOOKMARKS_JSON]?.let(::parseBookmarksJson).orEmpty().toMutableList()
            existing.add(
                EncryptedBookmark(
                    id = "local_${UUID.randomUUID().toString().take(8)}",
                    userId = "local",
                    cipherPayload = cipherPayload,
                    iv = iv,
                    keyFingerprint = keyFingerprint,
                    cipherSuite = cipherSuite,
                )
            )
            prefs[KEY_BOOKMARKS_JSON] = encodeBookmarksJson(existing)
        }
    }

    suspend fun deleteBookmark(bookmarkId: String) {
        context.qryptVaultDataStore.edit { prefs ->
            val existing = prefs[KEY_BOOKMARKS_JSON]?.let(::parseBookmarksJson).orEmpty()
            val updated = existing.filterNot { it.id == bookmarkId }
            prefs[KEY_BOOKMARKS_JSON] = encodeBookmarksJson(updated)
        }
    }

    private fun parseBookmarksJson(raw: String): List<EncryptedBookmark> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        EncryptedBookmark(
                            id = obj.optString("id"),
                            userId = "local",
                            cipherPayload = obj.optString("cipherPayload"),
                            iv = obj.optString("iv"),
                            keyFingerprint = obj.optString("keyFingerprint"),
                            cipherSuite = obj.optString("cipherSuite"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeBookmarksJson(list: List<EncryptedBookmark>): String {
        val arr = JSONArray()
        list.forEach { bm ->
            arr.put(
                JSONObject().apply {
                    put("id", bm.id)
                    put("cipherPayload", bm.cipherPayload)
                    put("iv", bm.iv)
                    put("keyFingerprint", bm.keyFingerprint)
                    put("cipherSuite", bm.cipherSuite)
                }
            )
        }
        return arr.toString()
    }

    companion object {
        private val KEY_SEARCH_ENGINE = stringPreferencesKey("default_search_engine")
        private val KEY_ADBLOCK = booleanPreferencesKey("adblock_enabled")
        private val KEY_COOKIE_ISOLATION = booleanPreferencesKey("cookie_isolation_enabled")
        private val KEY_HTTPS_ONLY = booleanPreferencesKey("https_only_enabled")
        private val KEY_ANTI_MITM = booleanPreferencesKey("anti_mitm_guard_enabled")
        private val KEY_DOH_ENABLED = booleanPreferencesKey("doh_enabled")
        private val KEY_SCREEN_SHIELD = booleanPreferencesKey("screen_shield_enabled")
        private val KEY_GUARD_LOCK = booleanPreferencesKey("guard_page_lock_enabled")
        private val KEY_GUARD_PIN_HASH = stringPreferencesKey("guard_pin_hash")
        private val KEY_COMPACT_MEMORY = booleanPreferencesKey("compact_memory_enabled")
        private val KEY_BACKGROUND_SHIELD = booleanPreferencesKey("background_shield_enabled")
        private val KEY_DARK_WEB = booleanPreferencesKey("dark_mode_web_enabled")
        private val KEY_KDF_SALT = stringPreferencesKey("kdf_salt")
        private val KEY_PASSPHRASE_VERIFIER = stringPreferencesKey("passphrase_verifier")
        private val KEY_BOOKMARKS_JSON = stringPreferencesKey("encrypted_bookmarks_json")
    }
}

package com.example.wallet

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.crypto.ZeroKnowledgeVault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.walletVaultDataStore by preferencesDataStore(name = "qryptweb_web3_wallet_vault")

/**
 * Encrypted local wallet store backed by DataStore + ZeroKnowledgeVault (AES-256-GCM).
 * All mnemonics, private keys, and WIFs are stored encrypted at rest.
 */
class EncryptedWalletStore(
    private val context: Context,
    private val zeroKnowledgeVault: ZeroKnowledgeVault,
) {
    private val summariesKey = stringPreferencesKey("wallets_summary_enc")
    private val summariesIvKey = stringPreferencesKey("wallets_summary_iv")
    private val summariesSuiteKey = stringPreferencesKey("wallets_summary_suite")

    private val activeWalletIdKey = stringPreferencesKey("active_wallet_id")
    private val activeNetworkKey = stringPreferencesKey("active_network_name")

    fun observeWallets(): Flow<List<Web3WalletSummary>> = context.walletVaultDataStore.data.map { prefs ->
        val cipher = prefs[summariesKey] ?: return@map emptyList()
        val iv = prefs[summariesIvKey] ?: return@map emptyList()
        val suite = prefs[summariesSuiteKey] ?: "PQ-HW-AES256-GCM"
        val plain = zeroKnowledgeVault.decryptSecretPayload(cipher, iv, suite) ?: return@map emptyList()
        parseSummaries(plain)
    }

    fun observeActiveWalletId(): Flow<String?> = context.walletVaultDataStore.data.map { prefs ->
        prefs[activeWalletIdKey]
    }

    fun observeActiveNetwork(): Flow<CryptoNetwork> = context.walletVaultDataStore.data.map { prefs ->
        val name = prefs[activeNetworkKey]
        runCatching { if (name != null) CryptoNetwork.valueOf(name) else CryptoNetwork.ETH_SEPOLIA }
            .getOrDefault(CryptoNetwork.ETH_SEPOLIA)
    }

    suspend fun saveWallet(summary: Web3WalletSummary, secrets: WalletSecretsDecrypted) {
        val current = observeWallets().first().filterNot { it.id == summary.id } + summary
        val summariesJson = JSONArray().apply {
            current.forEach { w ->
                put(
                    JSONObject().apply {
                        put("id", w.id)
                        put("name", w.name)
                        put("standard", w.standard.name)
                        put("evmAddress", w.evmAddress)
                        put("btcMainnetAddress", w.btcMainnetAddress)
                        put("btcTestnetAddress", w.btcTestnetAddress)
                        put("pqAnchorFingerprint", w.pqAnchorFingerprint)
                        put("createdAtMillis", w.createdAtMillis)
                    }
                )
            }
        }.toString()

        val secretJson = JSONObject().apply {
            put("walletId", secrets.walletId)
            put("mnemonic", secrets.mnemonic)
            put("evmPrivateKeyHex", secrets.evmPrivateKeyHex)
            put("btcMainnetWif", secrets.btcMainnetWif)
            put("btcTestnetWif", secrets.btcTestnetWif)
            put("pqSecretDigest", secrets.pqSecretDigest)
        }.toString()

        val sumEnv = zeroKnowledgeVault.encryptSecretPayload(summariesJson)
        val secEnv = zeroKnowledgeVault.encryptSecretPayload(secretJson)

        context.walletVaultDataStore.edit { prefs ->
            prefs[summariesKey] = sumEnv.cipherPayload
            prefs[summariesIvKey] = sumEnv.iv
            prefs[summariesSuiteKey] = sumEnv.cipherSuite
            prefs[secretCipherKey(summary.id)] = secEnv.cipherPayload
            prefs[secretIvKey(summary.id)] = secEnv.iv
            prefs[secretSuiteKey(summary.id)] = secEnv.cipherSuite
            prefs[activeWalletIdKey] = summary.id
        }
    }

    suspend fun loadSecrets(walletId: String): WalletSecretsDecrypted? {
        val prefs = context.walletVaultDataStore.data.first()
        val cipher = prefs[secretCipherKey(walletId)] ?: return null
        val iv = prefs[secretIvKey(walletId)] ?: return null
        val suite = prefs[secretSuiteKey(walletId)] ?: "PQ-HW-AES256-GCM"
        val plain = zeroKnowledgeVault.decryptSecretPayload(cipher, iv, suite) ?: return null
        return runCatching {
            val obj = JSONObject(plain)
            WalletSecretsDecrypted(
                walletId = obj.optString("walletId", walletId),
                mnemonic = obj.optString("mnemonic", ""),
                evmPrivateKeyHex = obj.getString("evmPrivateKeyHex"),
                btcMainnetWif = obj.optString("btcMainnetWif", ""),
                btcTestnetWif = obj.optString("btcTestnetWif", ""),
                pqSecretDigest = obj.optString("pqSecretDigest", ""),
            )
        }.getOrNull()
    }

    suspend fun deleteWallet(walletId: String) {
        val remaining = observeWallets().first().filterNot { it.id == walletId }
        val sumJson = JSONArray().apply {
            remaining.forEach { w ->
                put(
                    JSONObject().apply {
                        put("id", w.id)
                        put("name", w.name)
                        put("standard", w.standard.name)
                        put("evmAddress", w.evmAddress)
                        put("btcMainnetAddress", w.btcMainnetAddress)
                        put("btcTestnetAddress", w.btcTestnetAddress)
                        put("pqAnchorFingerprint", w.pqAnchorFingerprint)
                        put("createdAtMillis", w.createdAtMillis)
                    }
                )
            }
        }.toString()
        val sumEnv = zeroKnowledgeVault.encryptSecretPayload(sumJson)

        context.walletVaultDataStore.edit { prefs ->
            prefs[summariesKey] = sumEnv.cipherPayload
            prefs[summariesIvKey] = sumEnv.iv
            prefs[summariesSuiteKey] = sumEnv.cipherSuite
            prefs.remove(secretCipherKey(walletId))
            prefs.remove(secretIvKey(walletId))
            prefs.remove(secretSuiteKey(walletId))
            if (prefs[activeWalletIdKey] == walletId) {
                val nextId = remaining.firstOrNull()?.id
                if (nextId != null) prefs[activeWalletIdKey] = nextId
                else prefs.remove(activeWalletIdKey)
            }
        }
    }

    suspend fun setActiveWallet(walletId: String) {
        context.walletVaultDataStore.edit { prefs ->
            prefs[activeWalletIdKey] = walletId
        }
    }

    suspend fun setActiveNetwork(network: CryptoNetwork) {
        context.walletVaultDataStore.edit { prefs ->
            prefs[activeNetworkKey] = network.name
        }
    }

    private fun parseSummaries(plain: String): List<Web3WalletSummary> = runCatching {
        val arr = JSONArray(plain)
        List(arr.length()) { idx ->
            val obj = arr.getJSONObject(idx)
            val stdName = obj.optString("standard", WalletStandard.BIP44_EVM_12.name)
            val std = runCatching { WalletStandard.valueOf(stdName) }.getOrDefault(WalletStandard.BIP44_EVM_12)
            Web3WalletSummary(
                id = obj.getString("id"),
                name = obj.optString("name", "Web3 Wallet"),
                standard = std,
                evmAddress = obj.getString("evmAddress"),
                btcMainnetAddress = obj.optString("btcMainnetAddress", ""),
                btcTestnetAddress = obj.optString("btcTestnetAddress", ""),
                pqAnchorFingerprint = obj.optString("pqAnchorFingerprint", ""),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
            )
        }
    }.getOrDefault(emptyList())

    private fun secretCipherKey(id: String) = stringPreferencesKey("w3_sec_c_$id")
    private fun secretIvKey(id: String) = stringPreferencesKey("w3_sec_i_$id")
    private fun secretSuiteKey(id: String) = stringPreferencesKey("w3_sec_s_$id")
}

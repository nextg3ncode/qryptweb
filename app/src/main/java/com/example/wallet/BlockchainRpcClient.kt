package com.example.wallet

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.net.URI
import java.util.concurrent.TimeUnit

data class BalanceSnapshot(
    val atomicUnits: BigInteger,
    val fullFormatted: String,
    val microUnitsFormatted: String,
    val endpointHost: String,
    val fetchedLive: Boolean,
    val note: String = "",
)

data class EvmFeeQuote(
    val nonce: Long,
    val gasPriceWei: BigInteger,
    val endpointHost: String,
)

/**
 * Automatic multi-node RPC client for balance reads, nonce/gas queries,
 * and raw transaction broadcasts across Ethereum Mainnet, Sepolia, Polygon, Amoy, and Bitcoin.
 */
class BlockchainRpcClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchBalance(
        wallet: Web3WalletSummary,
        network: CryptoNetwork,
    ): BalanceSnapshot = withContext(Dispatchers.IO) {
        val address = wallet.addressFor(network)
        if (network.isEvm) {
            fetchEvmBalance(address, network)
        } else {
            fetchBtcBalance(address, network)
        }
    }

    private fun fetchEvmBalance(address: String, network: CryptoNetwork): BalanceSnapshot {
        val bodyJson = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("method", "eth_getBalance")
            put("params", JSONArray().put(address).put("latest"))
            put("id", 1)
        }.toString()

        var lastError = "No RPC endpoint reachable"
        for (rpcUrl in network.rpcUrls) {
            try {
                val req = Request.Builder()
                    .url(rpcUrl)
                    .post(bodyJson.toRequestBody(jsonMedia))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        lastError = "HTTP ${resp.code} from ${hostOf(rpcUrl)}"
                        return@use
                    }
                    val obj = JSONObject(raw)
                    val hex = obj.optString("result", "")
                    if (hex.startsWith("0x")) {
                        val wei = BigInteger(hex.removePrefix("0x").ifEmpty { "0" }, 16)
                        return BalanceSnapshot(
                            atomicUnits = wei,
                            fullFormatted = network.formatFullBalance(wei),
                            microUnitsFormatted = network.formatMicroUnits(wei),
                            endpointHost = hostOf(rpcUrl),
                            fetchedLive = true,
                        )
                    } else if (obj.has("error")) {
                        lastError = obj.getJSONObject("error").optString("message", lastError)
                    }
                }
            } catch (e: Exception) {
                lastError = "${hostOf(rpcUrl)}: ${e.localizedMessage ?: "error"}"
            }
        }
        return BalanceSnapshot(
            atomicUnits = BigInteger.ZERO,
            fullFormatted = network.zeroBalanceFormatted(),
            microUnitsFormatted = network.formatMicroUnits(BigInteger.ZERO),
            endpointHost = "offline",
            fetchedLive = false,
            note = lastError,
        )
    }

    private fun fetchBtcBalance(address: String, network: CryptoNetwork): BalanceSnapshot {
        val base = network.rpcUrls.firstOrNull().orEmpty()
        return try {
            val req = Request.Builder()
                .url("$base/address/$address")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return BalanceSnapshot(
                        atomicUnits = BigInteger.ZERO,
                        fullFormatted = network.zeroBalanceFormatted(),
                        microUnitsFormatted = network.formatMicroUnits(BigInteger.ZERO),
                        endpointHost = hostOf(base),
                        fetchedLive = false,
                        note = "HTTP ${resp.code}",
                    )
                }
                val obj = JSONObject(resp.body?.string().orEmpty())
                val stats = obj.optJSONObject("chain_stats")
                val funded = stats?.optLong("funded_txo_sum", 0L) ?: 0L
                val spent = stats?.optLong("spent_txo_sum", 0L) ?: 0L
                val mempool = obj.optJSONObject("mempool_stats")
                val pendingFunded = mempool?.optLong("funded_txo_sum", 0L) ?: 0L
                val pendingSpent = mempool?.optLong("spent_txo_sum", 0L) ?: 0L
                val sats = BigInteger.valueOf((funded - spent + pendingFunded - pendingSpent).coerceAtLeast(0L))
                BalanceSnapshot(
                    atomicUnits = sats,
                    fullFormatted = network.formatFullBalance(sats),
                    microUnitsFormatted = network.formatMicroUnits(sats),
                    endpointHost = hostOf(base),
                    fetchedLive = true,
                )
            }
        } catch (e: Exception) {
            BalanceSnapshot(
                atomicUnits = BigInteger.ZERO,
                fullFormatted = network.zeroBalanceFormatted(),
                microUnitsFormatted = network.formatMicroUnits(BigInteger.ZERO),
                endpointHost = "offline",
                fetchedLive = false,
                note = e.localizedMessage ?: "error",
            )
        }
    }

    suspend fun fetchEvmFeeQuoteAndNonce(
        address: String,
        network: CryptoNetwork,
    ): EvmFeeQuote = withContext(Dispatchers.IO) {
        val defaultGas = if (network == CryptoNetwork.POLYGON_MAINNET || network == CryptoNetwork.POLYGON_AMOY) {
            BigInteger.valueOf(35_000_000_000L) // 35 Gwei
        } else {
            BigInteger.valueOf(15_000_000_000L) // 15 Gwei
        }
        for (rpcUrl in network.rpcUrls) {
            try {
                val nonceHex = rpcSingleCall(rpcUrl, "eth_getTransactionCount", JSONArray().put(address).put("pending"))
                val gasHex = rpcSingleCall(rpcUrl, "eth_gasPrice", JSONArray())
                if (nonceHex != null && gasHex != null) {
                    val nonce = nonceHex.removePrefix("0x").ifEmpty { "0" }.toLong(16)
                    val gasPrice = BigInteger(gasHex.removePrefix("0x").ifEmpty { "0" }, 16)
                        .max(BigInteger.valueOf(1_000_000_000L))
                    return@withContext EvmFeeQuote(
                        nonce = nonce,
                        gasPriceWei = gasPrice,
                        endpointHost = hostOf(rpcUrl),
                    )
                }
            } catch (_: Exception) {
                // try next public RPC automatically
            }
        }
        EvmFeeQuote(nonce = 0L, gasPriceWei = defaultGas, endpointHost = "local-fallback")
    }

    /**
     * Broadcasts a signed raw transaction across public nodes automatically.
     * Never simulates success on failure — always reports honest RPC errors.
     */
    suspend fun broadcastCommonTransaction(
        signedRawHex: String,
        expectedTxId: String,
        network: CryptoNetwork,
    ): CommonBroadcastResult = withContext(Dispatchers.IO) {
        if (!network.isEvm) {
            val base = network.rpcUrls.firstOrNull().orEmpty()
            return@withContext try {
                val req = Request.Builder()
                    .url("$base/tx")
                    .post(signedRawHex.removePrefix("0x").toRequestBody("text/plain".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty().trim()
                    if (resp.isSuccessful && body.length == 64) {
                        CommonBroadcastResult(
                            accepted = true,
                            txId = body,
                            endpointHost = hostOf(base),
                            message = "Broadcast accepted by ${hostOf(base)}",
                        )
                    } else {
                        CommonBroadcastResult(
                            accepted = false,
                            txId = expectedTxId,
                            endpointHost = hostOf(base),
                            message = "Rejected (HTTP ${resp.code}): ${body.take(120).ifBlank { "no response" }}",
                        )
                    }
                }
            } catch (e: Exception) {
                CommonBroadcastResult(
                    accepted = false,
                    txId = expectedTxId,
                    endpointHost = hostOf(base),
                    message = "Broadcast error: ${e.localizedMessage ?: "network unreachable"}",
                )
            }
        }

        val params = JSONArray().put(signedRawHex)
        val payload = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("method", "eth_sendRawTransaction")
            put("params", params)
            put("id", 1)
        }.toString()

        var lastError = "All public RPC endpoints unreachable"
        var lastHost = "none"
        for (rpcUrl in network.rpcUrls) {
            lastHost = hostOf(rpcUrl)
            try {
                val req = Request.Builder()
                    .url(rpcUrl)
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    if (resp.isSuccessful && obj != null) {
                        if (obj.has("result") && !obj.isNull("result")) {
                            val txHash = obj.getString("result")
                            return@withContext CommonBroadcastResult(
                                accepted = true,
                                txId = txHash,
                                endpointHost = lastHost,
                                message = "Broadcast accepted by $lastHost",
                            )
                        } else if (obj.has("error")) {
                            lastError = obj.getJSONObject("error").optString("message", "RPC error")
                        }
                    } else {
                        lastError = "HTTP ${resp.code} from $lastHost"
                    }
                }
            } catch (e: Exception) {
                lastError = "$lastHost: ${e.localizedMessage ?: "network error"}"
            }
        }

        CommonBroadcastResult(
            accepted = false,
            txId = expectedTxId,
            endpointHost = lastHost,
            message = "Broadcast failed — $lastError",
        )
    }

    private fun rpcSingleCall(url: String, method: String, params: JSONArray): String? {
        val body = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("method", method)
            put("params", params)
            put("id", 1)
        }.toString()
        val req = Request.Builder()
            .url(url)
            .post(body.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val obj = JSONObject(resp.body?.string().orEmpty())
            val res = obj.optString("result", "")
            return res.takeIf { it.startsWith("0x") }
        }
    }

    private fun hostOf(url: String): String =
        runCatching { URI(url).host ?: url }.getOrDefault(url)
}

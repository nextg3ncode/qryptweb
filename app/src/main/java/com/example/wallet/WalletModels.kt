package com.example.wallet

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

enum class WalletSecurityTier(
    val label: String,
    val badge: String,
    val securityLevel: Int,
) {
    COMMON(
        label = "Common / Standard",
        badge = "TIER 1 • COMMON",
        securityLevel = 1,
    ),
    ENHANCED(
        label = "Enhanced Modern",
        badge = "TIER 2 • ENHANCED",
        securityLevel = 2,
    ),
    AIR_GAPPED(
        label = "Cold / Air-Gapped",
        badge = "TIER 3 • HARDENED",
        securityLevel = 3,
    ),
    POST_QUANTUM_HYBRID(
        label = "Post-Quantum Hybrid",
        badge = "TIER 4 • PQ-MAX",
        securityLevel = 4,
    ),
}

/**
 * All supported wallet types ordered strictly from common / less secure
 * up to air-gapped and post-quantum hybrid schemes.
 */
enum class WalletStandard(
    val displayName: String,
    val shortCode: String,
    val derivationPath: String,
    val wordCount: Int,
    val tier: WalletSecurityTier,
    val securityRank: Int,
    val description: String,
    val supportsEvm: Boolean = true,
    val supportsBtc: Boolean = true,
) {
    BIP44_EVM_12(
        displayName = "BIP-44 Standard EVM (12-word)",
        shortCode = "BIP-44",
        derivationPath = "m/44'/60'/0'/0/0",
        wordCount = 12,
        tier = WalletSecurityTier.COMMON,
        securityRank = 1,
        description = "Widely compatible legacy mnemonic wallet for Ethereum & EVM chains. Least resistant to entropy loss or quantum threats.",
    ),
    BIP84_NATIVE_SEGWIT(
        displayName = "BIP-84 Native SegWit (bc1q)",
        shortCode = "BIP-84",
        derivationPath = "m/84'/0'/0'/0/0",
        wordCount = 12,
        tier = WalletSecurityTier.ENHANCED,
        securityRank = 2,
        description = "Modern Bech32 SegWit derivation with lower BTC fees, stronger address checksums, and paired EVM support.",
    ),
    BIP86_TAPROOT(
        displayName = "BIP-86 Taproot (bc1p)",
        shortCode = "BIP-86",
        derivationPath = "m/86'/0'/0'/0/0",
        wordCount = 12,
        tier = WalletSecurityTier.ENHANCED,
        securityRank = 3,
        description = "Taproot-ready key hierarchy with improved privacy characteristics and dual-chain Ethereum compatibility.",
    ),
    BIP39_AIRGAPPED_24(
        displayName = "BIP-39 Air-Gapped Cold (24-word)",
        shortCode = "COLD-24",
        derivationPath = "m/44'/60'/0'/0/0",
        wordCount = 24,
        tier = WalletSecurityTier.AIR_GAPPED,
        securityRank = 4,
        description = "256-bit entropy 24-word cold wallet engineered for offline raw transaction signing and high-value storage.",
    ),
    PQ_MLKEM_HYBRID(
        displayName = "Post-Quantum ML-KEM-768 + Secp256k1",
        shortCode = "PQ-KEM",
        derivationPath = "m/44'/60'/99'/0/0",
        wordCount = 24,
        tier = WalletSecurityTier.POST_QUANTUM_HYBRID,
        securityRank = 5,
        description = "Hybrid classical Secp256k1 wallet anchored with a lattice ML-KEM-768 post-quantum fingerprint keypair.",
    ),
    PQ_LAMPORT_DUAL(
        displayName = "Post-Quantum Hash-Dual + EVM (Max)",
        shortCode = "PQ-MAX",
        derivationPath = "m/44'/60'/1337'/0/0",
        wordCount = 24,
        tier = WalletSecurityTier.POST_QUANTUM_HYBRID,
        securityRank = 6,
        description = "Highest security tier: 256-bit seed bound to SHA-512 hash-based quantum anchor + ML-KEM hybrid commitment.",
    );

    companion object {
        val orderedBySecurity: List<WalletStandard> = entries.sortedBy { it.securityRank }
    }
}

enum class CryptoNetwork(
    val displayName: String,
    val shortName: String,
    val symbol: String,
    val chainId: Long?,
    val decimals: Int,
    val isEvm: Boolean,
    val isTestnet: Boolean,
    val microUnitLabel: String,
    val explorerTxBaseUrl: String,
    val explorerAddressBaseUrl: String,
    val rpcUrls: List<String>,
) {
    ETH_MAINNET(
        displayName = "Ethereum Mainnet",
        shortName = "ETH Main",
        symbol = "ETH",
        chainId = 1L,
        decimals = 18,
        isEvm = true,
        isTestnet = false,
        microUnitLabel = "Wei",
        explorerTxBaseUrl = "https://etherscan.io/tx/",
        explorerAddressBaseUrl = "https://etherscan.io/address/",
        rpcUrls = listOf(
            "https://ethereum-rpc.publicnode.com",
            "https://cloudflare-eth.com",
            "https://rpc.ankr.com/eth",
        ),
    ),
    ETH_SEPOLIA(
        displayName = "Ethereum Sepolia",
        shortName = "Sepolia",
        symbol = "ETH",
        chainId = 11155111L,
        decimals = 18,
        isEvm = true,
        isTestnet = true,
        microUnitLabel = "Wei",
        explorerTxBaseUrl = "https://sepolia.etherscan.io/tx/",
        explorerAddressBaseUrl = "https://sepolia.etherscan.io/address/",
        rpcUrls = listOf(
            "https://ethereum-sepolia-rpc.publicnode.com",
            "https://rpc.sepolia.org",
            "https://rpc2.sepolia.org",
        ),
    ),
    POLYGON_MAINNET(
        displayName = "Polygon Mainnet",
        shortName = "Polygon",
        symbol = "MATIC",
        chainId = 137L,
        decimals = 18,
        isEvm = true,
        isTestnet = false,
        microUnitLabel = "Wei",
        explorerTxBaseUrl = "https://polygonscan.com/tx/",
        explorerAddressBaseUrl = "https://polygonscan.com/address/",
        rpcUrls = listOf(
            "https://polygon-bor-rpc.publicnode.com",
            "https://polygon-rpc.com",
        ),
    ),
    POLYGON_AMOY(
        displayName = "Polygon Amoy",
        shortName = "Amoy",
        symbol = "POL",
        chainId = 80002L,
        decimals = 18,
        isEvm = true,
        isTestnet = true,
        microUnitLabel = "Wei",
        explorerTxBaseUrl = "https://amoy.polygonscan.com/tx/",
        explorerAddressBaseUrl = "https://amoy.polygonscan.com/address/",
        rpcUrls = listOf(
            "https://polygon-amoy-bor-rpc.publicnode.com",
            "https://rpc-amoy.polygon.technology",
        ),
    ),
    BTC_MAINNET(
        displayName = "Bitcoin Mainnet",
        shortName = "BTC Main",
        symbol = "BTC",
        chainId = null,
        decimals = 8,
        isEvm = false,
        isTestnet = false,
        microUnitLabel = "sats",
        explorerTxBaseUrl = "https://mempool.space/tx/",
        explorerAddressBaseUrl = "https://mempool.space/address/",
        rpcUrls = listOf("https://mempool.space/api"),
    ),
    BTC_TESTNET(
        displayName = "Bitcoin Testnet",
        shortName = "BTC Test",
        symbol = "tBTC",
        chainId = null,
        decimals = 8,
        isEvm = false,
        isTestnet = true,
        microUnitLabel = "sats",
        explorerTxBaseUrl = "https://mempool.space/testnet/tx/",
        explorerAddressBaseUrl = "https://mempool.space/testnet/address/",
        rpcUrls = listOf("https://mempool.space/testnet/api"),
    );

    fun txExplorerUrl(txId: String): String = "$explorerTxBaseUrl${txId.trim()}"

    fun addressExplorerUrl(address: String): String = "$explorerAddressBaseUrl${address.trim()}"

    fun zeroBalanceFormatted(): String = formatFullBalance(BigInteger.ZERO, this)

    fun formatFullBalance(atomicUnits: BigInteger): String = formatFullBalance(atomicUnits, this)

    fun formatMicroUnits(atomicUnits: BigInteger): String = formatMicroUnits(atomicUnits, this)

    companion object {
        fun formatFullBalance(atomicUnits: BigInteger, network: CryptoNetwork): String {
            val decimal = BigDecimal(atomicUnits)
                .movePointLeft(network.decimals)
                .setScale(network.decimals, RoundingMode.DOWN)
            return "${decimal.toPlainString()} ${network.symbol}"
        }

        fun formatMicroUnits(atomicUnits: BigInteger, network: CryptoNetwork): String {
            return if (network.isEvm) {
                val gwei = BigDecimal(atomicUnits)
                    .movePointLeft(9)
                    .setScale(9, RoundingMode.DOWN)
                    .toPlainString()
                "$gwei Gwei • ${atomicUnits.toString(10)} Wei"
            } else {
                "${atomicUnits.toString(10)} satoshis (${network.microUnitLabel})"
            }
        }

        fun parseAmountToAtomicUnits(amountText: String, network: CryptoNetwork): BigInteger? {
            val cleaned = amountText.trim().replace(",", "")
            if (cleaned.isEmpty()) return null
            val bd = runCatching { BigDecimal(cleaned) }.getOrNull() ?: return null
            if (bd <= BigDecimal.ZERO) return null
            val scaled = bd.movePointRight(network.decimals)
            if (scaled.stripTrailingZeros().scale() > 0) return null
            return scaled.toBigIntegerExact()
        }
    }
}

data class Web3WalletSummary(
    val id: String,
    val name: String,
    val standard: WalletStandard,
    val evmAddress: String,
    val btcMainnetAddress: String,
    val btcTestnetAddress: String,
    val pqAnchorFingerprint: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    fun addressFor(network: CryptoNetwork): String = when (network) {
        CryptoNetwork.BTC_MAINNET -> btcMainnetAddress
        CryptoNetwork.BTC_TESTNET -> btcTestnetAddress
        else -> evmAddress
    }
}

data class WalletSecretsDecrypted(
    val walletId: String,
    val mnemonic: String,
    val evmPrivateKeyHex: String,
    val btcMainnetWif: String,
    val btcTestnetWif: String,
    val pqSecretDigest: String = "",
)

enum class TransferLifecyclePhase(val label: String) {
    IDLE("Ready"),
    TXID_CREATED_SCHEDULED("TXID Broadcast • Timer Running"),
    CONCLUDED("Transaction Concluded"),
    CANCELLED("Cancelled"),
    FAILED("Broadcast Failed"),
}

data class OfflineRawTxPackage(
    val network: CryptoNetwork,
    val fromAddress: String,
    val toAddress: String,
    val amountDisplay: String,
    val atomicAmount: String,
    val nonce: Long,
    val gasLimit: Long,
    val gasPriceWei: String,
    val unsignedPayloadHex: String,
    val signedRawTxHex: String,
    val txId: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val timerTotalSeconds: Int = 0,
    val timerRemainingSeconds: Int = 0,
    val phase: TransferLifecyclePhase = TransferLifecyclePhase.IDLE,
    val statusNote: String = "",
)

data class CommonBroadcastResult(
    val accepted: Boolean,
    val txId: String,
    val endpointHost: String,
    val message: String,
)

fun formatTxCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return if (mins > 0) "%02d:%02d".format(mins, secs) else "${secs}s"
}

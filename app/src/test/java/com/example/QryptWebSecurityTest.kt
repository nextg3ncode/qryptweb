package com.example

import com.example.crypto.ZeroKnowledgeVault
import com.example.security.AdBlockEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QryptWebSecurityTest {

    @Test
    fun `adblock blocks ad and tracker hosts while allowing startpage`() {
        val engine = AdBlockEngine()

        val adRes = engine.evaluateRequest("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", isMainFrame = false)
        assertTrue(adRes.blocked)

        val trackerRes = engine.evaluateRequest("https://www.google-analytics.com/analytics.js", isMainFrame = false)
        assertTrue(trackerRes.blocked)

        val startpageRes = engine.evaluateRequest("https://www.startpage.com/sp/search?query=privacy", isMainFrame = false)
        assertFalse(startpageRes.blocked)

        assertEquals(1, engine.getTotalBlockedAds())
        assertEquals(1, engine.getTotalBlockedTrackers())
    }

    @Test
    fun `adblock strips tracking query parameters cleanly`() {
        val engine = AdBlockEngine()
        val dirty = "https://example.org/article?id=42&utm_source=x&fbclid=abc123&gclid=xyz"
        val clean = engine.stripTrackingParams(dirty)
        assertEquals("https://example.org/article?id=42", clean)
    }

    @Test
    fun `zero knowledge passphrase vault encrypts and decrypts with PBKDF2-SHA512`() {
        val vault = ZeroKnowledgeVault()
        val salt = vault.generateSaltBase64()
        val verifier = vault.derivePassphraseVerifier("quantum-nebula-99", salt)

        assertFalse(vault.unlockWithPassphrase("wrong-passphrase", salt, verifier))
        assertTrue(vault.unlockWithPassphrase("quantum-nebula-99", salt, verifier))

        val env = vault.encryptBookmark("Startpage", "https://www.startpage.com")
        assertTrue(env.cipherSuite.contains("AES256-GCM"))
        val decrypted = vault.decryptBookmark(env.cipherPayload, env.iv, env.cipherSuite)
        assertNotNull(decrypted)
        assertEquals("Startpage", decrypted?.first)
        assertEquals("https://www.startpage.com", decrypted?.second)

        vault.wipeAndRotateSessionKeys()
        assertNull(vault.decryptBookmark(env.cipherPayload, env.iv, env.cipherSuite))
    }

    @Test
    fun `post quantum hybrid kem recovers exact shared secret and rejects tampered ciphertext`() {
        val kp = com.example.crypto.PostQuantumHybridKem.generateKeyPair()
        val enc = com.example.crypto.PostQuantumHybridKem.encapsulate(kp)
        val dec = com.example.crypto.PostQuantumHybridKem.decapsulate(kp, enc.ciphertext)

        assertEquals(32, enc.sharedSecret.size)
        assertTrue(java.security.MessageDigest.isEqual(enc.sharedSecret, dec))

        // Flip a bit in uCompressed to test Fujisaki-Okamoto implicit rejection
        val tamperedU = Array(enc.ciphertext.uCompressed.size) { i ->
            enc.ciphertext.uCompressed[i].copyOf()
        }
        tamperedU[0][0] = tamperedU[0][0] xor 1
        val tamperedCt = enc.ciphertext.copy(uCompressed = tamperedU)
        val rejected = com.example.crypto.PostQuantumHybridKem.decapsulate(kp, tamperedCt)
        assertFalse(java.security.MessageDigest.isEqual(enc.sharedSecret, rejected))
    }

    @Test
    fun `network guard detects spki pin mismatch mitm and weak ciphers and poisoned dns`() {
        val guard = com.example.crypto.QuantumNetworkGuard()

        assertEquals(
            com.example.crypto.PinEvaluation.TRUSTED_FIRST_USE,
            guard.evaluatePinContinuity("www.startpage.com", "sha256/leaf1", "sha256/issuerA"),
        )
        assertEquals(
            com.example.crypto.PinEvaluation.PIN_MATCHED,
            guard.evaluatePinContinuity("www.startpage.com", "sha256/leaf1", "sha256/issuerA"),
        )
        assertEquals(
            com.example.crypto.PinEvaluation.LEAF_ROTATED_SAME_ISSUER,
            guard.evaluatePinContinuity("www.startpage.com", "sha256/leaf2", "sha256/issuerA"),
        )
        assertEquals(
            com.example.crypto.PinEvaluation.MITM_PIN_MISMATCH,
            guard.evaluatePinContinuity("www.startpage.com", "sha256/rogueLeaf", "sha256/rogueIssuer"),
        )
        assertEquals(1, guard.getMitmBlockedCount())

        assertTrue(guard.isStrongCipherAndProtocol("TLSv1.3", "TLS_AES_256_GCM_SHA384"))
        assertFalse(guard.isStrongCipherAndProtocol("TLSv1.0", "TLS_RSA_WITH_AES_128_CBC_SHA"))
        assertFalse(guard.isStrongCipherAndProtocol("TLSv1.2", "TLS_RSA_WITH_RC4_128_MD5"))

        assertTrue(guard.isPrivateOrLoopbackIp("127.0.0.1"))
        assertTrue(guard.isPrivateOrLoopbackIp("192.168.1.55"))
        assertFalse(guard.isPrivateOrLoopbackIp("1.1.1.1"))

        guard.wipeAllState()
        assertEquals(0, guard.getMitmBlockedCount())
    }

    @Test
    fun `anonymity screen guard enforces pin hashing and owner lock seal`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val screenGuard = com.example.security.AnonymityScreenGuard(context)

        val pinHash = screenGuard.hashGuardPin("8420")
        assertTrue(screenGuard.verifyGuardPin("8420", pinHash))
        assertFalse(screenGuard.verifyGuardPin("0000", pinHash))

        screenGuard.lockGuardPage("Anonymity Capture Guard")
        assertTrue(screenGuard.status.value.isPageGuardLocked)
        assertEquals("Anonymity Capture Guard", screenGuard.status.value.lockReason)

        assertTrue(screenGuard.unlockGuardPageIfSafe())
        assertFalse(screenGuard.status.value.isPageGuardLocked)
    }

    @Test
    fun `adblock public-tab hardening script includes webrtc anti-fingerprint gpc popup and csp shields`() {
        val engine = AdBlockEngine()
        val script = engine.buildPrivacyInjectionScript(
            adBlockEnabled = true,
            darkModeWebEnabled = true,
            httpsOnlyEnabled = true,
            strictAnonymity = false,
            webRtcShieldEnabled = true,
            antiFingerprintEnabled = true,
            popupBlockEnabled = true,
            gpcHeaderEnabled = true,
        )
        assertTrue(script.contains("RTCPeerConnection"))
        assertTrue(script.contains("upgrade-insecure-requests"))
        assertTrue(script.contains("block-all-mixed-content"))
        assertTrue(script.contains("hardwareConcurrency"))
        assertTrue(script.contains("globalPrivacyControl"))
        assertTrue(script.contains("no-referrer"))
        assertTrue(script.contains("toDataURL"))
        assertTrue(script.contains("window.open"))
    }

    @Test
    fun `screen guard stays scoped strictly to private tabs and stays off when private tab inactive`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val screenGuard = com.example.security.AnonymityScreenGuard(context)

        screenGuard.setPrivateTabActive(false)
        assertFalse(screenGuard.isPrivateTabActive())
        assertFalse(screenGuard.status.value.flagSecureActive)

        screenGuard.setPrivateTabActive(true)
        assertTrue(screenGuard.isPrivateTabActive())
    }

    @Test
    fun `keccak256 matches ethereum empty string vector`() {
        val digest = com.example.wallet.CryptoPrimitives.keccak256(ByteArray(0))
        val hex = with(com.example.wallet.CryptoPrimitives) { digest.toHexNoPrefix() }
        assertEquals("c5d2460186f7233c927e7db2dcc703c0e500b653ca82273b7bfad8045d85a470", hex)
    }

    @Test
    fun `full precision balance formatting shows all 18 and 8 decimals including micro units without scientific notation`() {
        val zeroEth = com.example.wallet.CryptoNetwork.ETH_MAINNET.zeroBalanceFormatted()
        assertEquals("0.000000000000000000 ETH", zeroEth)

        val oneWei = java.math.BigInteger.ONE
        val oneWeiFormatted = com.example.wallet.CryptoNetwork.ETH_SEPOLIA.formatFullBalance(oneWei)
        assertEquals("0.000000000000000001 ETH", oneWeiFormatted)
        assertFalse(oneWeiFormatted.substringBefore(" ").contains("E", ignoreCase = true))
        assertTrue(com.example.wallet.CryptoNetwork.ETH_SEPOLIA.formatMicroUnits(oneWei).contains("1 Wei"))

        val oneSat = java.math.BigInteger.ONE
        assertEquals("0.00000001 BTC", com.example.wallet.CryptoNetwork.BTC_MAINNET.formatFullBalance(oneSat))
        assertTrue(com.example.wallet.CryptoNetwork.BTC_MAINNET.formatMicroUnits(oneSat).contains("1 satoshis"))
    }

    @Test
    fun `wallet tiers span common to post quantum hybrid with encrypted backup roundtrip and explorer urls`() {
        val ordered = com.example.wallet.WalletStandard.orderedBySecurity
        assertEquals(com.example.wallet.WalletStandard.BIP44_EVM_12, ordered.first())
        assertEquals(com.example.wallet.WalletStandard.PQ_LAMPORT_DUAL, ordered.last())

        val (summary, secrets) = com.example.wallet.Web3WalletEngine.createNewWallet(
            name = "Quantum Vault",
            standard = com.example.wallet.WalletStandard.PQ_LAMPORT_DUAL,
        )
        assertTrue(summary.evmAddress.startsWith("0x") && summary.evmAddress.length == 42)
        assertTrue(summary.btcMainnetAddress.startsWith("bc1q"))
        assertTrue(summary.pqAnchorFingerprint.startsWith("MLKEM768-"))

        val txPkg = com.example.wallet.Web3WalletEngine.buildAndSignEvmTransaction(
            secrets = secrets,
            fromAddress = summary.evmAddress,
            toAddress = "0x000000000000000000000000000000000000dEaD",
            network = com.example.wallet.CryptoNetwork.ETH_SEPOLIA,
            amountWei = java.math.BigInteger.valueOf(1_000_000_000L),
            nonce = 0L,
            gasPriceWei = java.math.BigInteger.valueOf(15_000_000_000L),
        )
        assertTrue(txPkg.txId.startsWith("0x") && txPkg.txId.length == 66)
        assertEquals(
            "https://sepolia.etherscan.io/tx/${txPkg.txId}",
            com.example.wallet.CryptoNetwork.ETH_SEPOLIA.txExplorerUrl(txPkg.txId),
        )
        assertEquals(
            "https://etherscan.io/tx/${txPkg.txId}",
            com.example.wallet.CryptoNetwork.ETH_MAINNET.txExplorerUrl(txPkg.txId),
        )

        // Real encrypted backup JSON must NOT contain plaintext mnemonic or private key
        val encryptedJson = com.example.wallet.Web3WalletEngine.buildEncryptedBackupFileJson(
            summary = summary,
            secrets = secrets,
            password = "StrongBackupPassword!42",
        )
        assertFalse(encryptedJson.contains(secrets.evmPrivateKeyHex))
        assertFalse(encryptedJson.contains(secrets.mnemonic))

        val wrongPw = com.example.wallet.Web3WalletEngine.decryptAndParseBackupFileJson(encryptedJson, "wrong-pass")
        assertTrue(wrongPw.isFailure)

        val restored = com.example.wallet.Web3WalletEngine.decryptAndParseBackupFileJson(
            encryptedJson,
            "StrongBackupPassword!42",
        ).getOrThrow()
        assertEquals(summary.evmAddress, restored.first.evmAddress)
        assertEquals(secrets.evmPrivateKeyHex, restored.second.evmPrivateKeyHex)
        assertEquals(secrets.mnemonic, restored.second.mnemonic)
    }

    @Test
    fun `share isolation mode shares learned cookies across shared tabs without leaking to isolated or anonymity tabs`() {
        val mgr = com.example.security.CookieContainerManager()
        val tabA = com.example.data.BrowserTab(tabId = "tab_a", containerId = "iso_a", isSharedContainer = true)
        val tabB = com.example.data.BrowserTab(tabId = "tab_b", containerId = "iso_b", isSharedContainer = true)
        val anonTab = com.example.data.BrowserTab(tabId = "anon_1", containerId = "anon_1", isAnonymityTab = true, isSharedContainer = true)
        val explorerTab = com.example.data.BrowserTab(tabId = "exp_1", containerId = "exp_1", isExplorerTab = true, isSharedContainer = true)

        assertEquals(tabA.effectiveContainerId, tabB.effectiveContainerId)
        assertFalse(anonTab.effectiveContainerId == tabA.effectiveContainerId)
        assertFalse(explorerTab.effectiveContainerId == tabA.effectiveContainerId)

        // Learn cookie in Tab A -> immediately visible in Tab B via shared pool
        mgr.recordOriginCookiesDirect(tabA.effectiveContainerId, "https://example.org/login", listOf("session=abc123"))
        assertEquals(listOf("session=abc123"), mgr.getLearnedCookies(tabB.effectiveContainerId, "https://example.org/profile"))
        assertTrue(mgr.getLearnedCookies(anonTab.effectiveContainerId, "https://example.org/profile").isEmpty())
        assertTrue(mgr.getLearnedCookies(explorerTab.effectiveContainerId, "https://example.org/profile").isEmpty())

        // Closing one shared tab preserves the shared pool for the other shared tab
        mgr.destroyContainer(tabA.effectiveContainerId)
        assertEquals(1, mgr.getSharedPoolOriginCount())

        // Merging an isolated tab into shared pool makes its learned cookies reusable
        mgr.recordOriginCookiesDirect("iso_private", "https://docs.example.net", listOf("theme=dark"))
        mgr.mergeContainerIntoSharedPool("iso_private")
        assertEquals(listOf("theme=dark"), mgr.getLearnedCookies(tabB.effectiveContainerId, "https://docs.example.net"))
        assertEquals(2, mgr.getSharedPoolOriginCount())
    }
}

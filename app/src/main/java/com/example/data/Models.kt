package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class EncryptedBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cipherPayload: String = "",
    val iv: String = "",
    val keyFingerprint: String = "",
    val cipherSuite: String = "PQ-HYBRID-AES256-GCM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class DecryptedBookmark(
    val id: String,
    val title: String,
    val url: String,
    val keyFingerprint: String,
    val createdAtMillis: Long,
)

@Keep
@IgnoreExtraProperties
data class VaultProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val defaultSearchEngine: String = "startpage",
    val adBlockEnabled: Boolean = true,
    val cookieIsolationEnabled: Boolean = true,
    val shareIsolationMode: Boolean = false,
    val httpsOnlyEnabled: Boolean = true,
    val antiMitmGuardEnabled: Boolean = true,
    val dohEnabled: Boolean = true,
    val screenShieldEnabled: Boolean = true,
    val guardPageLockEnabled: Boolean = true,
    val guardPinHash: String? = null,
    val compactMemoryEnabled: Boolean = true,
    val backgroundShieldEnabled: Boolean = true,
    val darkModeWebEnabled: Boolean = true,
    val antiFingerprintEnabled: Boolean = true,
    val webRtcShieldEnabled: Boolean = true,
    val popupBlockEnabled: Boolean = true,
    val gpcHeaderEnabled: Boolean = true,
    val kdfSalt: String? = null,
    val passphraseVerifier: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class BrowserTab(
    val tabId: String,
    val containerId: String,
    val title: String = "Quantum Nexus",
    val url: String = "",
    val isHome: Boolean = true,
    val isAnonymityTab: Boolean = false,
    val isDAppTab: Boolean = false,
    val isExplorerTab: Boolean = false,
    val isSharedContainer: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val blockedAdsInTab: Int = 0,
    val blockedTrackersInTab: Int = 0,
    val isolatedCookieOrigins: Int = 0,
    val isHibernated: Boolean = false,
    val lastActiveMillis: Long = System.currentTimeMillis(),
) {
    val isZeroCookieWalletTab: Boolean
        get() = isDAppTab || isExplorerTab

    val effectiveContainerId: String
        get() = if (isSharedContainer && !isAnonymityTab && !isZeroCookieWalletTab) {
            SHARED_ISOLATION_CONTAINER_ID
        } else {
            containerId
        }

    companion object {
        const val SHARED_ISOLATION_CONTAINER_ID = "shared_pool"
    }
}

data class TlsSessionTelemetry(
    val host: String = "",
    val protocol: String = "TLSv1.3",
    val cipherSuite: String = "TLS_AES_256_GCM_SHA384",
    val spkiPinSha256: String = "",
    val pqHybridSuite: String = "ML-KEM-768 + ECDH-SECP384R1",
    val dohVerified: Boolean = true,
    val dohSummary: String = "DoH Ready",
    val antiMitmActive: Boolean = true,
    val mitmAlertMessage: String? = null,
    val isPostQuantumReady: Boolean = true,
    val inspectedAtMillis: Long = 0L,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

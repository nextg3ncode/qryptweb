package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.MitmThreatEvent
import com.example.crypto.QuantumNetworkGuard
import com.example.crypto.ZeroKnowledgeVault
import com.example.data.BrowserTab
import com.example.data.DecryptedBookmark
import com.example.data.LocalVaultStore
import com.example.data.TlsSessionTelemetry
import com.example.data.VaultProfile
import com.example.data.VaultRepository
import com.example.security.AdBlockEngine
import com.example.security.AnonymityScreenGuard
import com.example.security.ApkZipExporter
import com.example.security.BlockedEvent
import com.example.security.CookieContainerManager
import com.example.security.NukeProtocol
import com.example.security.NukeSummary
import com.example.security.ProjectZipExporter
import com.example.security.ScreenGuardStatus
import com.example.service.QuantumShieldService
import com.example.wallet.BlockchainRpcClient
import com.example.wallet.CommonBroadcastResult
import com.example.wallet.CryptoNetwork
import com.example.wallet.EncryptedWalletStore
import com.example.wallet.OfflineRawTxPackage
import com.example.wallet.TransferLifecyclePhase
import com.example.wallet.WalletSecretsDecrypted
import com.example.wallet.WalletStandard
import com.example.wallet.Web3WalletEngine
import com.example.wallet.Web3WalletSummary
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigInteger
import java.net.URLEncoder
import java.util.UUID

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(createInitialTab()),
    val activeTabId: String = tabs.first().tabId,
    val vaultProfile: VaultProfile = VaultProfile(),
    val totalBlockedAds: Int = 0,
    val totalBlockedTrackers: Int = 0,
    val recentBlockedEvents: List<BlockedEvent> = emptyList(),
    val tlsTelemetry: TlsSessionTelemetry = TlsSessionTelemetry(),
    val mitmBlockedCount: Int = 0,
    val recentMitmThreats: List<MitmThreatEvent> = emptyList(),
    val screenGuardStatus: ScreenGuardStatus = ScreenGuardStatus(),
    val keyFingerprint: String = "",
    val isPassphraseUnlocked: Boolean = false,
    val lastNukeSummary: NukeSummary? = null,
    val statusBanner: String? = null,
    val isBackgroundServiceRunning: Boolean = false,
    val isExportingApkZip: Boolean = false,
    val isExportingProjectZip: Boolean = false,
    // Share Isolation Mode telemetry
    val sharedPoolOriginCount: Int = 0,
    // Web3 Multi-Wallet & Multi-Network state
    val wallets: List<Web3WalletSummary> = emptyList(),
    val activeWalletId: String? = null,
    val activeNetwork: CryptoNetwork = CryptoNetwork.ETH_SEPOLIA,
    val activeWalletBalanceFull: String = CryptoNetwork.ETH_SEPOLIA.zeroBalanceFormatted(),
    val activeWalletBalanceMicro: String = CryptoNetwork.ETH_SEPOLIA.formatMicroUnits(BigInteger.ZERO),
    val activeWalletBalanceEndpoint: String = "ready",
    val isBalanceLoading: Boolean = false,
    val isTransferBusy: Boolean = false,
    val lastOfflineRawTx: OfflineRawTxPackage? = null,
    val lastBroadcastResult: CommonBroadcastResult? = null,
    val revealedWalletSecrets: WalletSecretsDecrypted? = null,
    val pendingExportBackupJson: String? = null,
    val pendingExportBackupFileName: String? = null,
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.tabId == activeTabId } ?: tabs.first()

    val activeWallet: Web3WalletSummary?
        get() = wallets.firstOrNull { it.id == activeWalletId } ?: wallets.firstOrNull()
}

private fun createInitialTab(
    isAnonymity: Boolean = false,
    isDAppTab: Boolean = false,
    isExplorerTab: Boolean = false,
    isSharedContainer: Boolean = false,
): BrowserTab {
    val id = UUID.randomUUID().toString().take(8)
    val prefix = when {
        isAnonymity -> "anon"
        isExplorerTab -> "exp"
        isDAppTab -> "dapp"
        isSharedContainer -> "shr"
        else -> "tab"
    }
    val containerPrefix = when {
        isAnonymity -> "anon"
        isExplorerTab -> "exp"
        isDAppTab -> "dapp"
        else -> "iso"
    }
    val title = when {
        isAnonymity -> "Anonymity Vault"
        isExplorerTab -> "Block Explorer (Isolated)"
        isDAppTab -> "DApp Vault"
        else -> "Quantum Nexus"
    }
    return BrowserTab(
        tabId = "${prefix}_$id",
        containerId = "${containerPrefix}_$id",
        title = title,
        url = "",
        isHome = true,
        isAnonymityTab = isAnonymity,
        isDAppTab = isDAppTab,
        isExplorerTab = isExplorerTab,
        isSharedContainer = isSharedContainer && !isAnonymity && !isExplorerTab && !isDAppTab,
    )
}

class BrowserViewModel(
    private val repository: VaultRepository?,
    private val localVaultStore: LocalVaultStore,
    private val zeroKnowledgeVault: ZeroKnowledgeVault,
    val adBlockEngine: AdBlockEngine,
    val cookieContainerManager: CookieContainerManager,
    val networkGuard: QuantumNetworkGuard,
    val screenGuard: AnonymityScreenGuard,
    private val nukeProtocol: NukeProtocol,
    private val appContext: Context,
    private val currentUserId: String?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tlsTelemetry = TlsSessionTelemetry(
                pqHybridSuite = networkGuard.getActiveHybridSuiteLabel(),
            ),
            screenGuardStatus = screenGuard.status.value,
            keyFingerprint = zeroKnowledgeVault.currentKeyFingerprint(),
            isPassphraseUnlocked = zeroKnowledgeVault.isPassphraseUnlocked(),
            isBackgroundServiceRunning = QuantumShieldService.isRunning.value,
        )
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    @Volatile
    private var suppressAutoLockDuringSystemFlow: Boolean = false

    private val webViewPool = LinkedHashMap<String, WebView>()
    private val tabHistoryUrls = mutableMapOf<String, MutableList<String>>()
    private val encryptedWalletStore = EncryptedWalletStore(appContext, zeroKnowledgeVault)
    private val rpcClient = BlockchainRpcClient()
    private var transferTimerJob: Job? = null

    private val encryptedBookmarksFlow = if (currentUserId != null && repository != null) {
        repository.observeBookmarks()
    } else {
        localVaultStore.observeEncryptedBookmarks()
    }

    val bookmarksState: StateFlow<List<DecryptedBookmark>> = encryptedBookmarksFlow
        .map { encryptedList ->
            encryptedList.mapNotNull { enc ->
                val decrypted = zeroKnowledgeVault.decryptBookmark(
                    cipherPayload = enc.cipherPayload,
                    ivBase64 = enc.iv,
                    cipherSuite = enc.cipherSuite,
                )
                if (decrypted != null) {
                    DecryptedBookmark(
                        id = enc.id,
                        title = decrypted.first,
                        url = decrypted.second,
                        keyFingerprint = enc.keyFingerprint,
                        createdAtMillis = enc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    )
                } else {
                    DecryptedBookmark(
                        id = enc.id,
                        title = "Locked ZK Bookmark",
                        url = "https://www.startpage.com",
                        keyFingerprint = enc.keyFingerprint,
                        createdAtMillis = enc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    )
                }
            }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing encrypted bookmarks", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    init {
        observeProfile()
        observeServiceStatus()
        observeScreenGuard()
        observeWeb3WalletVault()
    }

    private fun observeWeb3WalletVault() {
        viewModelScope.launch {
            combine(
                encryptedWalletStore.observeWallets(),
                encryptedWalletStore.observeActiveWalletId(),
                encryptedWalletStore.observeActiveNetwork(),
            ) { wallets, activeId, network ->
                Triple(wallets, activeId ?: wallets.firstOrNull()?.id, network)
            }.collect { (wallets, activeId, network) ->
                val prevWalletId = _uiState.value.activeWalletId
                val prevNetwork = _uiState.value.activeNetwork
                _uiState.update { state ->
                    val resetZero = prevWalletId != activeId || prevNetwork != network
                    state.copy(
                        wallets = wallets,
                        activeWalletId = activeId,
                        activeNetwork = network,
                        activeWalletBalanceFull = if (resetZero) network.zeroBalanceFormatted() else state.activeWalletBalanceFull,
                        activeWalletBalanceMicro = if (resetZero) network.formatMicroUnits(BigInteger.ZERO) else state.activeWalletBalanceMicro,
                    )
                }
                if (activeId != null && (prevWalletId != activeId || prevNetwork != network)) {
                    refreshActiveWalletBalance()
                }
            }
        }
    }

    private fun observeScreenGuard() {
        viewModelScope.launch {
            screenGuard.status.collect { guardStatus ->
                _uiState.update { it.copy(screenGuardStatus = guardStatus) }
            }
        }
    }

    private fun observeProfile() {
        viewModelScope.launch {
            if (currentUserId != null && repository != null) {
                repository.observeVaultProfile()
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing VaultProfile", firestoreError ?: error)
                    }
                    .collect { profile ->
                        if (profile != null) {
                            _uiState.update { it.copy(vaultProfile = profile) }
                            if (profile.backgroundShieldEnabled) {
                                QuantumShieldService.start(appContext)
                            }
                        } else {
                            val defaultProfile = VaultProfile(userId = currentUserId)
                            repository.saveVaultProfile(defaultProfile)
                            if (defaultProfile.backgroundShieldEnabled) {
                                QuantumShieldService.start(appContext)
                            }
                        }
                    }
            } else {
                localVaultStore.observeProfile().collect { profile ->
                    _uiState.update { it.copy(vaultProfile = profile) }
                    if (profile.backgroundShieldEnabled) {
                        QuantumShieldService.start(appContext)
                    }
                }
            }
        }
    }

    private fun observeServiceStatus() {
        viewModelScope.launch {
            QuantumShieldService.isRunning.collect { running ->
                _uiState.update { it.copy(isBackgroundServiceRunning = running) }
            }
        }
    }

    fun registerWebView(tabId: String, webView: WebView) {
        webViewPool[tabId] = webView
        enforceCompactMemoryPool()
    }

    fun getRegisteredWebView(tabId: String): WebView? = webViewPool[tabId]

    fun onTrimMemory(level: Int) {
        hibernateInactiveTabs(keepOnlyActive = true)
        _uiState.update {
            it.copy(statusBanner = "Memory Shield hibernated background tabs (level $level)")
        }
    }

    fun hibernateInactiveTabs(keepOnlyActive: Boolean) {
        val activeId = _uiState.value.activeTabId
        val maxWarm = if (keepOnlyActive || _uiState.value.vaultProfile.compactMemoryEnabled) 1 else 2
        val keysToEvict = webViewPool.keys.filter { it != activeId }
        val evictCount = (keysToEvict.size - (maxWarm - 1)).coerceAtLeast(0)
        keysToEvict.take(evictCount).forEach { victimId ->
            webViewPool.remove(victimId)?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.onPause()
                    wv.destroy()
                }
            }
            _uiState.update { state ->
                state.copy(
                    tabs = state.tabs.map { tab ->
                        if (tab.tabId == victimId && !tab.isHome) tab.copy(isHibernated = true) else tab
                    }
                )
            }
        }
    }

    private fun enforceCompactMemoryPool() {
        if (_uiState.value.vaultProfile.compactMemoryEnabled) {
            hibernateInactiveTabs(keepOnlyActive = false)
        }
    }

    fun resolveInputToUrl(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return STARTPAGE_HOME_URL

        val httpsOnly = _uiState.value.vaultProfile.httpsOnlyEnabled
        val looksLikeUrl = !trimmed.contains(" ") &&
            (trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.contains("."))

        val resolved = if (looksLikeUrl) {
            when {
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("http://", ignoreCase = true) -> {
                    if (httpsOnly) "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
                    else trimmed
                }
                else -> "https://$trimmed"
            }
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            "$STARTPAGE_SEARCH_PREFIX$encoded"
        }

        return adBlockEngine.stripTrackingParams(resolved)
    }

    fun navigateActiveTab(rawInput: String) {
        val targetUrl = resolveInputToUrl(rawInput)
        val activeTab = _uiState.value.activeTab
        tabHistoryUrls.getOrPut(activeTab.tabId) { mutableListOf() }.add(targetUrl)

        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.tabId == activeTab.tabId) {
                        tab.copy(
                            url = targetUrl,
                            isHome = false,
                            isLoading = true,
                            isHibernated = false,
                            lastActiveMillis = System.currentTimeMillis(),
                        )
                    } else tab
                }
            )
        }

        val headers = if (_uiState.value.vaultProfile.gpcHeaderEnabled) {
            mapOf("DNT" to "1", "Sec-GPC" to "1")
        } else {
            emptyMap()
        }
        webViewPool[activeTab.tabId]?.loadUrl(targetUrl, headers)
        inspectTlsForUrl(targetUrl)
    }

    fun navigateActiveTabHome() {
        val activeId = _uiState.value.activeTabId
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.tabId == activeId) {
                        val homeTitle = when {
                            tab.isAnonymityTab -> "Anonymity Vault"
                            tab.isExplorerTab -> "Block Explorer (Isolated)"
                            tab.isDAppTab -> "DApp Vault"
                            else -> "Quantum Nexus"
                        }
                        tab.copy(
                            title = homeTitle,
                            url = "",
                            isHome = true,
                            isLoading = false,
                            progress = 0,
                        )
                    } else tab
                }
            )
        }
    }

    fun openNewTab(
        initialInput: String? = null,
        isAnonymity: Boolean = false,
        isDAppTab: Boolean = false,
        isExplorerTab: Boolean = false,
        sharedOverride: Boolean? = null,
    ) {
        val state = _uiState.value
        val outgoingTab = state.activeTab
        val useShared = (sharedOverride ?: state.vaultProfile.shareIsolationMode) &&
            !isAnonymity && !isDAppTab && !isExplorerTab
        val newTab = createInitialTab(
            isAnonymity = isAnonymity,
            isDAppTab = isDAppTab,
            isExplorerTab = isExplorerTab,
            isSharedContainer = useShared,
        )
        val zeroCookie = newTab.isZeroCookieWalletTab
        val isolation = state.vaultProfile.cookieIsolationEnabled || isAnonymity || zeroCookie
        cookieContainerManager.activateContainer(
            incomingContainerId = newTab.effectiveContainerId,
            knownUrlsForIncoming = emptyList(),
            outgoingUrls = tabHistoryUrls[outgoingTab.tabId].orEmpty(),
            isolationEnabled = isolation,
            disableCookiesForIncoming = zeroCookie,
        )

        val sharedOrigins = cookieContainerManager.getSharedPoolOriginCount()
        _uiState.update { current ->
            current.copy(
                tabs = current.tabs + newTab.copy(
                    isolatedCookieOrigins = if (newTab.isSharedContainer) sharedOrigins else 0,
                ),
                activeTabId = newTab.tabId,
                sharedPoolOriginCount = sharedOrigins,
                statusBanner = when {
                    isExplorerTab -> "Isolated Block Explorer opened — zero cookies & wallet-safe sandbox"
                    isAnonymity -> "Anonymity Tab active — multi-layer screen protection & RAM-only isolation"
                    useShared -> "Shared Isolation Tab opened — cookies learned here are shared with pool"
                    else -> current.statusBanner
                },
            )
        }
        enforceCompactMemoryPool()

        if (!initialInput.isNullOrBlank()) {
            navigateActiveTab(initialInput)
        }
    }

    fun switchToTab(targetTabId: String) {
        val current = _uiState.value
        if (current.activeTabId == targetTabId) return
        val outgoing = current.activeTab
        val incoming = current.tabs.firstOrNull { it.tabId == targetTabId } ?: return
        val zeroCookie = incoming.isZeroCookieWalletTab

        cookieContainerManager.activateContainer(
            incomingContainerId = incoming.effectiveContainerId,
            knownUrlsForIncoming = tabHistoryUrls[incoming.tabId].orEmpty(),
            outgoingUrls = tabHistoryUrls[outgoing.tabId].orEmpty(),
            isolationEnabled = current.vaultProfile.cookieIsolationEnabled || incoming.isAnonymityTab || zeroCookie,
            disableCookiesForIncoming = zeroCookie,
        )

        val sharedOrigins = cookieContainerManager.getSharedPoolOriginCount()
        _uiState.update { state ->
            state.copy(
                activeTabId = targetTabId,
                sharedPoolOriginCount = sharedOrigins,
                tabs = state.tabs.map { tab ->
                    if (tab.tabId == targetTabId) {
                        tab.copy(
                            isHibernated = false,
                            lastActiveMillis = System.currentTimeMillis(),
                            isolatedCookieOrigins = if (tab.isSharedContainer) sharedOrigins else tab.isolatedCookieOrigins,
                        )
                    } else tab
                },
            )
        }
        if (incoming.url.isNotBlank()) {
            inspectTlsForUrl(incoming.url)
        }
    }

    fun closeTab(tabId: String) {
        val state = _uiState.value
        val victim = state.tabs.firstOrNull { it.tabId == tabId } ?: return

        webViewPool.remove(tabId)?.let { wv ->
            runCatching {
                wv.stopLoading()
                wv.clearHistory()
                wv.clearFormData()
                wv.clearSslPreferences()
                wv.clearCache(true)
                wv.destroy()
            }
        }
        if (victim.isAnonymityTab || victim.isZeroCookieWalletTab) {
            runCatching { WebStorage.getInstance().deleteAllData() }
        }
        // Only destroy per-tab container; preserve shared pool for remaining shared tabs
        if (!victim.isSharedContainer) {
            cookieContainerManager.destroyContainer(victim.containerId)
        }
        tabHistoryUrls.remove(tabId)

        val remaining = state.tabs.filterNot { it.tabId == tabId }
        if (remaining.isEmpty()) {
            val fresh = createInitialTab(isSharedContainer = state.vaultProfile.shareIsolationMode)
            _uiState.update {
                it.copy(
                    tabs = listOf(fresh),
                    activeTabId = fresh.tabId,
                )
            }
        } else {
            val nextActive = if (state.activeTabId == tabId) remaining.last().tabId else state.activeTabId
            _uiState.update {
                it.copy(
                    tabs = remaining,
                    activeTabId = nextActive,
                )
            }
        }
    }

    fun toggleShareIsolationMode(enabled: Boolean) {
        val current = _uiState.value
        if (enabled) {
            // Merge learned cookies from existing public tabs into the shared pool
            current.tabs.filter { !it.isAnonymityTab && !it.isZeroCookieWalletTab }.forEach { t ->
                cookieContainerManager.mergeContainerIntoSharedPool(t.containerId)
            }
        }
        val sharedOrigins = cookieContainerManager.getSharedPoolOriginCount()
        val updatedProfile = current.vaultProfile.copy(shareIsolationMode = enabled)
        _uiState.update { state ->
            state.copy(
                vaultProfile = updatedProfile,
                sharedPoolOriginCount = sharedOrigins,
                tabs = state.tabs.map { tab ->
                    if (!tab.isAnonymityTab && !tab.isZeroCookieWalletTab) {
                        val originCount = if (enabled) {
                            sharedOrigins
                        } else {
                            cookieContainerManager.getOriginCountForContainer(tab.containerId)
                        }
                        tab.copy(isSharedContainer = enabled, isolatedCookieOrigins = originCount)
                    } else tab
                },
                statusBanner = if (enabled) {
                    "Share Isolation Mode ON — learned cookies shared across standard tabs ($sharedOrigins origins)"
                } else {
                    "Share Isolation Mode OFF — strict per-tab isolation restored"
                },
            )
        }
        viewModelScope.launch { persistProfile(updatedProfile) }
    }

    fun toggleTabSharedIsolation(tabId: String) {
        val state = _uiState.value
        val target = state.tabs.firstOrNull { it.tabId == tabId } ?: return
        if (target.isAnonymityTab || target.isZeroCookieWalletTab) {
            _uiState.update { it.copy(statusBanner = "Anonymity & Explorer tabs stay strictly isolated") }
            return
        }
        val nowShared = !target.isSharedContainer
        if (nowShared) {
            cookieContainerManager.mergeContainerIntoSharedPool(target.containerId)
        }
        val sharedOrigins = cookieContainerManager.getSharedPoolOriginCount()
        _uiState.update { current ->
            current.copy(
                sharedPoolOriginCount = sharedOrigins,
                tabs = current.tabs.map { tab ->
                    if (tab.tabId == tabId) {
                        tab.copy(
                            isSharedContainer = nowShared,
                            isolatedCookieOrigins = if (nowShared) {
                                sharedOrigins
                            } else {
                                cookieContainerManager.getOriginCountForContainer(tab.containerId)
                            },
                        )
                    } else tab
                },
                statusBanner = if (nowShared) {
                    "Tab joined Shared Isolation Pool ($sharedOrigins learned origins)"
                } else {
                    "Tab returned to private isolated cookie jar"
                },
            )
        }
    }

    fun updateTabPageState(
        tabId: String,
        url: String? = null,
        title: String? = null,
        isLoading: Boolean? = null,
        progress: Int? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null,
    ) {
        val tab = _uiState.value.tabs.firstOrNull { it.tabId == tabId } ?: return
        val effContainer = tab.effectiveContainerId
        if (!url.isNullOrBlank()) {
            tabHistoryUrls.getOrPut(tabId) { mutableListOf() }.let { list ->
                if (list.lastOrNull() != url) list.add(url)
            }
            if (!tab.isZeroCookieWalletTab) {
                cookieContainerManager.recordCurrentPageCookies(effContainer, url)
            }
        }

        val originCount = if (tab.isZeroCookieWalletTab) {
            0
        } else {
            cookieContainerManager.getOriginCountForContainer(effContainer)
        }
        val sharedOrigins = cookieContainerManager.getSharedPoolOriginCount()
        _uiState.update { state ->
            state.copy(
                totalBlockedAds = adBlockEngine.getTotalBlockedAds(),
                totalBlockedTrackers = adBlockEngine.getTotalBlockedTrackers(),
                recentBlockedEvents = adBlockEngine.getRecentBlockedEvents(),
                sharedPoolOriginCount = sharedOrigins,
                tabs = state.tabs.map { t ->
                    when {
                        t.tabId == tabId -> t.copy(
                            url = url ?: t.url,
                            title = title?.takeIf { it.isNotBlank() } ?: t.title,
                            isLoading = isLoading ?: t.isLoading,
                            progress = progress ?: t.progress,
                            canGoBack = canGoBack ?: t.canGoBack,
                            canGoForward = canGoForward ?: t.canGoForward,
                            isolatedCookieOrigins = originCount,
                        )
                        tab.isSharedContainer && t.isSharedContainer -> t.copy(
                            isolatedCookieOrigins = sharedOrigins,
                        )
                        else -> t
                    }
                },
            )
        }
    }

    fun recordBlockedInTab(tabId: String, isAd: Boolean) {
        _uiState.update { state ->
            state.copy(
                totalBlockedAds = adBlockEngine.getTotalBlockedAds(),
                totalBlockedTrackers = adBlockEngine.getTotalBlockedTrackers(),
                recentBlockedEvents = adBlockEngine.getRecentBlockedEvents(),
                tabs = state.tabs.map { t ->
                    if (t.tabId == tabId) {
                        if (isAd) t.copy(blockedAdsInTab = t.blockedAdsInTab + 1)
                        else t.copy(blockedTrackersInTab = t.blockedTrackersInTab + 1)
                    } else t
                },
            )
        }
    }

    fun recoverCrashedWebView(tabId: String) {
        webViewPool.remove(tabId)?.let { runCatching { it.destroy() } }
        _uiState.update { state ->
            state.copy(
                statusBanner = "Renderer isolated & recovered cleanly for active tab",
                tabs = state.tabs.map { tab ->
                    if (tab.tabId == tabId) tab.copy(isLoading = false) else tab
                },
            )
        }
    }

    fun goBack() {
        val tab = _uiState.value.activeTab
        val wv = webViewPool[tab.tabId]
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else if (!tab.isHome) {
            navigateActiveTabHome()
        }
    }

    fun goForward() {
        val wv = webViewPool[_uiState.value.activeTabId]
        if (wv != null && wv.canGoForward()) {
            wv.goForward()
        }
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab
        val wv = webViewPool[tab.tabId] ?: return
        if (tab.isLoading) wv.stopLoading() else wv.reload()
    }

    fun saveEncryptedBookmark(title: String, url: String) {
        if (url.isBlank()) return
        val envelope = zeroKnowledgeVault.encryptBookmark(title.ifBlank { url }, url)
        viewModelScope.launch {
            val savedOk = if (currentUserId != null && repository != null) {
                repository.addEncryptedBookmark(
                    cipherPayload = envelope.cipherPayload,
                    iv = envelope.iv,
                    keyFingerprint = envelope.keyFingerprint,
                    cipherSuite = envelope.cipherSuite,
                ).isSuccess
            } else {
                localVaultStore.addEncryptedBookmark(
                    cipherPayload = envelope.cipherPayload,
                    iv = envelope.iv,
                    keyFingerprint = envelope.keyFingerprint,
                    cipherSuite = envelope.cipherSuite,
                )
                true
            }
            _uiState.update {
                it.copy(
                    statusBanner = if (savedOk) {
                        "Encrypted & saved (${envelope.cipherSuite})"
                    } else {
                        "Encrypted bookmark sync failed — check connection"
                    }
                )
            }
        }
    }

    fun deleteEncryptedBookmark(bookmarkId: String) {
        viewModelScope.launch {
            if (currentUserId != null && repository != null) {
                repository.deleteBookmark(bookmarkId)
            } else {
                localVaultStore.deleteBookmark(bookmarkId)
            }
        }
    }

    fun configureZeroKnowledgePassphrase(passphrase: String) {
        if (passphrase.length < 6) {
            _uiState.update { it.copy(statusBanner = "Passphrase must be at least 6 characters") }
            return
        }
        val currentProfile = _uiState.value.vaultProfile
        val salt = currentProfile.kdfSalt ?: zeroKnowledgeVault.generateSaltBase64()
        val verifier = zeroKnowledgeVault.derivePassphraseVerifier(passphrase, salt)
        val ok = zeroKnowledgeVault.unlockWithPassphrase(passphrase, salt, verifier)
        if (ok) {
            val updated = currentProfile.copy(kdfSalt = salt, passphraseVerifier = verifier)
            _uiState.update {
                it.copy(
                    vaultProfile = updated,
                    keyFingerprint = zeroKnowledgeVault.currentKeyFingerprint(),
                    isPassphraseUnlocked = true,
                    statusBanner = "Zero-Knowledge PBKDF2-SHA512 vault key unlocked",
                )
            }
            viewModelScope.launch { persistProfile(updated) }
        }
    }

    fun unlockZeroKnowledgePassphrase(passphrase: String) {
        val currentProfile = _uiState.value.vaultProfile
        val salt = currentProfile.kdfSalt
        if (salt.isNullOrBlank()) {
            configureZeroKnowledgePassphrase(passphrase)
            return
        }
        val ok = zeroKnowledgeVault.unlockWithPassphrase(
            passphrase = passphrase,
            saltBase64 = salt,
            expectedVerifier = currentProfile.passphraseVerifier,
        )
        _uiState.update {
            it.copy(
                keyFingerprint = zeroKnowledgeVault.currentKeyFingerprint(),
                isPassphraseUnlocked = ok,
                statusBanner = if (ok) "ZK Vault unlocked" else "Invalid Zero-Knowledge passphrase",
            )
        }
    }

    fun updateProfileToggle(transform: (VaultProfile) -> VaultProfile) {
        val updated = transform(_uiState.value.vaultProfile)
        _uiState.update { it.copy(vaultProfile = updated) }

        if (updated.backgroundShieldEnabled) {
            QuantumShieldService.start(appContext)
        } else {
            QuantumShieldService.stop(appContext)
        }

        viewModelScope.launch { persistProfile(updated) }
    }

    private suspend fun persistProfile(profile: VaultProfile) {
        if (currentUserId != null && repository != null) {
            repository.saveVaultProfile(profile)
        } else {
            localVaultStore.saveProfile(profile)
        }
    }

    fun executeNuke() {
        transferTimerJob?.cancel()
        transferTimerJob = null
        val currentTabs = _uiState.value.tabs
        val views = webViewPool.values.toList()
        webViewPool.clear()
        tabHistoryUrls.clear()

        viewModelScope.launch {
            val summary = nukeProtocol.execute(
                activeWebViews = views,
                tabCount = currentTabs.size,
            )
            val freshTab = createInitialTab(isSharedContainer = false)
            _uiState.update {
                it.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.tabId,
                    sharedPoolOriginCount = 0,
                    totalBlockedAds = 0,
                    totalBlockedTrackers = 0,
                    recentBlockedEvents = emptyList(),
                    mitmBlockedCount = 0,
                    recentMitmThreats = emptyList(),
                    tlsTelemetry = TlsSessionTelemetry(
                        pqHybridSuite = networkGuard.getActiveHybridSuiteLabel(),
                    ),
                    lastOfflineRawTx = null,
                    lastBroadcastResult = null,
                    revealedWalletSecrets = null,
                    pendingExportBackupJson = null,
                    pendingExportBackupFileName = null,
                    keyFingerprint = zeroKnowledgeVault.currentKeyFingerprint(),
                    isPassphraseUnlocked = zeroKnowledgeVault.isPassphraseUnlocked(),
                    lastNukeSummary = summary,
                    statusBanner = "NUKE COMPLETE: ${summary.tabsPurged} tabs, cookies & logs wiped",
                )
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun recordMitmSslBlocked(host: String, error: android.net.http.SslError?) {
        val alert = networkGuard.recordWebViewSslError(host, error)
        _uiState.update { state ->
            state.copy(
                mitmBlockedCount = networkGuard.getMitmBlockedCount(),
                recentMitmThreats = networkGuard.getRecentMitmThreats(),
                tlsTelemetry = state.tlsTelemetry.copy(
                    host = host.ifBlank { state.tlsTelemetry.host },
                    protocol = "BLOCKED",
                    cipherSuite = "MITM-ABORTED",
                    mitmAlertMessage = alert,
                    isPostQuantumReady = false,
                ),
                statusBanner = alert,
            )
        }
    }

    fun recordMitmDowngradeBlocked(host: String) {
        val alert = networkGuard.recordDowngradeBlocked(host)
        _uiState.update { state ->
            state.copy(
                mitmBlockedCount = networkGuard.getMitmBlockedCount(),
                recentMitmThreats = networkGuard.getRecentMitmThreats(),
                statusBanner = alert,
            )
        }
    }

    fun exportApkAsZip(destinationUri: Uri) {
        if (_uiState.value.isExportingApkZip) return
        _uiState.update { it.copy(isExportingApkZip = true) }
        viewModelScope.launch {
            val result = ApkZipExporter.exportToZipUri(appContext, destinationUri)
            _uiState.update { state ->
                val banner = result.fold(
                    onSuccess = { info ->
                        val sizeMb = String.format("%.2f", info.totalApkBytes / (1024.0 * 1024.0))
                        "APK .zip saved ($sizeMb MB) • SHA256 ${info.baseApkSha256.take(12)}"
                    },
                    onFailure = { err ->
                        "APK .zip export failed: ${err.localizedMessage ?: "unknown error"}"
                    },
                )
                state.copy(isExportingApkZip = false, statusBanner = banner)
            }
        }
    }

    fun exportProjectAsZip(destinationUri: Uri) {
        if (_uiState.value.isExportingProjectZip) return
        _uiState.update { it.copy(isExportingProjectZip = true) }
        viewModelScope.launch {
            val result = ProjectZipExporter.exportToZipUri(appContext, destinationUri)
            _uiState.update { state ->
                val banner = result.fold(
                    onSuccess = { info ->
                        val sizeKb = (info.totalBytes / 1024.0).coerceAtLeast(1.0)
                        "Kotlin Project .zip saved (${sizeKb.toInt()} KB, ${info.kotlinFileCount} .kt files) • SHA256 ${info.sha256.take(12)}"
                    },
                    onFailure = { err ->
                        "Project .zip export failed: ${err.localizedMessage ?: "unknown error"}"
                    },
                )
                state.copy(isExportingProjectZip = false, statusBanner = banner)
            }
        }
    }

    fun setSystemFlowSuppression(active: Boolean) {
        suppressAutoLockDuringSystemFlow = active
    }

    fun onAppEnteredBackground() {
        if (suppressAutoLockDuringSystemFlow) return
        val state = _uiState.value
        // Screen shield & Guard Page Lock apply ONLY when an Anonymity/Private tab is active
        if (state.activeTab.isAnonymityTab && state.vaultProfile.guardPageLockEnabled) {
            screenGuard.lockGuardPage("Private Tab Background Guard Lock — unseal as owner")
        }
    }

    fun lockGuardPageNow() {
        if (!_uiState.value.activeTab.isAnonymityTab) {
            _uiState.update { it.copy(statusBanner = "Screen Shield & Guard Lock are scoped strictly to Private / Anonymity Tabs") }
            return
        }
        screenGuard.lockGuardPage("Guard Page Lock sealed by user — external viewers locked")
    }

    fun configureGuardPin(rawPin: String) {
        val cleaned = rawPin.trim()
        if (cleaned.length < 4) {
            _uiState.update { it.copy(statusBanner = "Guard PIN must be at least 4 digits") }
            return
        }
        val hash = screenGuard.hashGuardPin(cleaned)
        updateProfileToggle { it.copy(guardPinHash = hash, guardPageLockEnabled = true) }
        _uiState.update { it.copy(statusBanner = "Owner Guard Page Lock PIN saved") }
    }

    fun unlockGuardWithPin(rawPin: String): Boolean {
        val expected = _uiState.value.vaultProfile.guardPinHash
        return if (screenGuard.verifyGuardPin(rawPin, expected)) {
            screenGuard.unlockGuardPageIfSafe()
        } else {
            false
        }
    }

    fun unlockGuardAsVerifiedOwner(): Boolean {
        return screenGuard.unlockGuardPageIfSafe()
    }

    private fun inspectTlsForUrl(url: String) {
        val profile = _uiState.value.vaultProfile
        viewModelScope.launch {
            val telemetry = networkGuard.inspectAndVerifyConnection(
                urlString = url,
                antiMitmEnabled = profile.antiMitmGuardEnabled,
                dohEnabled = profile.dohEnabled,
            )
            _uiState.update { state ->
                state.copy(
                    tlsTelemetry = telemetry,
                    mitmBlockedCount = networkGuard.getMitmBlockedCount(),
                    recentMitmThreats = networkGuard.getRecentMitmThreats(),
                    statusBanner = telemetry.mitmAlertMessage ?: state.statusBanner,
                )
            }
        }
    }

    // ---- Web3 Multi-Wallet, Transfer, Explorer & Encrypted Backup Operations ----

    fun selectCryptoNetwork(network: CryptoNetwork) {
        viewModelScope.launch {
            encryptedWalletStore.setActiveNetwork(network)
            _uiState.update {
                it.copy(
                    activeNetwork = network,
                    activeWalletBalanceFull = network.zeroBalanceFormatted(),
                    activeWalletBalanceMicro = network.formatMicroUnits(BigInteger.ZERO),
                    statusBanner = "Switched wallet network to ${network.displayName}",
                )
            }
            refreshActiveWalletBalance()
        }
    }

    fun selectActiveWallet(walletId: String) {
        viewModelScope.launch {
            encryptedWalletStore.setActiveWallet(walletId)
            refreshActiveWalletBalance()
        }
    }

    fun createWeb3Wallet(name: String, standard: WalletStandard) {
        viewModelScope.launch {
            val pair = withContext(Dispatchers.Default) {
                Web3WalletEngine.createNewWallet(name, standard)
            }
            encryptedWalletStore.saveWallet(pair.first, pair.second)
            _uiState.update {
                it.copy(
                    revealedWalletSecrets = pair.second,
                    statusBanner = "Created ${standard.shortCode} wallet (${standard.tier.badge})",
                )
            }
            refreshActiveWalletBalance()
        }
    }

    fun importWeb3WalletMnemonic(name: String, mnemonic: String, standard: WalletStandard) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching { Web3WalletEngine.importFromMnemonic(name, mnemonic, standard) }
            }
            result.fold(
                onSuccess = { (summary, secrets) ->
                    encryptedWalletStore.saveWallet(summary, secrets)
                    _uiState.update { it.copy(statusBanner = "Imported ${summary.name} (${standard.shortCode})") }
                    refreshActiveWalletBalance()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusBanner = "Mnemonic import failed: ${err.localizedMessage}") }
                },
            )
        }
    }

    fun importWeb3WalletPrivateKey(name: String, rawKey: String, standard: WalletStandard) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching { Web3WalletEngine.importFromPrivateKeyHex(name, rawKey, standard) }
            }
            result.fold(
                onSuccess = { (summary, secrets) ->
                    encryptedWalletStore.saveWallet(summary, secrets)
                    _uiState.update { it.copy(statusBanner = "Imported private key into ${summary.name}") }
                    refreshActiveWalletBalance()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusBanner = "Key import failed: ${err.localizedMessage}") }
                },
            )
        }
    }

    fun importEncryptedWalletBackupFromUri(uri: Uri, password: String) {
        viewModelScope.launch {
            val rawJson = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read selected file")
                }
            }
            val fileContent = rawJson.getOrElse { err ->
                _uiState.update { it.copy(statusBanner = "File read error: ${err.localizedMessage}") }
                return@launch
            }
            val decrypted = withContext(Dispatchers.Default) {
                Web3WalletEngine.decryptAndParseBackupFileJson(fileContent, password)
            }
            decrypted.fold(
                onSuccess = { (summary, secrets) ->
                    encryptedWalletStore.saveWallet(summary, secrets)
                    _uiState.update {
                        it.copy(statusBanner = "Restored encrypted wallet backup: ${summary.name} (${summary.standard.shortCode})")
                    }
                    refreshActiveWalletBalance()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(statusBanner = "Decrypt failed — wrong password or invalid backup (${err.localizedMessage})")
                    }
                },
            )
        }
    }

    fun deleteWeb3Wallet(walletId: String) {
        viewModelScope.launch {
            encryptedWalletStore.deleteWallet(walletId)
            _uiState.update { it.copy(revealedWalletSecrets = null, statusBanner = "Wallet removed from encrypted vault") }
        }
    }

    fun refreshActiveWalletBalance() {
        val wallet = _uiState.value.activeWallet ?: return
        val network = _uiState.value.activeNetwork
        viewModelScope.launch {
            _uiState.update { it.copy(isBalanceLoading = true) }
            val snapshot = rpcClient.fetchBalance(wallet, network)
            _uiState.update {
                it.copy(
                    isBalanceLoading = false,
                    activeWalletBalanceFull = snapshot.fullFormatted,
                    activeWalletBalanceMicro = snapshot.microUnitsFormatted,
                    activeWalletBalanceEndpoint = snapshot.endpointHost,
                )
            }
        }
    }

    fun revealActiveWalletSecrets() {
        val wallet = _uiState.value.activeWallet ?: return
        viewModelScope.launch {
            val secrets = encryptedWalletStore.loadSecrets(wallet.id)
            if (secrets != null) {
                _uiState.update { it.copy(revealedWalletSecrets = secrets) }
            } else {
                _uiState.update { it.copy(statusBanner = "Could not decrypt wallet keys — check ZK passphrase") }
            }
        }
    }

    fun dismissRevealedWalletSecrets() {
        _uiState.update { it.copy(revealedWalletSecrets = null) }
    }

    fun prepareEncryptedWalletBackupExport(password: String) {
        val wallet = _uiState.value.activeWallet ?: return
        if (password.length < 6) {
            _uiState.update { it.copy(statusBanner = "Backup password must be at least 6 characters") }
            return
        }
        viewModelScope.launch {
            val secrets = encryptedWalletStore.loadSecrets(wallet.id) ?: return@launch
            val json = withContext(Dispatchers.Default) {
                Web3WalletEngine.buildEncryptedBackupFileJson(wallet, secrets, password)
            }
            val safeName = wallet.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "wallet" }
            _uiState.update {
                it.copy(
                    pendingExportBackupJson = json,
                    pendingExportBackupFileName = "qryptweb_${safeName}_encrypted_backup.json",
                )
            }
        }
    }

    fun writePendingBackupToUri(destinationUri: Uri) {
        val json = _uiState.value.pendingExportBackupJson ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(destinationUri)?.bufferedWriter()?.use {
                        it.write(json)
                    } ?: error("Cannot open destination")
                }
            }
            _uiState.update {
                it.copy(
                    pendingExportBackupJson = null,
                    pendingExportBackupFileName = null,
                    statusBanner = res.fold(
                        onSuccess = { "AES-256-GCM encrypted wallet backup exported" },
                        onFailure = { err -> "Backup export failed: ${err.localizedMessage}" },
                    ),
                )
            }
        }
    }

    fun clearPendingBackupExport() {
        _uiState.update { it.copy(pendingExportBackupJson = null, pendingExportBackupFileName = null) }
    }

    fun executeTransfer(
        toAddress: String,
        amountText: String,
        timerSeconds: Int = 0,
    ) {
        val wallet = _uiState.value.activeWallet ?: return
        val network = _uiState.value.activeNetwork
        val atomicAmount = CryptoNetwork.parseAmountToAtomicUnits(amountText, network)
        if (atomicAmount == null || atomicAmount <= BigInteger.ZERO) {
            _uiState.update { it.copy(statusBanner = "Enter a valid positive amount (up to ${network.decimals} decimals)") }
            return
        }
        viewModelScope.launch {
            transferTimerJob?.cancel()
            _uiState.update { it.copy(isTransferBusy = true, lastBroadcastResult = null) }
            try {
                val secrets = encryptedWalletStore.loadSecrets(wallet.id)
                    ?: error("Failed to unlock wallet signing key")
                val fromAddr = wallet.addressFor(network)
                val txPkg = if (network.isEvm) {
                    val fee = rpcClient.fetchEvmFeeQuoteAndNonce(fromAddr, network)
                    withContext(Dispatchers.Default) {
                        Web3WalletEngine.buildAndSignEvmTransaction(
                            secrets = secrets,
                            fromAddress = fromAddr,
                            toAddress = toAddress,
                            network = network,
                            amountWei = atomicAmount,
                            nonce = fee.nonce,
                            gasPriceWei = fee.gasPriceWei,
                            timerSeconds = timerSeconds,
                        )
                    }
                } else {
                    withContext(Dispatchers.Default) {
                        Web3WalletEngine.buildBitcoinRawTransactionPackage(
                            secrets = secrets,
                            fromAddress = fromAddr,
                            toAddress = toAddress,
                            network = network,
                            amountSats = atomicAmount,
                            timerSeconds = timerSeconds,
                        )
                    }
                }

                // Broadcast automatically via public nodes
                val broadcast = rpcClient.broadcastCommonTransaction(
                    signedRawHex = txPkg.signedRawTxHex,
                    expectedTxId = txPkg.txId,
                    network = network,
                )

                if (broadcast.accepted && timerSeconds > 0) {
                    val scheduled = txPkg.copy(
                        txId = broadcast.txId,
                        phase = TransferLifecyclePhase.TXID_CREATED_SCHEDULED,
                        timerTotalSeconds = timerSeconds,
                        timerRemainingSeconds = timerSeconds,
                        statusNote = "Broadcast accepted by ${broadcast.endpointHost} — timer active",
                    )
                    _uiState.update {
                        it.copy(
                            isTransferBusy = false,
                            lastOfflineRawTx = scheduled,
                            lastBroadcastResult = broadcast,
                            statusBanner = "TXID created: ${broadcast.txId.take(16)}… (${timerSeconds}s timer)",
                        )
                    }
                    startTransferCountdownTimer(timerSeconds)
                } else if (broadcast.accepted) {
                    val concluded = txPkg.copy(
                        txId = broadcast.txId,
                        phase = TransferLifecyclePhase.CONCLUDED,
                        timerRemainingSeconds = 0,
                        statusNote = broadcast.message,
                    )
                    _uiState.update {
                        it.copy(
                            isTransferBusy = false,
                            lastOfflineRawTx = concluded,
                            lastBroadcastResult = broadcast,
                            statusBanner = "TXID broadcast: ${broadcast.txId.take(16)}…",
                        )
                    }
                    refreshActiveWalletBalance()
                } else {
                    val failed = txPkg.copy(
                        phase = TransferLifecyclePhase.FAILED,
                        timerRemainingSeconds = 0,
                        statusNote = broadcast.message,
                    )
                    _uiState.update {
                        it.copy(
                            isTransferBusy = false,
                            lastOfflineRawTx = failed,
                            lastBroadcastResult = broadcast,
                            statusBanner = broadcast.message,
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isTransferBusy = false,
                        statusBanner = "Transfer error: ${e.localizedMessage ?: "invalid input"}",
                    )
                }
            }
        }
    }

    private fun startTransferCountdownTimer(totalSeconds: Int) {
        transferTimerJob?.cancel()
        transferTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                val currentTx = _uiState.value.lastOfflineRawTx ?: return@launch
                if (currentTx.phase != TransferLifecyclePhase.TXID_CREATED_SCHEDULED) return@launch
                _uiState.update {
                    it.copy(lastOfflineRawTx = currentTx.copy(timerRemainingSeconds = remaining))
                }
            }
            concludeActiveTransferNow()
        }
    }

    fun concludeActiveTransferNow() {
        transferTimerJob?.cancel()
        transferTimerJob = null
        val tx = _uiState.value.lastOfflineRawTx ?: return
        _uiState.update {
            it.copy(
                lastOfflineRawTx = tx.copy(
                    phase = TransferLifecyclePhase.CONCLUDED,
                    timerRemainingSeconds = 0,
                    statusNote = "Concluded • Ready to inspect in isolated explorer tab",
                ),
                statusBanner = "Transaction concluded • TXID ${tx.txId.take(16)}…",
            )
        }
        refreshActiveWalletBalance()
    }

    fun cancelActiveTransferTimer() {
        transferTimerJob?.cancel()
        transferTimerJob = null
        val tx = _uiState.value.lastOfflineRawTx ?: return
        _uiState.update {
            it.copy(
                lastOfflineRawTx = tx.copy(
                    phase = TransferLifecyclePhase.CANCELLED,
                    timerRemainingSeconds = 0,
                    statusNote = "Countdown cancelled by user (note: already broadcast TXID may remain on mempool)",
                ),
                statusBanner = "Transfer timer cancelled",
            )
        }
    }

    fun openExplorerForTxId(txId: String, network: CryptoNetwork = _uiState.value.activeNetwork) {
        if (txId.isBlank()) return
        val explorerUrl = network.txExplorerUrl(txId)
        openNewTab(
            initialInput = explorerUrl,
            isAnonymity = false,
            isDAppTab = false,
            isExplorerTab = true,
            sharedOverride = false,
        )
    }

    fun openExplorerForAddress(address: String, network: CryptoNetwork = _uiState.value.activeNetwork) {
        if (address.isBlank()) return
        val explorerUrl = network.addressExplorerUrl(address)
        openNewTab(
            initialInput = explorerUrl,
            isAnonymity = false,
            isDAppTab = false,
            isExplorerTab = true,
            sharedOverride = false,
        )
    }

    override fun onCleared() {
        super.onCleared()
        transferTimerJob?.cancel()
        webViewPool.values.forEach { runCatching { it.destroy() } }
        webViewPool.clear()
    }

    companion object {
        private const val TAG = "BrowserVM"
        const val STARTPAGE_HOME_URL = "https://www.startpage.com"
        const val STARTPAGE_SEARCH_PREFIX = "https://www.startpage.com/sp/search?query="
    }
}

package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import android.net.Uri
import com.example.ui.components.GuardPageLockOverlay
import com.example.ui.components.ImportEncryptedBackupPasswordDialog
import com.example.ui.components.NukeConfirmDialog
import com.example.ui.components.QuantumBottomBar
import com.example.ui.components.QuantumHomeDashboard
import com.example.ui.components.QuantumShieldSheet
import com.example.ui.components.QuantumTopBar
import com.example.ui.components.TabsModalSheet
import com.example.ui.components.WalletSecretsBackupDialog
import com.example.ui.components.Web3WalletSheet
import com.example.ui.components.WebViewport
import com.example.ui.theme.DeepCrimsonContainer
import com.example.ui.theme.DeepEmeraldContainer
import com.example.ui.theme.NukeCrimson
import com.example.ui.theme.QuantumEmerald
import com.example.ui.theme.VoidObsidian
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarksState.collectAsStateWithLifecycle()

    var showTabsSheet by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var showWalletSheet by remember { mutableStateOf(false) }
    var showNukeConfirm by remember { mutableStateOf(false) }
    var pendingImportBackupUri by remember { mutableStateOf<Uri?>(null) }

    val exportApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        viewModel.setSystemFlowSuppression(false)
        if (uri != null) {
            viewModel.exportApkAsZip(uri)
        }
    }

    val launchApkZipExport = {
        viewModel.setSystemFlowSuppression(true)
        exportApkLauncher.launch("QryptWeb-browser-apk.zip")
    }

    val exportProjectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        viewModel.setSystemFlowSuppression(false)
        if (uri != null) {
            viewModel.exportProjectAsZip(uri)
        }
    }

    val launchProjectZipExport = {
        viewModel.setSystemFlowSuppression(true)
        exportProjectLauncher.launch("QryptWeb-kotlin-project.zip")
    }

    val exportWalletBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        viewModel.setSystemFlowSuppression(false)
        if (uri != null) {
            viewModel.writePendingBackupToUri(uri)
        } else {
            viewModel.clearPendingBackupExport()
        }
    }

    LaunchedEffect(uiState.pendingExportBackupJson, uiState.pendingExportBackupFileName) {
        val fileName = uiState.pendingExportBackupFileName
        if (uiState.pendingExportBackupJson != null && fileName != null) {
            viewModel.setSystemFlowSuppression(true)
            exportWalletBackupLauncher.launch(fileName)
        }
    }

    val importWalletBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        viewModel.setSystemFlowSuppression(false)
        if (uri != null) {
            pendingImportBackupUri = uri
        }
    }

    LaunchedEffect(uiState.statusBanner) {
        if (uiState.statusBanner != null) {
            delay(4000)
            viewModel.dismissBanner()
        }
    }

    BackHandler(
        enabled = !uiState.screenGuardStatus.isPageGuardLocked &&
            (showTabsSheet || showShieldSheet || showWalletSheet || showNukeConfirm ||
                uiState.activeTab.canGoBack || !uiState.activeTab.isHome),
    ) {
        when {
            showNukeConfirm -> showNukeConfirm = false
            showWalletSheet -> showWalletSheet = false
            showShieldSheet -> showShieldSheet = false
            showTabsSheet -> showTabsSheet = false
            uiState.activeTab.canGoBack || !uiState.activeTab.isHome -> viewModel.goBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            QuantumTopBar(
                activeTab = uiState.activeTab,
                totalBlockedCount = uiState.totalBlockedAds + uiState.totalBlockedTrackers,
                hasMitmAlert = uiState.tlsTelemetry.mitmAlertMessage != null,
                screenLayersCount = uiState.screenGuardStatus.activeLayerCount,
                onNavigate = { query -> viewModel.navigateActiveTab(query) },
                onReloadOrStop = { viewModel.reloadOrStop() },
                onBookmarkClick = {
                    val active = uiState.activeTab
                    viewModel.saveEncryptedBookmark(active.title, active.url)
                },
                onOpenShield = { showShieldSheet = true },
                onOpenWalletClick = { showWalletSheet = true },
                onLockGuardClick = { viewModel.lockGuardPageNow() },
                onNukeClick = { showNukeConfirm = true },
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val activeTab = uiState.activeTab
                if (activeTab.isHome) {
                    QuantumHomeDashboard(
                        uiState = uiState,
                        bookmarks = bookmarks,
                        onSearchOrNavigate = { query -> viewModel.navigateActiveTab(query) },
                        onDeleteBookmark = { id -> viewModel.deleteEncryptedBookmark(id) },
                        onOpenShield = { showShieldSheet = true },
                        onOpenAnonymityTab = { viewModel.openNewTab(isAnonymity = true) },
                        onOpenWeb3Wallet = { showWalletSheet = true },
                        onLockGuardNow = { viewModel.lockGuardPageNow() },
                        onExportApkZip = launchApkZipExport,
                        onExportProjectZip = launchProjectZipExport,
                    )
                } else {
                    WebViewport(
                        tab = activeTab,
                        profile = uiState.vaultProfile,
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.statusBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp),
                ) {
                    val bannerText = uiState.statusBanner.orEmpty()
                    val isMitmBanner = bannerText.startsWith("MITM", ignoreCase = true)
                    val bannerBg = if (isMitmBanner) DeepCrimsonContainer else DeepEmeraldContainer
                    val bannerAccent = if (isMitmBanner) NukeCrimson else QuantumEmerald
                    Surface(
                        color = bannerBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(1.dp, bannerAccent, RoundedCornerShape(12.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = bannerAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.labelMedium,
                                color = bannerAccent,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            IconButton(onClick = { viewModel.dismissBanner() }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss notification",
                                    tint = bannerAccent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            QuantumBottomBar(
                activeTab = uiState.activeTab,
                tabCount = uiState.tabs.size,
                onBack = { viewModel.goBack() },
                onForward = { viewModel.goForward() },
                onHome = { viewModel.navigateActiveTabHome() },
                onOpenTabs = { showTabsSheet = true },
                onOpenWallet = { showWalletSheet = true },
                onOpenShield = { showShieldSheet = true },
            )
        }

        if (showTabsSheet) {
            TabsModalSheet(
                tabs = uiState.tabs,
                activeTabId = uiState.activeTabId,
                onDismiss = { showTabsSheet = false },
                onSelectTab = { viewModel.switchToTab(it) },
                onCloseTab = { viewModel.closeTab(it) },
                onNewTab = { viewModel.openNewTab(isAnonymity = false) },
                onNewAnonymityTab = { viewModel.openNewTab(isAnonymity = true) },
                onToggleTabShared = { viewModel.toggleTabSharedIsolation(it) },
            )
        }

        if (showWalletSheet) {
            Web3WalletSheet(
                uiState = uiState,
                onDismiss = { showWalletSheet = false },
                onSelectNetwork = { viewModel.selectCryptoNetwork(it) },
                onSelectWallet = { viewModel.selectActiveWallet(it) },
                onRefreshBalance = { viewModel.refreshActiveWalletBalance() },
                onCreateWallet = { name, std -> viewModel.createWeb3Wallet(name, std) },
                onImportMnemonic = { name, phrase, std -> viewModel.importWeb3WalletMnemonic(name, phrase, std) },
                onImportPrivateKey = { name, key, std -> viewModel.importWeb3WalletPrivateKey(name, key, std) },
                onTriggerImportEncryptedFile = {
                    viewModel.setSystemFlowSuppression(true)
                    importWalletBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onRevealKeysAndBackup = { viewModel.revealActiveWalletSecrets() },
                onDeleteWallet = { viewModel.deleteWeb3Wallet(it) },
                onExecuteTransfer = { to, amount, timer -> viewModel.executeTransfer(to, amount, timer) },
                onConcludeTransferNow = { viewModel.concludeActiveTransferNow() },
                onCancelTransferTimer = { viewModel.cancelActiveTransferTimer() },
                onOpenExplorerTx = { txId -> viewModel.openExplorerForTxId(txId) },
                onOpenExplorerAddress = { addr -> viewModel.openExplorerForAddress(addr) },
            )
        }

        uiState.revealedWalletSecrets?.let { secrets ->
            WalletSecretsBackupDialog(
                secrets = secrets,
                onExportEncryptedBackup = { password -> viewModel.prepareEncryptedWalletBackupExport(password) },
                onDismiss = { viewModel.dismissRevealedWalletSecrets() },
            )
        }

        pendingImportBackupUri?.let { uri ->
            ImportEncryptedBackupPasswordDialog(
                onConfirm = { password ->
                    pendingImportBackupUri = null
                    viewModel.importEncryptedWalletBackupFromUri(uri, password)
                },
                onDismiss = { pendingImportBackupUri = null },
            )
        }

        if (showShieldSheet) {
            QuantumShieldSheet(
                uiState = uiState,
                userEmail = Firebase.auth.currentUser?.email,
                onDismiss = { showShieldSheet = false },
                onUpdateProfile = { transform -> viewModel.updateProfileToggle(transform) },
                onToggleShareIsolation = { enabled -> viewModel.toggleShareIsolationMode(enabled) },
                onConfigurePassphrase = { viewModel.configureZeroKnowledgePassphrase(it) },
                onUnlockPassphrase = { viewModel.unlockZeroKnowledgePassphrase(it) },
                onConfigureGuardPin = { viewModel.configureGuardPin(it) },
                onLockGuardNow = { viewModel.lockGuardPageNow() },
                onExportApkZip = {
                    showShieldSheet = false
                    launchApkZipExport()
                },
                onExportProjectZip = {
                    showShieldSheet = false
                    launchProjectZipExport()
                },
                onNukeClick = { showNukeConfirm = true },
                onSignInClick = {
                    viewModel.setSystemFlowSuppression(true)
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { viewModel.setSystemFlowSuppression(false) },
                        onAuthError = { viewModel.setSystemFlowSuppression(false) },
                        scope = scope,
                    )
                },
                onSignOutClick = {
                    viewModel.executeNuke()
                    signOut(credentialManager = credentialManager, scope = scope)
                },
            )
        }

        if (showNukeConfirm) {
            NukeConfirmDialog(
                onConfirm = {
                    showNukeConfirm = false
                    viewModel.executeNuke()
                },
                onDismiss = { showNukeConfirm = false },
            )
        }

        // Opaque Owner-Only Guard Page Lock Curtain — renders above Private/Anonymity tabs
        if (uiState.screenGuardStatus.isPageGuardLocked) {
            GuardPageLockOverlay(
                guardStatus = uiState.screenGuardStatus,
                screenGuard = viewModel.screenGuard,
                hasCustomGuardPin = !uiState.vaultProfile.guardPinHash.isNullOrBlank(),
                onUnlockWithPin = { pin -> viewModel.unlockGuardWithPin(pin) },
                onOwnerVerifiedUnlock = { viewModel.unlockGuardAsVerifiedOwner() },
                onNukeSession = {
                    viewModel.executeNuke()
                    viewModel.unlockGuardAsVerifiedOwner()
                },
            )
        }
    }
}

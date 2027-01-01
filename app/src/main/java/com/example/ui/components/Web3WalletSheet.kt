package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.BrowserUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberPanel
import com.example.ui.theme.DeepCrimsonContainer
import com.example.ui.theme.DeepCyanContainer
import com.example.ui.theme.DeepEmeraldContainer
import com.example.ui.theme.DeepVioletContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceTextMuted
import com.example.ui.theme.IceTextPrimary
import com.example.ui.theme.IceTextSecondary
import com.example.ui.theme.NukeCrimson
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.QuantumEmerald
import com.example.ui.theme.QuantumSlate
import com.example.ui.theme.VoidObsidian
import com.example.wallet.CryptoNetwork
import com.example.wallet.TransferLifecyclePhase
import com.example.wallet.WalletSecurityTier
import com.example.wallet.WalletStandard
import com.example.wallet.formatTxCountdown

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Web3WalletSheet(
    uiState: BrowserUiState,
    onDismiss: () -> Unit,
    onSelectNetwork: (CryptoNetwork) -> Unit,
    onSelectWallet: (String) -> Unit,
    onRefreshBalance: () -> Unit,
    onCreateWallet: (name: String, standard: WalletStandard) -> Unit,
    onImportMnemonic: (name: String, mnemonic: String, standard: WalletStandard) -> Unit,
    onImportPrivateKey: (name: String, rawKey: String, standard: WalletStandard) -> Unit,
    onTriggerImportEncryptedFile: () -> Unit,
    onRevealKeysAndBackup: () -> Unit,
    onDeleteWallet: (String) -> Unit,
    onExecuteTransfer: (toAddress: String, amount: String, timerSeconds: Int) -> Unit,
    onConcludeTransferNow: () -> Unit,
    onCancelTransferTimer: () -> Unit,
    onOpenExplorerTx: (String) -> Unit,
    onOpenExplorerAddress: (String) -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(if (uiState.wallets.isEmpty()) 2 else 0) }
    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cb?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = QuantumSlate,
        contentColor = IceTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "WEB3 MULTI-WALLET VAULT",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan,
                    )
                }
                Surface(
                    color = DeepEmeraldContainer,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.border(1.dp, QuantumEmerald.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
                ) {
                    Text(
                        text = "AES-256-GCM",
                        style = MaterialTheme.typography.labelSmall,
                        color = QuantumEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Network Selector (Distinct Mainnet & Sepolia / Testnet Chips)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(CryptoNetwork.entries) { network ->
                    val isSelected = uiState.activeNetwork == network
                    val accent = when {
                        network == CryptoNetwork.ETH_MAINNET -> QuantumEmerald
                        network == CryptoNetwork.ETH_SEPOLIA -> ElectricCyan
                        network.isTestnet -> AmberWarning
                        else -> PlasmaViolet
                    }
                    Surface(
                        color = if (isSelected) accent.copy(alpha = 0.18f) else CyberPanel,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, if (isSelected) accent else CyberBorder, RoundedCornerShape(10.dp))
                            .clickable { onSelectNetwork(network) }
                            .testTag("wallet_network_${network.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = network.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) accent else IceTextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            )
                            Text(
                                text = if (network.isTestnet) "TESTNET" else "MAINNET",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) accent else IceTextMuted,
                            )
                        }
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CyberPanel,
                contentColor = ElectricCyan,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Wallets", maxLines = 1) },
                    modifier = Modifier.testTag("wallet_tab_overview"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Transfer", maxLines = 1) },
                    modifier = Modifier.testTag("wallet_tab_transfer"),
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Create/Import", maxLines = 1) },
                    modifier = Modifier.testTag("wallet_tab_create"),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (selectedTab) {
                    0 -> WalletOverviewSection(
                        uiState = uiState,
                        onSelectWallet = onSelectWallet,
                        onRefreshBalance = onRefreshBalance,
                        onCopy = copyToClipboard,
                        onRevealKeysAndBackup = onRevealKeysAndBackup,
                        onDeleteWallet = onDeleteWallet,
                        onOpenExplorerAddress = { addr ->
                            onDismiss()
                            onOpenExplorerAddress(addr)
                        },
                        onGoCreate = { selectedTab = 2 },
                    )
                    1 -> WalletTransferSection(
                        uiState = uiState,
                        onCopy = copyToClipboard,
                        onExecuteTransfer = onExecuteTransfer,
                        onConcludeNow = onConcludeTransferNow,
                        onCancelTimer = onCancelTransferTimer,
                        onOpenExplorerTx = { txId ->
                            onDismiss()
                            onOpenExplorerTx(txId)
                        },
                    )
                    2 -> WalletCreateImportSection(
                        onCreateWallet = { name, std ->
                            onCreateWallet(name, std)
                            selectedTab = 0
                        },
                        onImportMnemonic = { name, phrase, std ->
                            onImportMnemonic(name, phrase, std)
                            selectedTab = 0
                        },
                        onImportPrivateKey = { name, key, std ->
                            onImportPrivateKey(name, key, std)
                            selectedTab = 0
                        },
                        onTriggerImportEncryptedFile = onTriggerImportEncryptedFile,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun WalletOverviewSection(
    uiState: BrowserUiState,
    onSelectWallet: (String) -> Unit,
    onRefreshBalance: () -> Unit,
    onCopy: (String, String) -> Unit,
    onRevealKeysAndBackup: () -> Unit,
    onDeleteWallet: (String) -> Unit,
    onOpenExplorerAddress: (String) -> Unit,
    onGoCreate: () -> Unit,
) {
    val active = uiState.activeWallet
    val network = uiState.activeNetwork
    if (active == null) {
        Surface(
            color = CyberPanel,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CyberBorder, MaterialTheme.shapes.medium),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No wallets stored yet", style = MaterialTheme.typography.titleMedium, color = IceTextPrimary)
                Text(
                    "Create a wallet from BIP-44 Common up to Post-Quantum Hybrid, or import from an encrypted backup or key.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IceTextSecondary,
                )
                Button(
                    onClick = onGoCreate,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidObsidian),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create or Import Wallet")
                }
            }
        }
        return
    }

    val address = active.addressFor(network)

    // Exact Full-Precision Balance Card (all 18 / 8 decimals + micro units)
    Surface(
        color = CyberPanel,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ElectricCyan.copy(alpha = 0.55f), MaterialTheme.shapes.medium),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(active.name, style = MaterialTheme.typography.titleMedium, color = IceTextPrimary)
                    Text(
                        "${active.standard.displayName} • ${active.standard.tier.badge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tierColor(active.standard.tier),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onRefreshBalance,
                    modifier = Modifier.testTag("wallet_refresh_balance"),
                ) {
                    if (uiState.isBalanceLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricCyan, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh balance", tint = ElectricCyan)
                    }
                }
            }

            HorizontalDivider(color = CyberBorder)

            Text(
                text = "FULL BALANCE (${network.displayName.uppercase()})",
                style = MaterialTheme.typography.labelSmall,
                color = IceTextMuted,
            )
            Text(
                text = uiState.activeWalletBalanceFull,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                color = QuantumEmerald,
                modifier = Modifier.testTag("wallet_full_balance"),
            )
            Text(
                text = "Micro: ${uiState.activeWalletBalanceMicro}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = ElectricCyan,
                modifier = Modifier.testTag("wallet_micro_balance"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = address,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = IceTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onCopy("Wallet Address", address) }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy address", tint = ElectricCyan, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { onOpenExplorerAddress(address) }) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = "Inspect address in isolated explorer", tint = PlasmaViolet, modifier = Modifier.size(16.dp))
                }
            }
            if (active.pqAnchorFingerprint.isNotBlank()) {
                Text(
                    text = "PQ Anchor: ${active.pqAnchorFingerprint}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = PlasmaViolet,
                )
            }
            Text(
                text = "Node: ${uiState.activeWalletBalanceEndpoint} (auto-selected)",
                style = MaterialTheme.typography.labelSmall,
                color = IceTextMuted,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onRevealKeysAndBackup,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepCyanContainer, contentColor = ElectricCyan),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wallet_keys_backup_button"),
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Keys & Backup", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onOpenExplorerAddress(address) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = PlasmaViolet, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Explorer", color = PlasmaViolet, maxLines = 1)
                }
            }
        }
    }

    Text(
        text = "STORED WALLETS (${uiState.wallets.size})",
        style = MaterialTheme.typography.labelMedium,
        color = IceTextSecondary,
    )

    uiState.wallets.forEach { w ->
        val isActive = w.id == active.id
        Surface(
            color = if (isActive) DeepCyanContainer.copy(alpha = 0.55f) else CyberPanel,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isActive) ElectricCyan else CyberBorder, MaterialTheme.shapes.small)
                .clickable { onSelectWallet(w.id) },
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(w.name, style = MaterialTheme.typography.titleSmall, color = IceTextPrimary)
                    Text(
                        "${w.standard.shortCode} • ${w.standard.tier.badge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tierColor(w.standard.tier),
                    )
                    Text(
                        w.addressFor(network),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = IceTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
                IconButton(onClick = { onDeleteWallet(w.id) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete wallet", tint = NukeCrimson, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun WalletTransferSection(
    uiState: BrowserUiState,
    onCopy: (String, String) -> Unit,
    onExecuteTransfer: (toAddress: String, amount: String, timerSeconds: Int) -> Unit,
    onConcludeNow: () -> Unit,
    onCancelTimer: () -> Unit,
    onOpenExplorerTx: (String) -> Unit,
) {
    val wallet = uiState.activeWallet
    val network = uiState.activeNetwork
    var toAddress by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var timerSeconds by remember { mutableIntStateOf(0) }

    if (wallet == null) {
        Text(
            "Create or import a wallet first to send transactions.",
            style = MaterialTheme.typography.bodyMedium,
            color = IceTextSecondary,
        )
        return
    }

    OutlinedTextField(
        value = toAddress,
        onValueChange = { toAddress = it },
        label = { Text(if (network.isEvm) "Recipient 0x Address" else "Recipient BTC Address") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_transfer_to"),
    )

    OutlinedTextField(
        value = amountText,
        onValueChange = { amountText = it },
        label = { Text("Amount in ${network.symbol} (up to ${network.decimals} decimals)") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_transfer_amount"),
    )

    Text(
        text = "CONCLUSION TIMER (after TXID broadcast)",
        style = MaterialTheme.typography.labelSmall,
        color = IceTextSecondary,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(0 to "Instant", 15 to "15s", 30 to "30s", 60 to "60s").forEach { (secs, label) ->
            val selected = timerSeconds == secs
            Surface(
                color = if (selected) DeepCyanContainer else CyberPanel,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (selected) ElectricCyan else CyberBorder, RoundedCornerShape(8.dp))
                    .clickable { timerSeconds = secs },
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (secs > 0) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = if (selected) ElectricCyan else IceTextMuted, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) ElectricCyan else IceTextPrimary,
                    )
                }
            }
        }
    }

    Button(
        onClick = { onExecuteTransfer(toAddress, amountText, timerSeconds) },
        enabled = !uiState.isTransferBusy && toAddress.isNotBlank() && amountText.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = QuantumEmerald, contentColor = VoidObsidian),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_send_button"),
    ) {
        if (uiState.isTransferBusy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = VoidObsidian, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("Signing & Broadcasting…")
        } else {
            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("SIGN & BROADCAST (${network.shortName})")
        }
    }

    // TXID Result, Countdown Controls & Isolated Block Explorer Launcher
    uiState.lastOfflineRawTx?.let { tx ->
        val phaseColor = when (tx.phase) {
            TransferLifecyclePhase.CONCLUDED -> QuantumEmerald
            TransferLifecyclePhase.TXID_CREATED_SCHEDULED -> AmberWarning
            TransferLifecyclePhase.FAILED -> NukeCrimson
            TransferLifecyclePhase.CANCELLED -> IceTextMuted
            TransferLifecyclePhase.IDLE -> ElectricCyan
        }
        Surface(
            color = when (tx.phase) {
                TransferLifecyclePhase.FAILED -> DeepCrimsonContainer.copy(alpha = 0.5f)
                TransferLifecyclePhase.CONCLUDED -> DeepEmeraldContainer.copy(alpha = 0.45f)
                else -> CyberPanel
            },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, phaseColor.copy(alpha = 0.7f), MaterialTheme.shapes.medium),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (tx.phase == TransferLifecyclePhase.TXID_CREATED_SCHEDULED) {
                        "${tx.phase.label} (${formatTxCountdown(tx.timerRemainingSeconds)})"
                    } else {
                        tx.phase.label
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = phaseColor,
                )
                Text(
                    text = "Amount: ${tx.amountDisplay}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = IceTextPrimary,
                )
                Text(
                    text = "TXID: ${tx.txId}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = ElectricCyan,
                    modifier = Modifier.testTag("wallet_txid_display"),
                )
                if (tx.statusNote.isNotBlank()) {
                    Text(tx.statusNote, style = MaterialTheme.typography.labelSmall, color = IceTextSecondary)
                }

                if (tx.phase == TransferLifecyclePhase.TXID_CREATED_SCHEDULED) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCancelTimer,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Cancel Timer", color = NukeCrimson)
                        }
                        Button(
                            onClick = onConcludeNow,
                            colors = ButtonDefaults.buttonColors(containerColor = QuantumEmerald, contentColor = VoidObsidian),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Conclude Now")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onCopy("TXID", tx.txId) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy TXID")
                    }
                    Button(
                        onClick = { onOpenExplorerTx(tx.txId) },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepVioletContainer, contentColor = PlasmaViolet),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wallet_open_explorer_tx_button"),
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Explorer Tab", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletCreateImportSection(
    onCreateWallet: (name: String, standard: WalletStandard) -> Unit,
    onImportMnemonic: (name: String, mnemonic: String, standard: WalletStandard) -> Unit,
    onImportPrivateKey: (name: String, rawKey: String, standard: WalletStandard) -> Unit,
    onTriggerImportEncryptedFile: () -> Unit,
) {
    var walletName by remember { mutableStateOf("") }
    var selectedStandard by remember { mutableStateOf(WalletStandard.BIP44_EVM_12) }
    var importInput by remember { mutableStateOf("") }

    OutlinedTextField(
        value = walletName,
        onValueChange = { walletName = it },
        label = { Text("Wallet Label (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    // Real Encrypted File Import Action
    OutlinedButton(
        onClick = onTriggerImportEncryptedFile,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_import_encrypted_file_button"),
    ) {
        Icon(Icons.Filled.UploadFile, contentDescription = null, tint = QuantumEmerald, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Import Encrypted Backup File (.json)", color = QuantumEmerald)
    }

    Text(
        text = "WALLET SECURITY TIERS (COMMON → POST-QUANTUM MAX)",
        style = MaterialTheme.typography.labelSmall,
        color = IceTextSecondary,
    )

    WalletStandard.orderedBySecurity.forEach { std ->
        val isSelected = selectedStandard == std
        val accent = tierColor(std.tier)
        Surface(
            color = if (isSelected) accent.copy(alpha = 0.14f) else CyberPanel,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isSelected) accent else CyberBorder, MaterialTheme.shapes.small)
                .clickable { selectedStandard = std }
                .testTag("wallet_std_${std.name.lowercase()}"),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${std.securityRank}. ${std.displayName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) accent else IceTextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                }
                Text(
                    "${std.tier.badge} • ${std.derivationPath}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = accent,
                )
                Text(std.description, style = MaterialTheme.typography.labelSmall, color = IceTextSecondary)
            }
        }
    }

    Button(
        onClick = { onCreateWallet(walletName, selectedStandard) },
        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidObsidian),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_create_button"),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("CREATE ${selectedStandard.shortCode} WALLET")
    }

    HorizontalDivider(color = CyberBorder)

    Text(
        text = "OR IMPORT FROM SEED PHRASE / PRIVATE KEY / WIF",
        style = MaterialTheme.typography.labelSmall,
        color = IceTextSecondary,
    )
    OutlinedTextField(
        value = importInput,
        onValueChange = { importInput = it },
        label = { Text("12/24-word phrase, 0x private key, or BTC WIF") },
        maxLines = 3,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_import_key_input"),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { onImportMnemonic(walletName, importInput, selectedStandard) },
            enabled = importInput.trim().contains(" "),
            modifier = Modifier.weight(1f),
        ) {
            Text("Import Seed", maxLines = 1)
        }
        OutlinedButton(
            onClick = { onImportPrivateKey(walletName, importInput, selectedStandard) },
            enabled = importInput.isNotBlank() && !importInput.trim().contains(" "),
            modifier = Modifier.weight(1f),
        ) {
            Text("Import Key", maxLines = 1)
        }
    }
}

private fun tierColor(tier: WalletSecurityTier) = when (tier) {
    WalletSecurityTier.COMMON -> AmberWarning
    WalletSecurityTier.ENHANCED -> ElectricCyan
    WalletSecurityTier.AIR_GAPPED -> QuantumEmerald
    WalletSecurityTier.POST_QUANTUM_HYBRID -> PlasmaViolet
}

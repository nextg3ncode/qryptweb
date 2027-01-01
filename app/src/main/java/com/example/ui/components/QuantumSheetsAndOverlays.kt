package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.BrowserTab
import com.example.data.VaultProfile
import com.example.ui.BrowserUiState
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberPanel
import com.example.ui.theme.CyberPanelElevated
import com.example.ui.theme.DeepCrimsonContainer
import com.example.ui.theme.DeepCyanContainer
import com.example.ui.theme.DeepEmeraldContainer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabsModalSheet(
    tabs: List<BrowserTab>,
    activeTabId: String,
    onDismiss: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onNewAnonymityTab: () -> Unit,
    onToggleTabShared: (String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = QuantumSlate,
        contentColor = IceTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ISOLATED TAB CONTAINERS",
                    style = MaterialTheme.typography.titleLarge,
                    color = ElectricCyan,
                )
                Text(
                    text = "Volatile cookie jars and RAM-only private anonymity tabs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IceTextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            onNewAnonymityTab()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepVioletContainer,
                            contentColor = PlasmaViolet,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_anonymity_tab_button"),
                    ) {
                        Icon(
                            Icons.Filled.VisibilityOff,
                            contentDescription = stringResource(R.string.cd_new_anon_tab),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("ANONYMITY", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            onNewTab()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = VoidObsidian,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_tab_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_new_tab), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ISOLATED", maxLines = 1)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tabs, key = { it.tabId }) { tab ->
                    val isActive = tab.tabId == activeTabId
                    val itemBg = when {
                        tab.isAnonymityTab && isActive -> DeepVioletContainer.copy(alpha = 0.8f)
                        isActive -> DeepCyanContainer.copy(alpha = 0.7f)
                        else -> CyberPanel
                    }
                    val itemBorder = when {
                        tab.isAnonymityTab -> PlasmaViolet
                        isActive -> ElectricCyan
                        else -> CyberBorder
                    }
                    Surface(
                        color = itemBg,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = itemBorder,
                                shape = MaterialTheme.shapes.medium,
                            )
                            .clickable {
                                onSelectTab(tab.tabId)
                                onDismiss()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = when {
                                    tab.isAnonymityTab -> Icons.Filled.VisibilityOff
                                    tab.isHibernated -> Icons.Filled.Memory
                                    else -> Icons.Filled.Cookie
                                },
                                contentDescription = null,
                                tint = when {
                                    tab.isAnonymityTab -> PlasmaViolet
                                    tab.isHibernated -> PlasmaViolet
                                    else -> QuantumEmerald
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.title.ifBlank {
                                        if (tab.isAnonymityTab) "Anonymity Vault" else "Quantum Nexus"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IceTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when {
                                        tab.isAnonymityTab -> "ANONYMITY • PRIVATE SCREEN GUARD ARMED • RAM-ONLY"
                                        tab.isExplorerTab -> "EXPLORER • ZERO-COOKIE WALLET SANDBOX"
                                        tab.isDAppTab -> "DAPP VAULT • ZERO-COOKIE ISOLATED"
                                        tab.isSharedContainer -> "SHARED POOL • ${tab.isolatedCookieOrigins} learned origins"
                                        else -> buildString {
                                            append(tab.containerId.uppercase())
                                            append(" • ")
                                            append("${tab.isolatedCookieOrigins} origins")
                                            if (tab.isHibernated) append(" • RAM HIBERNATED")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        tab.isAnonymityTab -> PlasmaViolet
                                        tab.isExplorerTab -> QuantumEmerald
                                        tab.isSharedContainer -> ElectricCyan
                                        else -> IceTextSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!tab.isAnonymityTab && !tab.isZeroCookieWalletTab) {
                                TextButton(
                                    onClick = { onToggleTabShared(tab.tabId) },
                                    modifier = Modifier.testTag("tab_share_toggle_${tab.tabId}"),
                                ) {
                                    Text(
                                        text = if (tab.isSharedContainer) "SHARED" else "ISO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (tab.isSharedContainer) ElectricCyan else IceTextMuted,
                                    )
                                }
                            }
                            IconButton(onClick = { onCloseTab(tab.tabId) }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cd_close_tab),
                                    tint = NukeCrimson,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuantumShieldSheet(
    uiState: BrowserUiState,
    userEmail: String?,
    onDismiss: () -> Unit,
    onUpdateProfile: ((VaultProfile) -> VaultProfile) -> Unit,
    onToggleShareIsolation: (Boolean) -> Unit,
    onConfigurePassphrase: (String) -> Unit,
    onUnlockPassphrase: (String) -> Unit,
    onConfigureGuardPin: (String) -> Unit,
    onLockGuardNow: () -> Unit,
    onExportApkZip: () -> Unit,
    onExportProjectZip: () -> Unit,
    onNukeClick: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    val context = LocalContext.current
    val profile = uiState.vaultProfile
    var passphraseInput by remember { mutableStateOf("") }
    var guardPinInput by remember { mutableStateOf("") }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onUpdateProfile { it.copy(backgroundShieldEnabled = true) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = QuantumSlate,
        contentColor = IceTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "QUANTUM SHIELD COMMAND",
                style = MaterialTheme.typography.titleLarge,
                color = ElectricCyan,
            )

            // Active PQ-TLS, SPKI Pin, DoH & Zero-Knowledge Fingerprint Telemetry
            val hasMitmAlert = uiState.tlsTelemetry.mitmAlertMessage != null
            Surface(
                color = if (hasMitmAlert) DeepCrimsonContainer.copy(alpha = 0.65f) else CyberPanel,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (hasMitmAlert) NukeCrimson else QuantumEmerald.copy(alpha = 0.5f),
                        MaterialTheme.shapes.medium,
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (hasMitmAlert) NukeCrimson else QuantumEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${uiState.tlsTelemetry.protocol} // ${uiState.tlsTelemetry.cipherSuite}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasMitmAlert) NukeCrimson else QuantumEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "PQ KEM: ${uiState.tlsTelemetry.pqHybridSuite}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "HOST: ${uiState.tlsTelemetry.host.ifBlank { "startpage.com" }} • DoH: ${uiState.tlsTelemetry.dohSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = IceTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (uiState.tlsTelemetry.spkiPinSha256.isNotBlank()) {
                        Text(
                            text = "TOFU SPKI PIN: ${uiState.tlsTelemetry.spkiPinSha256}… • MITM BLOCKED: ${uiState.mitmBlockedCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = QuantumEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    uiState.tlsTelemetry.mitmAlertMessage?.let { alert ->
                        Text(
                            text = alert,
                            style = MaterialTheme.typography.labelSmall,
                            color = NukeCrimson,
                        )
                    }
                }
            }

            // Export Kotlin Project (.zip) & Browser APK (.zip)
            Surface(
                color = DeepEmeraldContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, QuantumEmerald.copy(alpha = 0.65f), MaterialTheme.shapes.medium),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.export_project_zip_sub),
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceTextSecondary,
                    )
                    Button(
                        onClick = onExportProjectZip,
                        enabled = !uiState.isExportingProjectZip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = VoidObsidian,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_project_zip_button"),
                    ) {
                        if (uiState.isExportingProjectZip) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = VoidObsidian,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("PACKAGING PROJECT ZIP…")
                        } else {
                            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.export_project_zip_label))
                        }
                    }
                    OutlinedButton(
                        onClick = onExportApkZip,
                        enabled = !uiState.isExportingApkZip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_apk_zip_button"),
                    ) {
                        if (uiState.isExportingApkZip) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = QuantumEmerald,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("PACKAGING APK ZIP…")
                        } else {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = QuantumEmerald, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.export_apk_zip_label), color = QuantumEmerald)
                        }
                    }
                }
            }

            // Defense Switches
            Surface(
                color = CyberPanel,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberBorder, MaterialTheme.shapes.medium),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    ShieldToggleRow(
                        title = "Built-in Ad & Tracker Firewall",
                        subtitle = "Blocks ad networks, analytics beacons & tracking params",
                        checked = profile.adBlockEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(adBlockEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Per-Tab Cookie Isolation",
                        subtitle = "Blocks 3rd-party cookies & partitions origin jars per tab",
                        checked = profile.cookieIsolationEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(cookieIsolationEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Share Isolation Mode (${uiState.sharedPoolOriginCount} origins)",
                        subtitle = "Shares learned origin cookies across standard tabs in one isolated pool; Anonymity & Explorer tabs stay strictly zero-leak",
                        checked = profile.shareIsolationMode,
                        onCheckedChange = onToggleShareIsolation,
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Compact Memory Saver",
                        subtitle = "Auto-hibernates background tabs & trims WebView RAM",
                        checked = profile.compactMemoryEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(compactMemoryEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Background Resilience Shield",
                        subtitle = "Foreground dataSync service keeps session alive cleanly",
                        checked = profile.backgroundShieldEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdateProfile { it.copy(backgroundShieldEnabled = true) }
                                }
                            } else {
                                onUpdateProfile { it.copy(backgroundShieldEnabled = enabled) }
                            }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Anti-MITM & SPKI Pin Guard",
                        subtitle = "Enforces strict TLS 1.3 AEAD, TOFU SPKI pin check & zero-bypass SSL blocking",
                        checked = profile.antiMitmGuardEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(antiMitmGuardEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "DNS-over-HTTPS (DoH) Shield",
                        subtitle = "Cross-verifies DNS via Cloudflare/Quad9 TLS 1.3 to catch DNS spoofing",
                        checked = profile.dohEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(dohEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Private-Tab Screen & Screenshare Guard",
                        subtitle = "Applies FLAG_SECURE, overlay hiding, Recents protection & external display blocking ONLY inside Private / Anonymity tabs (off app-wide)",
                        checked = profile.screenShieldEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(screenShieldEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Private-Tab Owner Guard Page Lock",
                        subtitle = "Seals active Private / Anonymity tabs behind owner biometric/PIN lock on background switch, capture, or screenshare",
                        checked = profile.guardPageLockEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(guardPageLockEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "WebRTC IP-Leak Shield (All Tabs)",
                        subtitle = "Disables RTCPeerConnection/DataChannel to prevent local IP leaks",
                        checked = profile.webRtcShieldEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(webRtcShieldEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Public-Tab Anti-Fingerprinting",
                        subtitle = "Adds canvas noise, spoofs WebGL/CPU/RAM/languages & blocks Battery API (no screenshare block)",
                        checked = profile.antiFingerprintEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(antiFingerprintEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Popup & Malicious Redirect Guard",
                        subtitle = "Blocks scripted window.open popups and dangerous javascript:/data:/intent: redirects",
                        checked = profile.popupBlockEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(popupBlockEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "Global Privacy Control (GPC) & No-Referrer",
                        subtitle = "Sends Sec-GPC: 1, DNT: 1 headers and strips cross-site Referrer metadata on every tab",
                        checked = profile.gpcHeaderEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile { it.copy(gpcHeaderEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = CyberBorder)
                    ShieldToggleRow(
                        title = "HTTPS-Only & Web Dark Mode",
                        subtitle = "Upgrades http:// links & forces dark obsidian web styling",
                        checked = profile.httpsOnlyEnabled && profile.darkModeWebEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile {
                                it.copy(httpsOnlyEnabled = enabled, darkModeWebEnabled = enabled)
                            }
                        },
                    )
                }
            }

            // Guard Page Lock PIN & Free Proxy Quick Control
            Surface(
                color = CyberPanel,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, PlasmaViolet.copy(alpha = 0.55f), MaterialTheme.shapes.medium),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "PRIVATE-TAB GUARD LOCK (${uiState.screenGuardStatus.activeLayerCount} LAYERS)",
                        style = MaterialTheme.typography.labelLarge,
                        color = PlasmaViolet,
                    )
                    OutlinedTextField(
                        value = guardPinInput,
                        onValueChange = { guardPinInput = it },
                        label = { Text("Owner Guard Page PIN (min 4 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shield_guard_pin_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                onConfigureGuardPin(guardPinInput)
                                guardPinInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeepVioletContainer,
                                contentColor = PlasmaViolet,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shield_set_guard_pin_button"),
                        ) {
                            Text("SET GUARD PIN")
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onLockGuardNow()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shield_lock_guard_now_button"),
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = PlasmaViolet, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("LOCK PAGE", color = PlasmaViolet)
                        }
                    }
                }
            }

            // Zero-Knowledge Passphrase Key Derivation Panel
            Surface(
                color = CyberPanel,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberBorder, MaterialTheme.shapes.medium),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EnhancedEncryption,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (uiState.isPassphraseUnlocked) {
                                "ZK PBKDF2-SHA512 KEY ACTIVE"
                            } else {
                                "ZERO-KNOWLEDGE PASSPHRASE VAULT"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan,
                        )
                    }
                    OutlinedTextField(
                        value = passphraseInput,
                        onValueChange = { passphraseInput = it },
                        label = { Text("Optional ZK Passphrase (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                onUnlockPassphrase(passphraseInput)
                                passphraseInput = ""
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("UNLOCK")
                        }
                        Button(
                            onClick = {
                                onConfigurePassphrase(passphraseInput)
                                passphraseInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = VoidObsidian,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("SET ZK KEY")
                        }
                    }
                }
            }

            // Recent Blocked Trackers & MITM Attempts Log (Wiped on NUKE)
            if (uiState.recentBlockedEvents.isNotEmpty() || uiState.recentMitmThreats.isNotEmpty()) {
                Surface(
                    color = CyberPanel,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyberBorder, MaterialTheme.shapes.medium),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "RECENT INTERCEPTED THREATS (${uiState.totalBlockedAds + uiState.totalBlockedTrackers + uiState.mitmBlockedCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.recentMitmThreats.isNotEmpty()) NukeCrimson else QuantumEmerald,
                        )
                        uiState.recentMitmThreats.take(3).forEach { mitm ->
                            Text(
                                text = "[MITM-BLOCKED] ${mitm.host}: ${mitm.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NukeCrimson,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        uiState.recentBlockedEvents.take(5).forEach { ev ->
                            Text(
                                text = "[${ev.category}] ${ev.host}",
                                style = MaterialTheme.typography.labelSmall,
                                color = IceTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Nuke & Optional Google Cloud Sync Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onNukeClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeepCrimsonContainer,
                        contentColor = NukeCrimson,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("NUKE ALL")
                }

                if (userEmail.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSignInClick()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("optional_google_sign_in_button"),
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CLOUD SYNC")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSignOutClick()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = stringResource(R.string.cd_sign_out), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SIGN OUT")
                    }
                }
            }

            Text(
                text = if (!userEmail.isNullOrBlank()) {
                    "CLOUD VAULT SYNCED: $userEmail"
                } else {
                    "LOCAL ZERO-KNOWLEDGE MODE (NO ACCOUNT REQUIRED)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = IceTextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = IceTextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = IceTextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidObsidian,
                checkedTrackColor = ElectricCyan,
                uncheckedThumbColor = IceTextSecondary,
                uncheckedTrackColor = CyberPanelElevated,
            ),
        )
    }
}

@Composable
fun NukeConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = QuantumSlate,
        titleContentColor = NukeCrimson,
        textContentColor = IceTextPrimary,
        icon = {
            Icon(
                imageVector = Icons.Filled.DeleteSweep,
                contentDescription = null,
                tint = NukeCrimson,
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Text(
                text = stringResource(R.string.nuke_confirm_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.nuke_confirm_body),
                style = MaterialTheme.typography.bodyMedium,
                color = IceTextSecondary,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NukeCrimson,
                    contentColor = IceTextPrimary,
                ),
                modifier = Modifier.testTag("nuke_confirm_button"),
            ) {
                Text(stringResource(R.string.nuke_execute))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.nuke_cancel), color = ElectricCyan)
            }
        },
    )
}

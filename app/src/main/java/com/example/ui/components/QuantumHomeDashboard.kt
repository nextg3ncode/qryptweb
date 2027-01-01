package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DecryptedBookmark
import com.example.ui.BrowserUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberPanel
import com.example.ui.theme.CyberPanelElevated
import com.example.ui.theme.DeepCyanContainer
import com.example.ui.theme.DeepVioletContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceTextMuted
import com.example.ui.theme.IceTextPrimary
import com.example.ui.theme.IceTextSecondary
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.QuantumEmerald
import com.example.ui.theme.VoidObsidian

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuantumHomeDashboard(
    uiState: BrowserUiState,
    bookmarks: List<DecryptedBookmark>,
    onSearchOrNavigate: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onOpenShield: () -> Unit,
    onOpenAnonymityTab: () -> Unit,
    onOpenWeb3Wallet: () -> Unit,
    onLockGuardNow: () -> Unit,
    onExportApkZip: () -> Unit,
    onExportProjectZip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_quantum_nexus_1798750656118)
    } else {
        null
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Compact Hero Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .border(1.dp, CyberBorder, MaterialTheme.shapes.large),
            ) {
                AsyncImage(
                    model = R.drawable.img_quantum_nexus_1798750656118,
                    contentDescription = "Quantum Nexus privacy horizon",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7f),
                )
                Surface(
                    color = VoidObsidian.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        val isAnon = uiState.activeTab.isAnonymityTab
                        Text(
                            text = if (isAnon) {
                                "ANONYMITY VAULT // ${uiState.activeTab.containerId.uppercase()}"
                            } else {
                                "QUANTUM NEXUS // ${uiState.activeTab.containerId.uppercase()}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isAnon) PlasmaViolet else ElectricCyan,
                        )
                        Text(
                            text = "KEM: ${uiState.tlsTelemetry.pqHybridSuite} • ENGINE: STARTPAGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = IceTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Startpage Private Search Input
            Surface(
                color = CyberPanel,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .border(1.dp, ElectricCyan.copy(alpha = 0.5f), MaterialTheme.shapes.medium),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search Startpage privately or enter URL…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = IceTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = IceTextPrimary),
                            cursorBrush = SolidColor(ElectricCyan),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (searchQuery.isNotBlank()) {
                                        onSearchOrNavigate(searchQuery)
                                    } else {
                                        onSearchOrNavigate("https://www.startpage.com")
                                    }
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input"),
                        )
                    }
                    IconButton(
                        onClick = {
                            onSearchOrNavigate(
                                searchQuery.ifBlank { "https://www.startpage.com" }
                            )
                        },
                        modifier = Modifier.testTag("home_search_go"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Launch Startpage search",
                            tint = ElectricCyan,
                        )
                    }
                }
            }

            // Compact Defense Telemetry Grid
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 2,
            ) {
                val profile = uiState.vaultProfile
                TelemetryTile(
                    icon = Icons.Filled.Block,
                    label = "AD & TRACKER FIREWALL",
                    value = if (profile.adBlockEnabled) "${uiState.totalBlockedAds + uiState.totalBlockedTrackers} BLOCKED" else "PAUSED",
                    accent = if (profile.adBlockEnabled) QuantumEmerald else IceTextMuted,
                    onClick = onOpenShield,
                    modifier = Modifier.weight(1f),
                )
                TelemetryTile(
                    icon = Icons.Filled.Cookie,
                    label = "COOKIE CONTAINERS",
                    value = when {
                        profile.shareIsolationMode -> "SHARED (${uiState.sharedPoolOriginCount} ORIGINS)"
                        profile.cookieIsolationEnabled -> "${uiState.tabs.size} ISOLATED"
                        else -> "STANDARD"
                    },
                    accent = if (profile.shareIsolationMode) PlasmaViolet else if (profile.cookieIsolationEnabled) ElectricCyan else IceTextMuted,
                    onClick = onOpenShield,
                    modifier = Modifier.weight(1f),
                )
                TelemetryTile(
                    icon = Icons.Filled.Shield,
                    label = "BACKGROUND SHIELD",
                    value = if (profile.backgroundShieldEnabled) "ACTIVE GUARD" else "PAUSED",
                    accent = if (profile.backgroundShieldEnabled) PlasmaViolet else IceTextMuted,
                    onClick = onOpenShield,
                    modifier = Modifier.weight(1f),
                )
                TelemetryTile(
                    icon = Icons.Filled.Lock,
                    label = "PQ NETWORK / ANTI-MITM",
                    value = if (profile.antiMitmGuardEnabled) {
                        "TLS 1.3 + PIN (${uiState.mitmBlockedCount} BLOCKED)"
                    } else {
                        "STANDARD TLS"
                    },
                    accent = if (profile.antiMitmGuardEnabled) QuantumEmerald else IceTextMuted,
                    onClick = onOpenShield,
                    modifier = Modifier.weight(1f),
                )
                TelemetryTile(
                    icon = Icons.Filled.Memory,
                    label = "COMPACT MEMORY",
                    value = if (profile.compactMemoryEnabled) "AUTO-HIBERNATE" else "STANDARD",
                    accent = if (profile.compactMemoryEnabled) QuantumEmerald else IceTextMuted,
                    onClick = onOpenShield,
                    modifier = Modifier.weight(1f),
                )
                TelemetryTile(
                    icon = Icons.Filled.AccountBalanceWallet,
                    label = "WEB3 MULTI-WALLET",
                    value = if (uiState.activeWallet != null) {
                        "${uiState.activeNetwork.shortName} • ${uiState.wallets.size} VAULT(S)"
                    } else {
                        "ETH / SEPOLIA / BTC"
                    },
                    accent = ElectricCyan,
                    onClick = onOpenWeb3Wallet,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_web3_wallet_tile"),
                )
            }

            // Public Tab Security Hardening (Zero Screen-Share Blocking on Public Tabs)
            val pubProfile = uiState.vaultProfile
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PublicShieldPill(
                    label = "PUBLIC: NO SCREEN-BLOCK",
                    active = true,
                    accent = ElectricCyan,
                    onClick = onOpenShield,
                )
                PublicShieldPill(
                    label = if (pubProfile.webRtcShieldEnabled) "WEBRTC SHIELD: ON" else "WEBRTC: OFF",
                    active = pubProfile.webRtcShieldEnabled,
                    accent = QuantumEmerald,
                    onClick = onOpenShield,
                )
                PublicShieldPill(
                    label = if (pubProfile.antiFingerprintEnabled) "ANTI-FINGERPRINT: ON" else "FP GUARD: OFF",
                    active = pubProfile.antiFingerprintEnabled,
                    accent = QuantumEmerald,
                    onClick = onOpenShield,
                )
                PublicShieldPill(
                    label = if (pubProfile.gpcHeaderEnabled) "GPC / NO-REFERRER: ON" else "GPC: OFF",
                    active = pubProfile.gpcHeaderEnabled,
                    accent = ElectricCyan,
                    onClick = onOpenShield,
                )
                PublicShieldPill(
                    label = if (pubProfile.popupBlockEnabled) "POPUP GUARD: ON" else "POPUPS: ALLOW",
                    active = pubProfile.popupBlockEnabled,
                    accent = PlasmaViolet,
                    onClick = onOpenShield,
                )
            }

            // Quick Quantum Nodes (Preset + Startpage + Project/APK ZIP Export)
            Text(
                text = "QUICK PRIVACY NODES & EXPORTS",
                style = MaterialTheme.typography.labelMedium,
                color = IceTextSecondary,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = DeepVioletContainer.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, PlasmaViolet.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenAnonymityTab)
                        .testTag("home_open_anonymity_tab"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VisibilityOff,
                            contentDescription = stringResource(R.string.cd_new_anon_tab),
                            tint = PlasmaViolet,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "New Anonymity Tab",
                            style = MaterialTheme.typography.labelLarge,
                            color = PlasmaViolet,
                        )
                    }
                }
                Surface(
                    color = CyberPanel,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, AmberWarning.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onLockGuardNow)
                        .testTag("home_lock_guard_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.cd_lock_page),
                            tint = AmberWarning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Lock Guard Page",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberWarning,
                        )
                    }
                }
                QuickNodeChip("Startpage", "https://www.startpage.com", onSearchOrNavigate)
                QuickNodeChip("EFF Privacy", "https://www.eff.org", onSearchOrNavigate)
                QuickNodeChip("Wikipedia", "https://en.m.wikipedia.org", onSearchOrNavigate)
                QuickNodeChip("NIST PQC", "https://csrc.nist.gov/projects/post-quantum-cryptography", onSearchOrNavigate)
                Surface(
                    color = CyberPanel,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, ElectricCyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .clickable(enabled = !uiState.isExportingProjectZip, onClick = onExportProjectZip)
                        .testTag("home_export_project_zip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = "Download Kotlin project zip",
                            tint = ElectricCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (uiState.isExportingProjectZip) "Packing Project…" else "Download Project (.zip)",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan,
                        )
                    }
                }
                Surface(
                    color = CyberPanel,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, QuantumEmerald.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .clickable(enabled = !uiState.isExportingApkZip, onClick = onExportApkZip)
                        .testTag("home_export_apk_zip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download APK zip",
                            tint = QuantumEmerald,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (uiState.isExportingApkZip) "Packing APK…" else "Download APK (.zip)",
                            style = MaterialTheme.typography.labelLarge,
                            color = QuantumEmerald,
                        )
                    }
                }
            }

            // Zero-Knowledge Encrypted Vault Bookmarks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.EnhancedEncryption,
                        contentDescription = null,
                        tint = QuantumEmerald,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "ZERO-KNOWLEDGE ENCRYPTED BOOKMARKS",
                        style = MaterialTheme.typography.labelMedium,
                        color = IceTextSecondary,
                    )
                }
                Text(
                    text = "${bookmarks.size} AES-256",
                    style = MaterialTheme.typography.labelSmall,
                    color = QuantumEmerald,
                )
            }

            if (bookmarks.isEmpty()) {
                Surface(
                    color = CyberPanel.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyberBorder, MaterialTheme.shapes.medium),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Visit any site and tap the bookmark icon in the bar to encrypt and sync it client-side with AES-256-GCM.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IceTextSecondary,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bookmarks.forEach { bm ->
                        Surface(
                            color = CyberPanel,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CyberBorder, MaterialTheme.shapes.small)
                                .clickable { onSearchOrNavigate(bm.url) },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EnhancedEncryption,
                                    contentDescription = null,
                                    tint = QuantumEmerald,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bm.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IceTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = bm.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IceTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete encrypted bookmark",
                                        tint = IceTextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TelemetryTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = CyberPanel,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .border(1.dp, CyberBorder, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = IceTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PublicShieldPill(
    label: String,
    active: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    val tint = if (active) accent else IceTextMuted
    Surface(
        color = CyberPanel,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun QuickNodeChip(
    label: String,
    url: String,
    onNavigate: (String) -> Unit,
) {
    Surface(
        color = DeepCyanContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .border(1.dp, CyberPanelElevated, RoundedCornerShape(10.dp))
            .clickable { onNavigate(url) },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = ElectricCyan,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

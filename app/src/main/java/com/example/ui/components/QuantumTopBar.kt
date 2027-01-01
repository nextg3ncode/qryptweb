package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BrowserTab
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberPanel
import com.example.ui.theme.DeepCrimsonContainer
import com.example.ui.theme.DeepEmeraldContainer
import com.example.ui.theme.DeepVioletContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceTextMuted
import com.example.ui.theme.IceTextPrimary
import com.example.ui.theme.NukeCrimson
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.QuantumEmerald
import com.example.ui.theme.QuantumSlate

@Composable
fun QuantumTopBar(
    activeTab: BrowserTab,
    totalBlockedCount: Int,
    hasMitmAlert: Boolean,
    screenLayersCount: Int,
    onNavigate: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onBookmarkClick: () -> Unit,
    onOpenShield: () -> Unit,
    onOpenWalletClick: () -> Unit,
    onLockGuardClick: () -> Unit,
    onNukeClick: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var inputText by remember(activeTab.tabId, activeTab.url) {
        mutableStateOf(activeTab.url)
    }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab.url, isFocused) {
        if (!isFocused) {
            inputText = activeTab.url
        }
    }

    Surface(
        color = QuantumSlate,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // PQ-TLS & Shield / Anonymity / Explorer Status Pill
                val isAnon = activeTab.isAnonymityTab
                val isExplorer = activeTab.isExplorerTab
                val badgeBg = when {
                    hasMitmAlert -> DeepCrimsonContainer
                    isAnon -> DeepVioletContainer.copy(alpha = 0.85f)
                    isExplorer -> DeepVioletContainer.copy(alpha = 0.65f)
                    else -> DeepEmeraldContainer.copy(alpha = 0.75f)
                }
                val badgeTint = when {
                    hasMitmAlert -> NukeCrimson
                    isAnon -> PlasmaViolet
                    isExplorer -> ElectricCyan
                    else -> QuantumEmerald
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, badgeTint.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenShield)
                        .testTag("omnibar_shield_badge"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = when {
                                isAnon -> Icons.Filled.VisibilityOff
                                isExplorer -> Icons.Filled.AccountBalanceWallet
                                activeTab.isHome -> Icons.Filled.Shield
                                else -> Icons.Filled.Lock
                            },
                            contentDescription = stringResource(R.string.cd_shield),
                            tint = badgeTint,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = when {
                                hasMitmAlert -> "MITM!"
                                isAnon -> "ANON"
                                isExplorer -> "EXP"
                                activeTab.isSharedContainer -> "SHR"
                                else -> totalBlockedCount.toString()
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeTint,
                        )
                    }
                }

                // Compact Sci-Fi OmniBox
                Surface(
                    color = CyberPanel,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .border(
                            width = 1.dp,
                            color = if (isFocused) ElectricCyan else CyberBorder,
                            shape = RoundedCornerShape(12.dp),
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.omnibox_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = IceTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.labelMedium.copy(
                                    color = IceTextPrimary,
                                ),
                                cursorBrush = SolidColor(ElectricCyan),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Search,
                                ),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        onNavigate(inputText)
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { focusState ->
                                        isFocused = focusState.isFocused
                                    }
                                    .testTag("omnibox_input"),
                            )
                        }

                        if (!activeTab.isHome) {
                            IconButton(
                                onClick = onBookmarkClick,
                                modifier = Modifier.testTag("bookmark_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BookmarkAdd,
                                    contentDescription = stringResource(R.string.cd_bookmark),
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = onReloadOrStop,
                                modifier = Modifier.testTag("reload_button"),
                            ) {
                                Icon(
                                    imageVector = if (activeTab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.cd_reload),
                                    tint = IceTextPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else if (inputText.isNotEmpty()) {
                            IconButton(onClick = { inputText = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear address",
                                    tint = IceTextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onOpenWalletClick,
                    modifier = Modifier.testTag("topbar_wallet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = "Open Web3 Wallet Vault",
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Glowing NUKE Action Button (48.dp touch target)
                Surface(
                    color = DeepCrimsonContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, NukeCrimson.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onNukeClick)
                        .testTag("nuke_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_nuke),
                            tint = NukeCrimson,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.nuke_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = NukeCrimson,
                        )
                    }
                }
            }

            if (activeTab.isAnonymityTab) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DeepVioletContainer.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VisibilityOff,
                            contentDescription = null,
                            tint = PlasmaViolet,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "ANONYMITY TAB • $screenLayersCount-LAYER SCREEN GUARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlasmaViolet,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        color = CyberPanel,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, PlasmaViolet.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                            .clickable(onClick = onLockGuardClick)
                            .testTag("topbar_lock_guard_pill"),
                    ) {
                        Text(
                            text = "LOCK GUARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlasmaViolet,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = activeTab.isLoading) {
                LinearProgressIndicator(
                    progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                    color = ElectricCyan,
                    trackColor = CyberPanel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(CyberBorder),
            )
        }
    }
}

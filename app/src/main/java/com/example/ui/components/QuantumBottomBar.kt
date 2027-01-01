package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BrowserTab
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberPanel
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceTextMuted
import com.example.ui.theme.IceTextPrimary
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.QuantumEmerald
import com.example.ui.theme.QuantumSlate

@Composable
fun QuantumBottomBar(
    activeTab: BrowserTab,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenShield: () -> Unit,
) {
    Surface(
        color = QuantumSlate,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(CyberBorder),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = activeTab.canGoBack || !activeTab.isHome,
                    modifier = Modifier.testTag("nav_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = if (activeTab.canGoBack || !activeTab.isHome) IceTextPrimary else IceTextMuted,
                    )
                }

                IconButton(
                    onClick = onForward,
                    enabled = activeTab.canGoForward,
                    modifier = Modifier.testTag("nav_forward_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.cd_forward),
                        tint = if (activeTab.canGoForward) IceTextPrimary else IceTextMuted,
                    )
                }

                IconButton(
                    onClick = onHome,
                    modifier = Modifier.testTag("nav_home_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = stringResource(R.string.cd_home),
                        tint = if (activeTab.isHome) ElectricCyan else IceTextPrimary,
                    )
                }

                // Isolated / Shared / Explorer / Anonymity Tab Switcher Pill (48.dp min touch target)
                val tabBorderColor = when {
                    activeTab.isAnonymityTab -> PlasmaViolet
                    activeTab.isExplorerTab -> QuantumEmerald
                    else -> ElectricCyan
                }
                val tabLabel = when {
                    activeTab.isAnonymityTab -> "ANON"
                    activeTab.isExplorerTab -> "EXP"
                    activeTab.isSharedContainer -> "SHR"
                    else -> "ISO"
                }
                Surface(
                    color = CyberPanel,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, tabBorderColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenTabs)
                        .testTag("tabs_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = tabCount.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = tabBorderColor,
                        )
                        Text(
                            text = tabLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = IceTextPrimary,
                        )
                    }
                }

                IconButton(
                    onClick = onOpenWallet,
                    modifier = Modifier.testTag("bottombar_wallet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = "Open Web3 Wallet",
                        tint = ElectricCyan,
                        modifier = Modifier.size(22.dp),
                    )
                }

                IconButton(
                    onClick = onOpenShield,
                    modifier = Modifier.testTag("shield_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = stringResource(R.string.cd_shield),
                        tint = QuantumEmerald,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

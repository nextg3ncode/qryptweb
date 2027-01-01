package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberPanel
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceTextMuted
import com.example.ui.theme.IceTextPrimary
import com.example.ui.theme.IceTextSecondary
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.QuantumEmerald
import com.example.ui.theme.QuantumSlate
import com.example.ui.theme.VoidObsidian
import com.example.wallet.WalletSecretsDecrypted

@Composable
fun WalletSecretsBackupDialog(
    secrets: WalletSecretsDecrypted,
    onExportEncryptedBackup: (password: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var backupPassword by remember { mutableStateOf("") }
    val copy: (String, String) -> Unit = { label, value ->
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cb?.setPrimaryClip(ClipData.newPlainText(label, value))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = QuantumSlate,
        titleContentColor = ElectricCyan,
        icon = {
            Icon(Icons.Filled.Key, contentDescription = null, tint = ElectricCyan)
        },
        title = {
            Text("Wallet Keys & Encrypted Backup", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Never share these keys. Export an AES-256-GCM password-encrypted backup file for safe recovery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = IceTextSecondary,
                )
                if (secrets.mnemonic.isNotBlank()) {
                    SecretFieldCard("RECOVERY PHRASE", secrets.mnemonic, QuantumEmerald, onCopy = { copy("Seed Phrase", secrets.mnemonic) })
                }
                SecretFieldCard("EVM PRIVATE KEY (HEX)", secrets.evmPrivateKeyHex, ElectricCyan, onCopy = { copy("EVM Private Key", secrets.evmPrivateKeyHex) })
                if (secrets.btcMainnetWif.isNotBlank()) {
                    SecretFieldCard("BTC MAINNET WIF", secrets.btcMainnetWif, IceTextPrimary, onCopy = { copy("BTC Mainnet WIF", secrets.btcMainnetWif) })
                }
                if (secrets.btcTestnetWif.isNotBlank()) {
                    SecretFieldCard("BTC TESTNET WIF", secrets.btcTestnetWif, IceTextSecondary, onCopy = { copy("BTC Testnet WIF", secrets.btcTestnetWif) })
                }
                if (secrets.pqSecretDigest.isNotBlank()) {
                    SecretFieldCard("POST-QUANTUM ANCHOR", secrets.pqSecretDigest, PlasmaViolet, onCopy = { copy("PQ Anchor", secrets.pqSecretDigest) })
                }

                HorizontalDivider(color = CyberBorder)

                OutlinedTextField(
                    value = backupPassword,
                    onValueChange = { backupPassword = it },
                    label = { Text("Backup encryption password (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_backup_password_input"),
                )
                Button(
                    onClick = { onExportEncryptedBackup(backupPassword) },
                    enabled = backupPassword.length >= 6,
                    colors = ButtonDefaults.buttonColors(containerColor = QuantumEmerald, contentColor = VoidObsidian),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_export_encrypted_button"),
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Encrypted Backup (.json)")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ElectricCyan)
            }
        },
    )
}

@Composable
fun ImportEncryptedBackupPasswordDialog(
    onConfirm: (password: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = QuantumSlate,
        titleContentColor = QuantumEmerald,
        title = { Text("Decrypt Wallet Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter the password used when exporting this AES-256-GCM wallet backup file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IceTextSecondary,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Backup Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_import_password_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = password.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = QuantumEmerald, contentColor = VoidObsidian),
                modifier = Modifier.testTag("wallet_import_decrypt_confirm"),
            ) {
                Text("Decrypt & Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = IceTextMuted)
            }
        },
    )
}

@Composable
private fun SecretFieldCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    onCopy: () -> Unit,
) {
    Surface(
        color = CyberPanel,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), MaterialTheme.shapes.small),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
                Text(
                    value,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = IceTextPrimary,
                )
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label", tint = accent, modifier = Modifier.size(16.dp))
            }
        }
    }
}

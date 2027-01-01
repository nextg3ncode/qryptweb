package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.AnonymityScreenGuard
import com.example.security.ScreenGuardStatus
import com.example.ui.theme.CyberPanel
import com.example.ui.theme.DeepCrimsonContainer
import com.example.ui.theme.DeepVioletContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceTextPrimary
import com.example.ui.theme.IceTextSecondary
import com.example.ui.theme.NukeCrimson
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.QuantumEmerald
import com.example.ui.theme.VoidObsidian

private tailrec fun Context?.findActivityForGuard(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityForGuard()
    else -> null
}

/**
 * Full-screen opaque Guard Page Lock Curtain.
 * Obscures all tab contents whenever screen capture, screen recording, external displays,
 * focus loss, or manual tab locking occurs so only the verified owner can view content.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuardPageLockOverlay(
    guardStatus: ScreenGuardStatus,
    screenGuard: AnonymityScreenGuard,
    hasCustomGuardPin: Boolean,
    onUnlockWithPin: (String) -> Boolean,
    onOwnerVerifiedUnlock: () -> Boolean,
    onNukeSession: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivityForGuard() }
    val hasDeviceSecurity = remember(context) {
        screenGuard.canUseBiometricOrDeviceCredential(context)
    }
    var pinInput by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = DeepVioletContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.border(1.dp, PlasmaViolet, RoundedCornerShape(50)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.VisibilityOff,
                        contentDescription = null,
                        tint = PlasmaViolet,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "${guardStatus.activeLayerCount} SCREEN PROTECTION LAYERS ARMED",
                        style = MaterialTheme.typography.labelMedium,
                        color = PlasmaViolet,
                    )
                }
            }

            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(54.dp),
            )

            Text(
                text = stringResource(R.string.guard_lock_title),
                style = MaterialTheme.typography.headlineMedium,
                color = IceTextPrimary,
                textAlign = TextAlign.Center,
            )

            Text(
                text = guardStatus.lockReason ?: stringResource(R.string.guard_lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = if (guardStatus.externalDisplayDetected || guardStatus.screenRecordingDetected) {
                    NukeCrimson
                } else {
                    IceTextSecondary
                },
                textAlign = TextAlign.Center,
            )

            // Active OS-Level Protection Matrix
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GuardLayerPill("FLAG_SECURE", guardStatus.flagSecureActive)
                GuardLayerPill("OVERLAYS BLOCKED", guardStatus.hideOverlayWindowsActive)
                GuardLayerPill("RECENTS SEALED", guardStatus.recentsHiddenActive)
                GuardLayerPill("TAPJACK FILTER", guardStatus.touchObscureFilterActive)
                GuardLayerPill("DISPLAY SENTINEL", !guardStatus.externalDisplayDetected)
                GuardLayerPill("RECORD GUARD", !guardStatus.screenRecordingDetected)
            }

            if (guardStatus.externalDisplayDetected || guardStatus.screenRecordingDetected) {
                Surface(
                    color = DeepCrimsonContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NukeCrimson, MaterialTheme.shapes.medium),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = NukeCrimson,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (guardStatus.screenRecordingDetected) {
                                "External screen recording is active. Stop recording to view tab content."
                            } else {
                                "External or virtual screenshare display connected: ${guardStatus.externalDisplayNames.joinToString()}."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = IceTextPrimary,
                        )
                    }
                }
            }

            feedbackMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = NukeCrimson,
                    textAlign = TextAlign.Center,
                )
            }

            if (hasCustomGuardPin) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it },
                    label = { Text("Owner Guard PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guard_pin_input"),
                )
                Button(
                    onClick = {
                        val ok = onUnlockWithPin(pinInput)
                        if (!ok) {
                            feedbackMessage = "Invalid Guard PIN or external capture still active"
                        }
                        pinInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = VoidObsidian,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("guard_pin_unlock_button"),
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("VERIFY GUARD PIN")
                }
            }

            if (hasDeviceSecurity && activity != null) {
                Button(
                    onClick = {
                        screenGuard.authenticateOwner(
                            activity = activity,
                            onSuccess = {
                                val unsealed = onOwnerVerifiedUnlock()
                                if (!unsealed) {
                                    feedbackMessage = "Stop external screen recording or screenshare first"
                                }
                            },
                            onError = { err -> feedbackMessage = err },
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = QuantumEmerald,
                        contentColor = VoidObsidian,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("guard_biometric_unlock_button"),
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.guard_unlock_owner))
                }
            } else if (!hasCustomGuardPin) {
                Button(
                    onClick = {
                        val unsealed = onOwnerVerifiedUnlock()
                        if (!unsealed) {
                            feedbackMessage = "External screen recording or screenshare is still active"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = VoidObsidian,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("guard_owner_verify_button"),
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("OWNER VERIFY & UNSEAL TAB")
                }
            }

            OutlinedButton(
                onClick = onNukeSession,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guard_nuke_button"),
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = NukeCrimson, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("NUKE ALL LOGS & TABS", color = NukeCrimson)
            }
        }
    }
}

@Composable
private fun GuardLayerPill(
    label: String,
    isActive: Boolean,
) {
    val accent = if (isActive) QuantumEmerald else NukeCrimson
    Surface(
        color = CyberPanel,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
    ) {
        Text(
            text = if (isActive) "$label: ON" else "$label: ALERT",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

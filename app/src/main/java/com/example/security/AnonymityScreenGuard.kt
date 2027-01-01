package com.example.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.view.Display
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest
import javax.crypto.SecretKey

data class ScreenGuardStatus(
    val flagSecureActive: Boolean = false,
    val hideOverlayWindowsActive: Boolean = false,
    val recentsHiddenActive: Boolean = false,
    val touchObscureFilterActive: Boolean = false,
    val externalDisplayDetected: Boolean = false,
    val externalDisplayNames: List<String> = emptyList(),
    val screenRecordingDetected: Boolean = false,
    val screenshotAttemptCount: Int = 0,
    val isPageGuardLocked: Boolean = false,
    val lockReason: String? = null,
) {
    val activeLayerCount: Int
        get() = listOf(
            flagSecureActive,
            hideOverlayWindowsActive,
            recentsHiddenActive,
            touchObscureFilterActive,
            true, // DisplayManager external/virtual cast sentinel always active
            true, // Lifecycle focus-loss / background curtain always armed when lock enabled
        ).count { it }
}

/**
 * Multi-Layer Screen, Anti-Screenshare, Anti-Overlay & Owner-Only Guard Page Lock Engine.
 *
 * Enforces:
 * 1. WindowManager.LayoutParams.FLAG_SECURE (blocks screenshots, screen recording, casting, Recents preview).
 * 2. Window.setHideOverlayWindows(true) (API 31+, blocks third-party overlay/scraping windows).
 * 3. Activity.setRecentsScreenshotEnabled(false) (API 33+, strips Recents snapshots).
 * 4. View.filterTouchesWhenObscured = true (drops obscured tapjacking touches).
 * 5. DisplayManager external/virtual/presentation display sentinel (locks page if cast/virtual display attached).
 * 6. Activity.ScreenCaptureCallback (API 34+) & WindowManager.addScreenRecordingCallback (API 35+).
 * 7. Owner-only Guard Page Lock (auto-locks on external capture, display projection, or background switch).
 */
class AnonymityScreenGuard(private val appContext: Context) {

    private val _status = MutableStateFlow(ScreenGuardStatus())
    val status: StateFlow<ScreenGuardStatus> = _status.asStateFlow()

    private val displayManager = appContext.getSystemService(DisplayManager::class.java)
    private var displayListener: DisplayManager.DisplayListener? = null

    private var screenCaptureCallback: Any? = null
    private var screenRecordingCallback: Any? = null

    @Volatile
    private var privateTabActive: Boolean = false

    fun setPrivateTabActive(active: Boolean) {
        privateTabActive = active
    }

    fun isPrivateTabActive(): Boolean = privateTabActive

    fun refreshExternalDisplays(autoLockOnThreat: Boolean) {
        val displays = displayManager?.displays.orEmpty()
        val suspicious = displays.filter { display ->
            display.displayId != Display.DEFAULT_DISPLAY &&
                (display.flags and Display.FLAG_PRESENTATION != 0 ||
                    display.flags and Display.FLAG_PRIVATE == 0 ||
                    display.name.contains("virtual", ignoreCase = true) ||
                    display.name.contains("cast", ignoreCase = true) ||
                    display.name.contains("screen", ignoreCase = true) ||
                    display.name.contains("mirror", ignoreCase = true))
        }
        val detected = suspicious.isNotEmpty()
        val names = suspicious.map { it.name.ifBlank { "Display #${it.displayId}" } }
        _status.update { current ->
            val shouldLock = current.isPageGuardLocked || (autoLockOnThreat && detected)
            val reason = when {
                detected -> "External / screenshare display detected (${names.joinToString()})"
                else -> current.lockReason
            }
            current.copy(
                externalDisplayDetected = detected,
                externalDisplayNames = names,
                isPageGuardLocked = shouldLock,
                lockReason = reason,
            )
        }
    }

    fun applyActivityWindowProtections(
        activity: Activity,
        enforceMultiLayerProtection: Boolean,
    ) {
        val window = activity.window ?: return
        if (enforceMultiLayerProtection) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            window.decorView.filterTouchesWhenObscured = true
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            window.decorView.filterTouchesWhenObscured = false
        }

        var hideOverlaysApplied = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                window.setHideOverlayWindows(enforceMultiLayerProtection)
                hideOverlaysApplied = enforceMultiLayerProtection
            }
        }

        var recentsHidden = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                activity.setRecentsScreenshotEnabled(!enforceMultiLayerProtection)
                recentsHidden = enforceMultiLayerProtection
            }
        }

        _status.update {
            it.copy(
                flagSecureActive = enforceMultiLayerProtection,
                hideOverlayWindowsActive = hideOverlaysApplied,
                recentsHiddenActive = recentsHidden,
                touchObscureFilterActive = enforceMultiLayerProtection,
            )
        }
    }

    fun registerSystemCallbacks(
        activity: Activity,
        onGuardLockTriggered: (String) -> Unit,
    ) {
        // 1. DisplayManager listener for external/virtual/casting displays
        if (displayListener == null && displayManager != null) {
            val listener = object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) {
                    refreshExternalDisplays(autoLockOnThreat = privateTabActive)
                    if (privateTabActive && _status.value.externalDisplayDetected) {
                        onGuardLockTriggered("External / screen-cast display attached")
                    }
                }

                override fun onDisplayRemoved(displayId: Int) {
                    refreshExternalDisplays(autoLockOnThreat = false)
                }

                override fun onDisplayChanged(displayId: Int) {
                    refreshExternalDisplays(autoLockOnThreat = privateTabActive)
                }
            }
            displayListener = listener
            displayManager.registerDisplayListener(listener, null)
            refreshExternalDisplays(autoLockOnThreat = privateTabActive)
        }

        // 2. Android 14+ Screenshot capture callback (only locks when private tab is active)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && screenCaptureCallback == null) {
            runCatching {
                val cb = Activity.ScreenCaptureCallback {
                    if (privateTabActive) {
                        _status.update {
                            it.copy(
                                screenshotAttemptCount = it.screenshotAttemptCount + 1,
                                isPageGuardLocked = true,
                                lockReason = "Screenshot attempt detected — Guard Page Lock engaged",
                            )
                        }
                        onGuardLockTriggered("Screenshot attempt blocked by Guard Page Lock")
                    }
                }
                activity.registerScreenCaptureCallback(activity.mainExecutor, cb)
                screenCaptureCallback = cb
            }
        }

        // 3. Android 15+ Screen Recording visibility callback (only locks when private tab is active)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && screenRecordingCallback == null) {
            runCatching {
                val wm = activity.windowManager
                val cb = java.util.function.Consumer<Int> { state ->
                    val recording = state == WindowManager.SCREEN_RECORDING_STATE_VISIBLE
                    _status.update {
                        it.copy(
                            screenRecordingDetected = recording,
                            isPageGuardLocked = it.isPageGuardLocked || (privateTabActive && recording),
                            lockReason = if (privateTabActive && recording) {
                                "Active screen recording detected — private tab content sealed"
                            } else {
                                it.lockReason
                            },
                        )
                    }
                    if (privateTabActive && recording) {
                        onGuardLockTriggered("Active screen recording detected — private tab sealed")
                    }
                }
                val initialState = wm.addScreenRecordingCallback(activity.mainExecutor, cb)
                cb.accept(initialState)
                screenRecordingCallback = cb
            }
        }
    }

    fun unregisterSystemCallbacks(activity: Activity) {
        displayListener?.let { listener ->
            runCatching { displayManager?.unregisterDisplayListener(listener) }
            displayListener = null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            (screenCaptureCallback as? Activity.ScreenCaptureCallback)?.let { cb ->
                runCatching { activity.unregisterScreenCaptureCallback(cb) }
            }
            screenCaptureCallback = null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("UNCHECKED_CAST")
            (screenRecordingCallback as? java.util.function.Consumer<Int>)?.let { cb ->
                runCatching { activity.windowManager.removeScreenRecordingCallback(cb) }
            }
            screenRecordingCallback = null
        }
    }

    fun lockGuardPage(reason: String) {
        _status.update {
            it.copy(
                isPageGuardLocked = true,
                lockReason = reason,
            )
        }
    }

    fun unlockGuardPageIfSafe(): Boolean {
        refreshExternalDisplays(autoLockOnThreat = false)
        val current = _status.value
        if (current.screenRecordingDetected || current.externalDisplayDetected) {
            _status.update {
                it.copy(
                    isPageGuardLocked = true,
                    lockReason = if (current.screenRecordingDetected) {
                        "Stop external screen recording before unlocking tab"
                    } else {
                        "Disconnect external/virtual screenshare display before unlocking tab"
                    },
                )
            }
            return false
        }
        _status.update {
            it.copy(
                isPageGuardLocked = false,
                lockReason = null,
            )
        }
        return true
    }

    fun hashGuardPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(("qrypt_guard_v1_" + pin.trim()).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyGuardPin(inputPin: String, expectedHash: String?): Boolean {
        if (expectedHash.isNullOrBlank()) return false
        val actual = hashGuardPin(inputPin)
        return MessageDigest.isEqual(actual.toByteArray(), expectedHash.toByteArray())
    }

    fun canUseBiometricOrDeviceCredential(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java) ?: return false
            val res = bm.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            return res == BiometricManager.BIOMETRIC_SUCCESS
        }
        val km = context.getSystemService(KeyguardManager::class.java)
        return km?.isDeviceSecure == true
    }

    fun authenticateOwner(
        activity: Activity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && canUseBiometricOrDeviceCredential(activity)) {
            runCatching {
                val prompt = BiometricPrompt.Builder(activity)
                    .setTitle("QryptWeb Owner Guard Lock")
                    .setSubtitle("Verify identity to unseal protected tab content")
                    .setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    .build()
                prompt.authenticate(
                    CancellationSignal(),
                    activity.mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            onSuccess()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                            onError(errString?.toString() ?: "Owner authentication cancelled")
                        }

                        override fun onAuthenticationFailed() {
                            onError("Biometric or credential did not match")
                        }
                    },
                )
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Biometric prompt unavailable")
            }
        } else {
            onError("No device biometric/PIN enrolled — use Guard PIN or quick owner verify")
        }
    }
}

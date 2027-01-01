package com.example.security

import android.content.Context
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import com.example.crypto.QuantumNetworkGuard
import com.example.crypto.ZeroKnowledgeVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class NukeSummary(
    val tabsPurged: Int,
    val containersWiped: Int,
    val trackersErased: Int,
    val completedAtMillis: Long = System.currentTimeMillis(),
)

/**
 * Forensic Nuclear Wipe Protocol.
 *
 * Clears WebView caches, history, form data, SSL preferences, WebStorage, WebViewDatabase,
 * all isolated cookie containers, AdBlock telemetry registers, ephemeral session keys, and
 * disk cache directories.
 */
class NukeProtocol(
    private val context: Context,
    private val cookieContainerManager: CookieContainerManager,
    private val adBlockEngine: AdBlockEngine,
    private val zeroKnowledgeVault: ZeroKnowledgeVault,
    private val networkGuard: QuantumNetworkGuard,
) {
    suspend fun execute(
        activeWebViews: Collection<WebView>,
        tabCount: Int,
    ): NukeSummary {
        val trackersErased = adBlockEngine.getTotalBlockedAds() + adBlockEngine.getTotalBlockedTrackers()

        withContext(Dispatchers.Main) {
            activeWebViews.forEach { webView ->
                runCatching {
                    webView.stopLoading()
                    webView.clearHistory()
                    webView.clearFormData()
                    webView.clearSslPreferences()
                    webView.clearCache(true)
                    webView.loadUrl("about:blank")
                    webView.destroy()
                }
            }
            runCatching { WebStorage.getInstance().deleteAllData() }
            runCatching {
                @Suppress("DEPRECATION")
                WebViewDatabase.getInstance(context).apply {
                    clearHttpAuthUsernamePassword()
                    clearFormData()
                }
            }
            cookieContainerManager.wipeAllContainers()
        }

        adBlockEngine.resetTelemetry()
        zeroKnowledgeVault.wipeAndRotateSessionKeys()
        networkGuard.wipeAllState()

        withContext(Dispatchers.IO) {
            scrubDirectory(context.cacheDir)
            val webViewDir = File(context.applicationInfo.dataDir, "app_webview")
            if (webViewDir.exists()) {
                listOf("Cache", "Code Cache", "GPUCache", "Service Worker", "Session Storage", "Local Storage", "IndexedDB")
                    .forEach { sub -> scrubDirectory(File(webViewDir, sub)) }
                File(webViewDir, "Cookies").takeIf { it.exists() }?.delete()
                File(webViewDir, "Cookies-journal").takeIf { it.exists() }?.delete()
            }
        }

        return NukeSummary(
            tabsPurged = tabCount,
            containersWiped = tabCount,
            trackersErased = trackersErased,
        )
    }

    private fun scrubDirectory(dir: File) {
        if (!dir.exists()) return
        runCatching {
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    scrubDirectory(child)
                }
                child.delete()
            }
        }
    }
}

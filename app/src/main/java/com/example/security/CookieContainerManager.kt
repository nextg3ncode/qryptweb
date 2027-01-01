package com.example.security

import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import java.util.concurrent.ConcurrentHashMap

/**
 * Per-Tab & Per-Origin Ephemeral Cookie Container Manager.
 *
 * Isolates cookies between browser tabs and blocks third-party cookies unconditionally.
 * When switching tabs, flushes the process-global WebView CookieManager and restores only
 * the target tab's isolated origin-scoped cookies from volatile RAM.
 */
class CookieContainerManager {

    // containerId -> (originHost -> list of raw Set-Cookie strings)
    private val containers = ConcurrentHashMap<String, ConcurrentHashMap<String, List<String>>>()

    @Volatile
    private var activeContainerId: String? = null

    fun configureWebViewCookies(
        webView: WebView,
        isolationEnabled: Boolean,
        disableCookies: Boolean = false,
    ) {
        val cm = CookieManager.getInstance()
        if (disableCookies) {
            cm.setAcceptCookie(false)
            cm.setAcceptThirdPartyCookies(webView, false)
            cm.removeAllCookies(null)
            cm.removeSessionCookies(null)
            cm.flush()
        } else {
            cm.setAcceptCookie(true)
            // Unconditionally block third-party cross-site cookies
            cm.setAcceptThirdPartyCookies(webView, false)
        }
    }

    /**
     * Captures cookies for the outgoing tab's origins, flushes CookieManager, and restores
     * only the incoming tab's isolated cookies.
     */
    fun activateContainer(
        incomingContainerId: String,
        knownUrlsForIncoming: List<String>,
        outgoingUrls: List<String>,
        isolationEnabled: Boolean,
        disableCookiesForIncoming: Boolean = false,
    ) {
        val cm = CookieManager.getInstance()
        val previous = activeContainerId

        // When both tabs participate in the same shared isolation container, keep learned cookies live
        if (!disableCookiesForIncoming && previous != null && previous == incomingContainerId) {
            if (isolationEnabled && incomingContainerId == SHARED_POOL_CONTAINER_ID) {
                snapshotContainerCookies(incomingContainerId, outgoingUrls, cm)
            }
            activeContainerId = incomingContainerId
            return
        }

        if ((isolationEnabled || disableCookiesForIncoming) && previous != null && previous != incomingContainerId) {
            snapshotContainerCookies(previous, outgoingUrls, cm)
            cm.removeAllCookies(null)
            cm.removeSessionCookies(null)
            cm.flush()

            if (!disableCookiesForIncoming) {
                val incomingMap = containers[incomingContainerId]
                if (incomingMap != null) {
                    val urlsToRestore = (knownUrlsForIncoming + incomingMap.keys).distinct()
                    for (url in urlsToRestore) {
                        val host = extractOriginKey(url) ?: continue
                        val cookies = incomingMap[host].orEmpty()
                        cookies.forEach { cookieHeader ->
                            cm.setCookie(host, cookieHeader)
                        }
                    }
                    cm.flush()
                }
            }
        }
        activeContainerId = incomingContainerId
    }

    /**
     * Pure-RAM helper to record/learn origin cookies directly (used by WebView and unit tests).
     */
    fun recordOriginCookiesDirect(containerId: String, url: String, cookies: List<String>) {
        if (containerId.isBlank() || cookies.isEmpty()) return
        val host = extractOriginKey(url) ?: return
        val containerMap = containers.getOrPut(containerId) { ConcurrentHashMap() }
        val existing = containerMap[host].orEmpty()
        containerMap[host] = (existing + cookies).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun getLearnedCookies(containerId: String, url: String): List<String> {
        val host = extractOriginKey(url) ?: return emptyList()
        return containers[containerId]?.get(host).orEmpty()
    }

    /**
     * Merges learned cookies from an isolated tab into the shared isolation pool
     * so other tabs participating in Share Isolation Mode can reuse them.
     */
    fun mergeContainerIntoSharedPool(sourceContainerId: String) {
        if (sourceContainerId == SHARED_POOL_CONTAINER_ID) return
        val source = containers[sourceContainerId] ?: return
        val shared = containers.getOrPut(SHARED_POOL_CONTAINER_ID) { ConcurrentHashMap() }
        source.forEach { (origin, cookies) ->
            val current = shared[origin].orEmpty()
            shared[origin] = (current + cookies).distinct()
        }
    }

    fun getSharedPoolOriginCount(): Int = containers[SHARED_POOL_CONTAINER_ID]?.size ?: 0

    fun recordCurrentPageCookies(containerId: String, url: String) {
        val host = extractOriginKey(url) ?: return
        val cm = CookieManager.getInstance()
        val raw = cm.getCookie(url) ?: return
        val parts = raw.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return

        val containerMap = containers.getOrPut(containerId) { ConcurrentHashMap() }
        containerMap[host] = parts
    }

    fun getOriginCountForContainer(containerId: String): Int {
        return containers[containerId]?.size ?: 0
    }

    fun destroyContainer(containerId: String) {
        // Never destroy the shared pool when closing a single tab that participated in it
        if (containerId == SHARED_POOL_CONTAINER_ID) return
        containers.remove(containerId)
        if (activeContainerId == containerId) {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
            activeContainerId = null
        }
    }

    fun wipeAllContainers() {
        containers.clear()
        activeContainerId = null
        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        cm.removeSessionCookies(null)
        cm.flush()
    }

    private fun snapshotContainerCookies(
        containerId: String,
        urls: List<String>,
        cm: CookieManager,
    ) {
        val containerMap = containers.getOrPut(containerId) { ConcurrentHashMap() }
        for (url in urls) {
            val host = extractOriginKey(url) ?: continue
            val raw = cm.getCookie(url)
            if (!raw.isNullOrBlank()) {
                val fresh = raw.split(";").map { it.trim() }.filter { it.isNotEmpty() }
                val merged = (containerMap[host].orEmpty() + fresh).distinct()
                containerMap[host] = merged
            }
        }
    }

    private fun extractOriginKey(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        return "$scheme://$host"
    }

    companion object {
        const val SHARED_POOL_CONTAINER_ID = "shared_pool"
    }
}

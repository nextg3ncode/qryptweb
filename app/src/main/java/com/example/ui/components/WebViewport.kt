package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.BrowserTab
import com.example.data.VaultProfile
import com.example.ui.BrowserViewModel

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewport(
    tab: BrowserTab,
    profile: VaultProfile,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    key(tab.tabId) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                val existing = viewModel.getRegisteredWebView(tab.tabId)
                if (existing != null) {
                    (existing.parent as? ViewGroup)?.removeView(existing)
                    applyHardenedSettings(existing, tab, profile, viewModel)
                    existing
                } else {
                    WebView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(0xFF04070F.toInt())
                        filterTouchesWhenObscured = tab.isAnonymityTab && profile.screenShieldEnabled
                        applyHardenedSettings(this, tab, profile, viewModel)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                viewModel.updateTabPageState(
                                    tabId = tab.tabId,
                                    progress = newProgress,
                                    isLoading = newProgress < 100,
                                )
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                viewModel.updateTabPageState(
                                    tabId = tab.tabId,
                                    title = title,
                                )
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                if (request == null) {
                                    return null
                                }
                                val reqUrl = request.url.toString()
                                if (profile.httpsOnlyEnabled && profile.antiMitmGuardEnabled &&
                                    !request.isForMainFrame && reqUrl.startsWith("http://", ignoreCase = true)
                                ) {
                                    val host = request.url.host.orEmpty()
                                    viewModel.recordMitmDowngradeBlocked(host)
                                    return viewModel.adBlockEngine.emptyBlockedResponse()
                                }
                                if (!profile.adBlockEnabled) {
                                    return super.shouldInterceptRequest(view, request)
                                }
                                val result = viewModel.adBlockEngine.evaluateRequest(
                                    url = reqUrl,
                                    isMainFrame = request.isForMainFrame,
                                )
                                if (result.blocked) {
                                    viewModel.recordBlockedInTab(
                                        tabId = tab.tabId,
                                        isAd = result.category != "TRACKER",
                                    )
                                    return viewModel.adBlockEngine.emptyBlockedResponse()
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val rawUrl = request?.url?.toString() ?: return false
                                val lower = rawUrl.lowercase()
                                if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
                                    return true
                                }
                                val cleanUrl = viewModel.adBlockEngine.stripTrackingParams(rawUrl)
                                val upgraded = if (profile.httpsOnlyEnabled && cleanUrl.startsWith("http://")) {
                                    if (profile.antiMitmGuardEnabled && request?.isRedirect == true) {
                                        viewModel.recordMitmDowngradeBlocked(request.url?.host.orEmpty())
                                    }
                                    "https://" + cleanUrl.removePrefix("http://")
                                } else {
                                    cleanUrl
                                }
                                if (upgraded != rawUrl) {
                                    view?.loadUrl(upgraded)
                                    return true
                                }
                                return false
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?,
                            ) {
                                handler?.cancel()
                                val failingHost = runCatching {
                                    java.net.URI(error?.url ?: view?.url.orEmpty()).host.orEmpty()
                                }.getOrDefault("")
                                viewModel.recordMitmSslBlocked(failingHost, error)
                                view?.stopLoading()
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                viewModel.updateTabPageState(
                                    tabId = tab.tabId,
                                    url = url,
                                    isLoading = true,
                                    canGoBack = view?.canGoBack(),
                                    canGoForward = view?.canGoForward(),
                                )
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                val strictMode = tab.isAnonymityTab
                                val shieldScript = viewModel.adBlockEngine.buildPrivacyInjectionScript(
                                    adBlockEnabled = profile.adBlockEnabled,
                                    darkModeWebEnabled = profile.darkModeWebEnabled,
                                    httpsOnlyEnabled = profile.httpsOnlyEnabled,
                                    strictAnonymity = strictMode,
                                    webRtcShieldEnabled = profile.webRtcShieldEnabled || strictMode,
                                    antiFingerprintEnabled = profile.antiFingerprintEnabled || strictMode,
                                    popupBlockEnabled = profile.popupBlockEnabled || strictMode,
                                    gpcHeaderEnabled = profile.gpcHeaderEnabled || strictMode,
                                )
                                view?.evaluateJavascript(shieldScript, null)
                                viewModel.updateTabPageState(
                                    tabId = tab.tabId,
                                    url = url,
                                    title = view?.title,
                                    isLoading = false,
                                    progress = 100,
                                    canGoBack = view?.canGoBack(),
                                    canGoForward = view?.canGoForward(),
                                )
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                viewModel.recoverCrashedWebView(tab.tabId)
                                return true
                            }
                        }

                        viewModel.registerWebView(tab.tabId, this)
                        if (tab.url.isNotBlank()) {
                            val headers = if (profile.gpcHeaderEnabled) {
                                mapOf("DNT" to "1", "Sec-GPC" to "1")
                            } else emptyMap()
                            loadUrl(tab.url, headers)
                        }
                    }
                }
            },
            update = { webView ->
                applyHardenedSettings(webView, tab, profile, viewModel)
                if (tab.url.isNotBlank() && webView.url.isNullOrBlank()) {
                    val headers = if (profile.gpcHeaderEnabled) {
                        mapOf("DNT" to "1", "Sec-GPC" to "1")
                    } else emptyMap()
                    webView.loadUrl(tab.url, headers)
                }
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun applyHardenedSettings(
    webView: WebView,
    tab: BrowserTab,
    profile: VaultProfile,
    viewModel: BrowserViewModel,
) {
    // Scope touch-obscure / screen shield strictly to private/anonymity tabs (OFF on Public & Explorer tabs)
    webView.filterTouchesWhenObscured = tab.isAnonymityTab && profile.screenShieldEnabled
    val zeroCookie = tab.isZeroCookieWalletTab
    viewModel.cookieContainerManager.configureWebViewCookies(
        webView = webView,
        isolationEnabled = profile.cookieIsolationEnabled || tab.isAnonymityTab || zeroCookie,
        disableCookies = zeroCookie,
    )
    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = !tab.isAnonymityTab && !zeroCookie
        @Suppress("DEPRECATION")
        databaseEnabled = false
        @Suppress("DEPRECATION")
        saveFormData = false
        @Suppress("DEPRECATION")
        savePassword = false
        allowFileAccess = false
        allowContentAccess = false
        @Suppress("DEPRECATION")
        allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        allowUniversalAccessFromFileURLs = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        setGeolocationEnabled(false)
        mediaPlaybackRequiresUserGesture = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        cacheMode = if (profile.compactMemoryEnabled || tab.isAnonymityTab) {
            WebSettings.LOAD_NO_CACHE
        } else {
            WebSettings.LOAD_DEFAULT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            safeBrowsingEnabled = true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isAlgorithmicDarkeningAllowed = profile.darkModeWebEnabled
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            forceDark = if (profile.darkModeWebEnabled) WebSettings.FORCE_DARK_ON else WebSettings.FORCE_DARK_OFF
        }
    }
}

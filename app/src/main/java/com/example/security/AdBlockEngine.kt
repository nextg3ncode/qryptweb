package com.example.security

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class BlockedEvent(
    val host: String,
    val category: String,
    val timestampMillis: Long = System.currentTimeMillis(),
)

/**
 * Built-in zero-allocation Ad, Tracker, Telemetry, and Cryptominer Filter Engine.
 * Intercepts subresource requests in WebViewClient and strips tracking query parameters.
 */
class AdBlockEngine {

    private val totalBlockedAds = AtomicInteger(0)
    private val totalBlockedTrackers = AtomicInteger(0)
    private val recentBlocked = ConcurrentHashMap<String, BlockedEvent>()

    fun getTotalBlockedAds(): Int = totalBlockedAds.get()
    fun getTotalBlockedTrackers(): Int = totalBlockedTrackers.get()

    fun getRecentBlockedEvents(): List<BlockedEvent> {
        return recentBlocked.values
            .sortedByDescending { it.timestampMillis }
            .take(25)
    }

    fun resetTelemetry() {
        totalBlockedAds.set(0)
        totalBlockedTrackers.set(0)
        recentBlocked.clear()
    }

    fun stripTrackingParams(rawUrl: String): String {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return rawUrl
        if (uri.queryParameterNames.isEmpty()) return rawUrl
        val hasTrackerParam = uri.queryParameterNames.any { key ->
            key in TRACKING_QUERY_PARAMS || key.startsWith("utm_")
        }
        if (!hasTrackerParam) return rawUrl

        val builder = uri.buildUpon().clearQuery()
        for (name in uri.queryParameterNames) {
            if (name !in TRACKING_QUERY_PARAMS && !name.startsWith("utm_")) {
                uri.getQueryParameters(name).forEach { value ->
                    builder.appendQueryParameter(name, value)
                }
            }
        }
        return builder.build().toString()
    }

    /**
     * Evaluates whether a request URL should be blocked.
     * Returns empty 204 WebResourceResponse when blocked, or null to allow.
     */
    fun evaluateRequest(url: String, isMainFrame: Boolean): BlockResult {
        if (isMainFrame) return BlockResult(blocked = false, category = null, host = "")
        val uri = runCatching { Uri.parse(url) }.getOrNull()
            ?: return BlockResult(blocked = false, category = null, host = "")
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return BlockResult(blocked = false, category = null, host = "")

        // Never block Startpage search core assets
        if (host == "startpage.com" || host.endsWith(".startpage.com")) {
            return BlockResult(blocked = false, category = null, host = host)
        }

        if (matchesDomainSet(host, AD_HOSTS)) {
            totalBlockedAds.incrementAndGet()
            recentBlocked[host] = BlockedEvent(host = host, category = "AD-NET")
            return BlockResult(blocked = true, category = "AD-NET", host = host)
        }

        if (matchesDomainSet(host, TRACKER_HOSTS)) {
            totalBlockedTrackers.incrementAndGet()
            recentBlocked[host] = BlockedEvent(host = host, category = "TRACKER")
            return BlockResult(blocked = true, category = "TRACKER", host = host)
        }

        val pathAndQuery = (uri.encodedPath.orEmpty() + "?" + uri.encodedQuery.orEmpty()).lowercase()
        if (BLOCKED_PATH_FRAGMENTS.any { pathAndQuery.contains(it) }) {
            totalBlockedAds.incrementAndGet()
            recentBlocked[host] = BlockedEvent(host = host, category = "BEACON")
            return BlockResult(blocked = true, category = "BEACON", host = host)
        }

        return BlockResult(blocked = false, category = null, host = host)
    }

    fun emptyBlockedResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "utf-8",
            204,
            "Blocked by QryptWeb Shield",
            mapOf("X-QryptWeb-Shield" to "blocked"),
            ByteArrayInputStream(ByteArray(0)),
        )
    }

    /**
     * Lightweight cosmetic ad-hiding + public-tab anti-fingerprinting, WebRTC leak shield,
     * Global Privacy Control, no-referrer, popup guard, strict CSP, and dark-mode CSS script.
     * Note: Zero screen-share blocking occurs here — safe for Public / Main tabs.
     */
    fun buildPrivacyInjectionScript(
        adBlockEnabled: Boolean,
        darkModeWebEnabled: Boolean,
        httpsOnlyEnabled: Boolean = true,
        strictAnonymity: Boolean = false,
        webRtcShieldEnabled: Boolean = true,
        antiFingerprintEnabled: Boolean = true,
        popupBlockEnabled: Boolean = true,
        gpcHeaderEnabled: Boolean = true,
    ): String {
        val sb = StringBuilder()
        sb.append("(function(){try{")
        // Block beacon exfiltration & reduce tracking surface
        sb.append("if(navigator.sendBeacon){navigator.sendBeacon=function(){return true;};}")
        sb.append("try{Object.defineProperty(navigator,'doNotTrack',{get:function(){return '1';}});}catch(e){}")

        if (gpcHeaderEnabled) {
            sb.append("try{Object.defineProperty(navigator,'globalPrivacyControl',{get:function(){return true;}});}catch(e){}")
            sb.append(
                """
                if(!document.getElementById('qrypt-no-referrer')){
                  var rm=document.createElement('meta');
                  rm.id='qrypt-no-referrer';
                  rm.name='referrer';
                  rm.content='no-referrer';
                  (document.head||document.documentElement).appendChild(rm);
                }
                """.trimIndent()
            )
        }

        // Prevent WebRTC STUN/TURN from leaking real IP address
        if (strictAnonymity || webRtcShieldEnabled) {
            sb.append(
                """
                window.RTCPeerConnection=undefined;
                window.webkitRTCPeerConnection=undefined;
                window.mozRTCPeerConnection=undefined;
                window.RTCDataChannel=undefined;
                """.trimIndent()
            )
        }

        // Anti-fingerprinting shield for BOTH Public and Private tabs (no screenshare block)
        if (strictAnonymity || antiFingerprintEnabled) {
            sb.append(
                """
                if(navigator.getBattery){navigator.getBattery=function(){return Promise.reject();};}
                try{Object.defineProperty(navigator,'webdriver',{get:function(){return false;}});}catch(e){}
                try{Object.defineProperty(navigator,'hardwareConcurrency',{get:function(){return 2;}});}catch(e){}
                try{Object.defineProperty(navigator,'deviceMemory',{get:function(){return 4;}});}catch(e){}
                try{Object.defineProperty(navigator,'languages',{get:function(){return ['en-US','en'];}});}catch(e){}
                if(!window.__qryptFpPatched){
                  window.__qryptFpPatched=true;
                  var origToDataURL=HTMLCanvasElement.prototype.toDataURL;
                  if(origToDataURL){
                    HTMLCanvasElement.prototype.toDataURL=function(){
                      try{
                        var ctx=this.getContext&&this.getContext('2d');
                        if(ctx&&this.width>0&&this.height>0){
                          var img=ctx.getImageData(0,0,1,1);
                          img.data[0]=(img.data[0]^1)&255;
                          ctx.putImageData(img,0,0);
                        }
                      }catch(e){}
                      return origToDataURL.apply(this,arguments);
                    };
                  }
                  if(window.WebGLRenderingContext){
                    var origGetParam=WebGLRenderingContext.prototype.getParameter;
                    WebGLRenderingContext.prototype.getParameter=function(p){
                      if(p===37445)return 'QryptWeb Privacy Renderer';
                      if(p===37446)return 'Generic GPU';
                      return origGetParam.apply(this,arguments);
                    };
                  }
                }
                """.trimIndent()
            )
        }

        if (strictAnonymity) {
            sb.append("try{Object.defineProperty(document,'referrer',{get:function(){return '';}});}catch(e){}")
        }

        if (popupBlockEnabled) {
            sb.append(
                """
                if(!window.__qryptPopupGuarded){
                  window.__qryptPopupGuarded=true;
                  var origOpen=window.open;
                  window.open=function(u){
                    if(!navigator.userActivation||!navigator.userActivation.isActive){return null;}
                    if(typeof u==='string'&&/^(javascript|data|file|intent):/i.test(u.trim())){return null;}
                    return origOpen?origOpen.apply(this,arguments):null;
                  };
                }
                """.trimIndent()
            )
        }

        if (httpsOnlyEnabled) {
            sb.append(
                """
                if(!document.getElementById('qrypt-csp-https')){
                  var m=document.createElement('meta');
                  m.id='qrypt-csp-https';
                  m.httpEquiv='Content-Security-Policy';
                  m.content='upgrade-insecure-requests; block-all-mixed-content';
                  (document.head||document.documentElement).appendChild(m);
                }
                """.trimIndent()
            )
        }

        if (adBlockEnabled) {
            sb.append(
                """
                var adSel = 'ins.adsbygoogle,[id^="google_ads"],[id*="taboola"],[id*="outbrain"],.ad-banner,.ad-slot,.sponsored-post,iframe[src*="doubleclick"],iframe[src*="googlesyndication"]';
                var hideAds = function(){
                  document.querySelectorAll(adSel).forEach(function(el){
                    el.style.setProperty('display','none','important');
                  });
                };
                hideAds();
                """.trimIndent()
            )
        }

        if (darkModeWebEnabled) {
            sb.append(
                """
                if(!document.getElementById('qrypt-dark-css')){
                  var st=document.createElement('style');
                  st.id='qrypt-dark-css';
                  st.textContent=':root{color-scheme:dark !important;} html,body{background-color:#060a14 !important;color:#e2edf5 !important;}';
                  (document.head||document.documentElement).appendChild(st);
                }
                """.trimIndent()
            )
        }
        sb.append("}catch(e){}})();")
        return sb.toString()
    }

    private fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        if (host in domainSet) return true
        var idx = host.indexOf('.')
        while (idx != -1 && idx + 1 < host.length) {
            val parent = host.substring(idx + 1)
            if (parent in domainSet) return true
            idx = host.indexOf('.', idx + 1)
        }
        return false
    }

    data class BlockResult(
        val blocked: Boolean,
        val category: String?,
        val host: String,
    )

    companion object {
        private val TRACKING_QUERY_PARAMS = setOf(
            "fbclid", "gclid", "dclid", "msclkid", "yclid", "mc_cid", "mc_eid",
            "igshid", "_ga", "_gl", "spm", "wickedid", "oly_anon_id", "oly_enc_id",
        )

        private val BLOCKED_PATH_FRAGMENTS = listOf(
            "/pagead/", "/adserver", "/adservice", "/ads/banner", "/pixel.", "/beacon.",
            "/collect?v=", "/gtag/js", "/gtm.js", "/fbevents.js", "/analytics.js",
        )

        private val AD_HOSTS = setOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "adservice.google.com", "pagead2.googlesyndication.com", "ads.youtube.com",
            "adnxs.com", "criteo.com", "criteo.net", "outbrain.com", "taboola.com",
            "pubmatic.com", "rubiconproject.com", "openx.net", "moatads.com",
            "amazon-adsystem.com", "adroll.com", "ads.yahoo.com", "media.net",
            "revcontent.com", "mgid.com", "propellerads.com", "popads.net",
            "exoclick.com", "inmobi.com", "mopub.com", "unityads.unity3d.com",
            "applovin.com", "vungle.com", "ironsrc.com", "chartboost.com",
            "smartadserver.com", "casalemedia.com", "yieldmo.com", "sharethrough.com",
            "triplelift.com", "spotxchange.com", "teads.tv", "bidswitch.net",
            "gumgum.com", "sovrn.com", "lijit.com", "33across.com", "adcolony.com",
            "fyber.com", "tapjoy.com", "startappservice.com", "adform.net",
            "serving-sys.com", "sizmek.com", "flashtalking.com", "adsafeprotected.com",
            "doubleverify.com", "2mdn.net", "admob.com", "ads.twitter.com",
            "ads-api.twitter.com", "ads.linkedin.com", "ads.pinterest.com",
            "ads.tiktok.com", "analytics.tiktok.com",
        )

        private val TRACKER_HOSTS = setOf(
            "google-analytics.com", "googletagmanager.com", "ssl.google-analytics.com",
            "connect.facebook.net", "pixel.facebook.com", "graph.facebook.com",
            "scorecardresearch.com", "quantserve.com", "hotjar.com", "mixpanel.com",
            "segment.io", "segment.com", "api.segment.io", "amplitude.com",
            "sentry.io", "bugsnag.com", "newrelic.com", "nr-data.net",
            "chartbeat.com", "optimizely.com", "crazyegg.com", "fullstory.com",
            "branch.io", "app.link", "appsflyer.com", "adjust.com", "flurry.com",
            "mouseflow.com", "luckyorange.com", "clarity.ms", "bat.bing.com",
            "omtrdc.net", "demdex.net", "krxd.net", "bluekai.com", "exelator.com",
            "eyeota.net", "tapad.com", "rlcdn.com", "liveramp.com", "crwdcntrl.net",
            "agkn.com", "turn.com", "mathtag.com", "rfihub.com", "acxiom-online.com",
            "coinhive.com", "coin-hive.com", "jsecoin.com", "cryptoloot.pro",
            "fingerprintjs.com", "fpjs.io", "heapanalytics.com", "logrocket.com",
            "datadoghq-browser-agent.com", "pendo.io", "intercom.io",
        )
    }
}

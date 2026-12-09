package com.example.privacy

import android.net.Uri
import android.util.Patterns
import com.example.data.model.SearchEngine
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object PrivacyEngine {

    /**
     * Built-in curated host blocklist targeting well-known ad networks, analytics beacons,
     * session replay scripts, and cross-site telemetry endpoints.
     */
    val builtInBlockedHosts: Set<String> = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "analytics.google.com",
        "connect.facebook.net",
        "pixel.facebook.com",
        "an.facebook.com",
        "ads.twitter.com",
        "analytics.twitter.com",
        "static.ads-twitter.com",
        "ads.linkedin.com",
        "px.ads.linkedin.com",
        "snap.licdn.com",
        "analytics.tiktok.com",
        "ads.tiktok.com",
        "scorecardresearch.com",
        "sb.scorecardresearch.com",
        "quantserve.com",
        "pixel.quantserve.com",
        "adsrvr.org",
        "match.adsrvr.org",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "cdn.taboola.com",
        "trc.taboola.com",
        "outbrain.com",
        "widgets.outbrain.com",
        "hotjar.com",
        "static.hotjar.com",
        "script.hotjar.com",
        "mixpanel.com",
        "api.mixpanel.com",
        "cdn.mxpnl.com",
        "segment.io",
        "segment.com",
        "api.segment.io",
        "cdn.segment.com",
        "amplitude.com",
        "api.amplitude.com",
        "cdn.amplitude.com",
        "fullstory.com",
        "rs.fullstory.com",
        "clarity.ms",
        "www.clarity.ms",
        "bugsnag.com",
        "sentry.io",
        "browser.sentry-cdn.com",
        "newrelic.com",
        "js-agent.newrelic.com",
        "bam.nr-data.net",
        "omtrdc.net",
        "demdex.net",
        "krxd.net",
        "bluekai.com",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "appnexus.com",
        "adnxs.com",
        "casalemedia.com",
        "sharethrough.com",
        "amazon-adsystem.com",
        "aax.amazon-adsystem.com",
        "fls-na.amazon-adsystem.com",
        "mediavine.com",
        "adthrive.com",
        "chartbeat.com",
        "static.chartbeat.com",
        "parsely.com",
        "cdn.parsely.com",
        "branch.io",
        "app.link",
        "adjust.com",
        "appsflyer.com",
        "kochava.com",
        "moatads.com",
        "iasds01.com",
        "doubleverify.com",
        "rlcdn.com",
        "liadm.com",
        "tapad.com",
        "mathtag.com",
        "adform.net",
        "smartadserver.com",
        "33across.com",
        "indexww.com",
        "gumgum.com",
        "teads.tv",
        "yieldmo.com",
        "bing.com",
        "bat.bing.com",
    )

    private val trackingQueryParams: Set<String> = setOf(
        "fbclid",
        "gclid",
        "dclid",
        "gbraid",
        "wbraid",
        "msclkid",
        "yclid",
        "mc_cid",
        "mc_eid",
        "igshid",
        "igsh",
        "_hsenc",
        "_hsmi",
        "hsctatracking",
        "mkt_tok",
        "oly_anon_id",
        "oly_enc_id",
        "vero_id",
        "wickedid",
        "ref_src",
        "si",
        "spm",
        "__s",
    )

    fun normalizeDomain(input: String): String {
        return input.trim()
            .lowercase()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore(":")
            .removePrefix("www.")
    }

    /**
     * Checks whether [host] (or any parent domain) is blocked given custom allow/block rules.
     * Explicit user ALLOW rules always take precedence over built-in blocks.
     */
    fun isHostBlocked(
        host: String?,
        trackerBlockingEnabled: Boolean,
        customBlockedHosts: Set<String>,
        customAllowedHosts: Set<String>,
    ): Boolean {
        if (!trackerBlockingEnabled || host.isNullOrBlank()) return false
        val normalized = host.lowercase().trim()

        if (matchesDomainOrParent(normalized, customAllowedHosts)) {
            return false
        }
        if (matchesDomainOrParent(normalized, customBlockedHosts)) {
            return true
        }
        return matchesDomainOrParent(normalized, builtInBlockedHosts)
    }

    private fun matchesDomainOrParent(host: String, domainSet: Set<String>): Boolean {
        if (domainSet.isEmpty()) return false
        var current = host
        while (current.isNotEmpty()) {
            if (domainSet.contains(current)) return true
            val dotIndex = current.indexOf('.')
            if (dotIndex == -1 || dotIndex == current.lastIndex) break
            current = current.substring(dotIndex + 1)
        }
        return false
    }

    /**
     * Removes common cross-site tracking query parameters from outgoing URLs.
     * Returns the cleaned URL and the number of parameters stripped.
     */
    fun stripTrackingParameters(rawUrl: String): Pair<String, Int> {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return rawUrl to 0
        val queryNames = runCatching { uri.queryParameterNames }.getOrNull() ?: return rawUrl to 0
        if (queryNames.isEmpty()) return rawUrl to 0

        var removedCount = 0
        val keptParams = mutableListOf<Pair<String, String>>()
        for (name in queryNames) {
            val lower = name.lowercase()
            val isTracker = lower.startsWith("utm_") || trackingQueryParams.contains(lower)
            if (isTracker) {
                removedCount++
            } else {
                val values = uri.getQueryParameters(name)
                if (values.isEmpty()) {
                    keptParams.add(name to "")
                } else {
                    values.forEach { value -> keptParams.add(name to value) }
                }
            }
        }

        if (removedCount == 0) return rawUrl to 0

        val builder = uri.buildUpon().clearQuery()
        for ((key, value) in keptParams) {
            builder.appendQueryParameter(key, value)
        }
        return builder.build().toString() to removedCount
    }

    /**
     * Resolves user input from the omnibox into a navigable URL (applying HTTPS-first when
     * enabled, or routing search queries to the configured privacy search engine).
     */
    fun resolveOmniboxInput(
        rawInput: String,
        searchEngine: SearchEngine,
        httpsFirstEnabled: Boolean,
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""

        if (trimmed.startsWith("about:", ignoreCase = true)) {
            return trimmed
        }

        val hasScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)

        if (hasScheme) {
            return if (httpsFirstEnabled && trimmed.startsWith("http://", ignoreCase = true)) {
                "https://" + trimmed.substring(7)
            } else {
                trimmed
            }
        }

        val looksLikeHost = !trimmed.contains(" ") &&
            (trimmed.contains(".") || trimmed.startsWith("localhost", ignoreCase = true)) &&
            Patterns.WEB_URL.matcher("https://$trimmed").matches()

        if (looksLikeHost) {
            val scheme = if (httpsFirstEnabled || !trimmed.startsWith("localhost", ignoreCase = true)) {
                "https://"
            } else {
                "http://"
            }
            return "$scheme$trimmed"
        }

        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.toString())
        return searchEngine.baseUrl + encoded
    }

    fun extractHost(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return runCatching { Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")
    }
}

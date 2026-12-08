package com.example.data.remote

import com.example.BuildConfig
import java.net.URI
import java.util.Locale

/**
 * Security guard ensuring Bearer authentication tokens and privileged WebView navigation
 * are strictly scoped to the verified HTTPS production PingDulu origin (`ping.fjrx.my.id`).
 */
object TrustedOriginGuard {

    private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost", "::1")

    /**
     * Returns `true` ONLY when [urlString] targets the trusted HTTPS server origin
     * (default `https://ping.fjrx.my.id`) with no custom non-HTTPS port.
     *
     * In DEBUG builds only, loopback (`127.0.0.1` / `localhost`) is permitted for local
     * automated tests; private LAN IPs (`192.168.x.x`, `10.x.x.x`) and external hosts
     * are ALWAYS rejected to prevent Bearer token leakage.
     */
    fun isAllowedForAuthHeader(
        urlString: String,
        trustedBaseUrl: String = PingDuluApiService.FIXED_BASE_URL,
        allowLoopback: Boolean = BuildConfig.DEBUG
    ): Boolean {
        val targetUri = parseSafeUri(urlString) ?: return false
        val trustedUri = parseSafeUri(trustedBaseUrl) ?: return false

        val targetScheme = targetUri.scheme?.lowercase(Locale.ROOT) ?: return false
        val targetHost = targetUri.host?.lowercase(Locale.ROOT)?.trim('.') ?: return false
        val trustedHost = trustedUri.host?.lowercase(Locale.ROOT)?.trim('.') ?: return false

        if (allowLoopback && targetHost in LOOPBACK_HOSTS && (targetScheme == "http" || targetScheme == "https")) {
            return true
        }

        if (targetScheme != "https") return false
        if (targetHost != trustedHost) return false

        val targetPort = targetUri.port
        val trustedPort = trustedUri.port
        val normalizedTargetPort = if (targetPort == -1) 443 else targetPort
        val normalizedTrustedPort = if (trustedPort == -1) 443 else trustedPort
        return normalizedTargetPort == normalizedTrustedPort
    }

    /**
     * Strict WebView navigation allowlist for Worklog print rendering.
     * Rejects `javascript:`, `data:`, `file:`, `intent:`, plain `http://`, and foreign hosts.
     */
    fun isAllowedWorklogNavigation(
        urlString: String,
        trustedBaseUrl: String = PingDuluApiService.FIXED_BASE_URL
    ): Boolean {
        return isAllowedForAuthHeader(
            urlString = urlString,
            trustedBaseUrl = trustedBaseUrl,
            allowLoopback = false
        )
    }

    private fun parseSafeUri(raw: String): URI? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching { URI(trimmed) }.getOrNull()
    }
}

package com.example

import com.example.data.local.TokenCryptoHelper
import com.example.data.remote.SseConnectionState
import com.example.data.remote.SseEvent
import com.example.data.remote.SseEventClient
import com.example.data.remote.TrustedOriginGuard
import com.example.domain.tools.FieldNetworkTools
import com.example.presentation.components.AttachmentUploadValidator
import com.example.presentation.worklog.WorklogPrintHelper
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecurityHardeningAuditTest {

    @Test
    fun trustedOriginGuard_allowsOnlyTrustedHttpsAndRejectsForeignOrLanOrCleartext() {
        // Production HTTPS origin must be allowed
        assertTrue(
            TrustedOriginGuard.isAllowedForAuthHeader(
                urlString = "https://ping.fjrx.my.id/api/speedtest/records",
                allowLoopback = false
            )
        )
        // Cleartext HTTP to production host must be rejected
        assertFalse(
            TrustedOriginGuard.isAllowedForAuthHeader(
                urlString = "http://ping.fjrx.my.id/api/speedtest/records",
                allowLoopback = false
            )
        )
        // Arbitrary LAN IP must NEVER receive production Bearer token
        assertFalse(
            TrustedOriginGuard.isAllowedForAuthHeader(
                urlString = "http://192.168.1.1:3001/api/speedtest/ip",
                allowLoopback = true
            )
        )
        assertFalse(
            TrustedOriginGuard.isAllowedForAuthHeader(
                urlString = "https://10.0.0.5/api/attachments/1.png",
                allowLoopback = true
            )
        )
        // Foreign HTTPS domain or subdomain spoofing must be rejected
        assertFalse(
            TrustedOriginGuard.isAllowedForAuthHeader(
                urlString = "https://evil.example.com/steal",
                allowLoopback = true
            )
        )
        assertFalse(
            TrustedOriginGuard.isAllowedForAuthHeader(
                urlString = "https://ping.fjrx.my.id.evil.com/api/tasks",
                allowLoopback = true
            )
        )
        // Non-HTTPS schemes in WebView navigation must be strictly blocked
        assertFalse(TrustedOriginGuard.isAllowedWorklogNavigation("javascript:alert(1)"))
        assertFalse(TrustedOriginGuard.isAllowedWorklogNavigation("data:text/html,<h1>x</h1>"))
        assertFalse(TrustedOriginGuard.isAllowedWorklogNavigation("file:///etc/passwd"))
        assertFalse(TrustedOriginGuard.isAllowedWorklogNavigation("http://ping.fjrx.my.id/api/worklog/render"))
        assertTrue(TrustedOriginGuard.isAllowedWorklogNavigation("https://ping.fjrx.my.id/api/worklog/render?month=2026-11"))
    }

    @Test
    fun worklogPrintHelper_shortLivedPrintTokenUrlDoesNotExposePrimaryTokenParam() {
        val url = WorklogPrintHelper.buildShortLivedRenderUrl(
            serverBaseUrl = "https://ping.fjrx.my.id",
            month = "2026-11",
            printToken = "pt_ephemeral_99",
            autoPrint = true
        )
        assertEquals(
            "https://ping.fjrx.my.id/api/worklog/render?month=2026-11&print_token=pt_ephemeral_99&auto_print=1",
            url
        )
        assertFalse(url.contains("&token="))
    }

    @Test
    fun attachmentUploadValidator_blocksDangerousExecutablesAndSanitizesPathTraversal() {
        assertTrue(AttachmentUploadValidator.isAllowedFile("image/jpeg", "foto_odp.jpg"))
        assertTrue(AttachmentUploadValidator.isAllowedFile("application/pdf", "laporan.pdf"))
        assertFalse(AttachmentUploadValidator.isAllowedFile("application/vnd.android.package-archive", "update.apk"))
        assertFalse(AttachmentUploadValidator.isAllowedFile("text/html", "poc.html"))
        assertFalse(AttachmentUploadValidator.isAllowedFile("image/svg+xml", "icon.svg"))
        assertFalse(AttachmentUploadValidator.isAllowedFile("application/octet-stream", "script.sh"))

        val sanitized = AttachmentUploadValidator.sanitizeFileName("../../etc/passwd;rm -rf.jpg", "fallback.jpg")
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains("\\"))
        assertTrue(sanitized.endsWith(".jpg"))
    }

    @Test
    fun tokenCryptoHelper_roundTripsAndSupportsLegacyPlaintextTokens() {
        val legacyPlain = "eyJhbGciOiJIUzI1NiJ9.legacy.token"
        assertEquals(legacyPlain, TokenCryptoHelper.decrypt(legacyPlain))
        val encrypted = TokenCryptoHelper.encrypt(legacyPlain)
        assertEquals(legacyPlain, TokenCryptoHelper.decrypt(encrypted))
        assertEquals("", TokenCryptoHelper.decrypt(""))
    }

    @Test
    fun fieldNetworkTools_normalizeHttpUrlDefaultsPublicHostsToHttpsAndPrivateLanToHttp() {
        assertEquals("https://ping.fjrx.my.id", FieldNetworkTools.normalizeHttpUrl("ping.fjrx.my.id"))
        assertEquals("https://speed.example.net", FieldNetworkTools.normalizeHttpUrl("speed.example.net"))
        assertEquals("http://192.168.1.1:3001", FieldNetworkTools.normalizeHttpUrl("192.168.1.1:3001"))
        assertEquals("http://10.10.0.5:3001", FieldNetworkTools.normalizeHttpUrl("10.10.0.5:3001"))
    }

    @Test
    fun sseEventClient_stopsReconnectingImmediatelyOnHttp401AndEmitsAuthError() = runBlocking {
        val hitCount = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/events") { exchange ->
            hitCount.incrementAndGet()
            val body = """{"error":"Unauthorized"}""".toByteArray()
            exchange.sendResponseHeaders(401, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val client = SseEventClient(OkHttpClient())
            val events = client.observeEvents(
                baseUrlProvider = { "http://127.0.0.1:${server.address.port}/" },
                reconnectDelayMillis = 100L
            ).toList()

            assertEquals("SSE must stop after a single 401 rejection", 1, hitCount.get())
            assertTrue(events.contains(SseEvent.StateChanged(SseConnectionState.OFFLINE)))
            assertTrue(events.contains(SseEvent.AuthError(401)))
        } finally {
            server.stop(0)
        }
    }
}

package com.example.presentation.worklog

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import com.example.data.remote.TrustedOriginGuard

object WorklogPrintHelper {

    @Volatile
    private var activePrintWebView: WebView? = null

    fun buildRenderUrl(
        serverBaseUrl: String,
        month: String,
        token: String,
        autoPrint: Boolean
    ): String {
        val cleanBaseUrl = if (serverBaseUrl.endsWith("/")) serverBaseUrl else "$serverBaseUrl/"
        val encodedMonth = Uri.encode(month.trim())
        val encodedToken = Uri.encode(token.trim())
        val base = "${cleanBaseUrl}api/worklog/render?month=$encodedMonth&token=$encodedToken"
        return if (autoPrint) "$base&auto_print=1" else base
    }

    /**
     * Builds the Worklog render URL using a short-lived one-time `print_token` issued by
     * `POST /api/worklog/print-token`, avoiding exposing the user's primary Bearer login token
     * in browser history, proxy logs, or shared URLs.
     */
    fun buildShortLivedRenderUrl(
        serverBaseUrl: String,
        month: String,
        printToken: String,
        autoPrint: Boolean
    ): String {
        val cleanBaseUrl = if (serverBaseUrl.endsWith("/")) serverBaseUrl else "$serverBaseUrl/"
        val encodedMonth = Uri.encode(month.trim())
        val encodedToken = Uri.encode(printToken.trim())
        val base = "${cleanBaseUrl}api/worklog/render?month=$encodedMonth&print_token=$encodedToken"
        return if (autoPrint) "$base&auto_print=1" else base
    }

    /**
     * Releases any retained background print WebView to prevent Activity Context memory leaks.
     * Safe to invoke from `MainActivity.onDestroy()` or after a failed print request.
     */
    fun release() {
        val mainLooper = Looper.getMainLooper()
        val cleanup = {
            runCatching {
                activePrintWebView?.stopLoading()
                activePrintWebView?.destroy()
            }
            activePrintWebView = null
        }
        if (Looper.myLooper() == mainLooper) {
            cleanup()
        } else {
            Handler(mainLooper).post(cleanup)
        }
    }

    /**
     * Memuat URL HTML worklog render dari server PingDulu ke background WebView
     * dan otomatis memicu dialog cetak PDF Android (PrintManager) dalam format A4 Landscape.
     */
    fun printWorklog(
        context: Context,
        serverBaseUrl: String,
        month: String,
        token: String,
        shortLivedPrintToken: String? = null
    ) {
        val cleanPrintToken = shortLivedPrintToken?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanPrintToken == null && token.isBlank()) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(
                    context,
                    "Silakan login terlebih dahulu sebelum mencetak laporan worklog.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }

        val renderUrl = if (cleanPrintToken != null) {
            buildShortLivedRenderUrl(
                serverBaseUrl = serverBaseUrl,
                month = month,
                printToken = cleanPrintToken,
                autoPrint = true
            )
        } else {
            buildRenderUrl(
                serverBaseUrl = serverBaseUrl,
                month = month,
                token = token,
                autoPrint = true
            )
        }

        if (!TrustedOriginGuard.isAllowedWorklogNavigation(renderUrl, serverBaseUrl)) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(
                    context,
                    "Alamat server cetak tidak valid atau tidak menggunakan HTTPS.",
                    Toast.LENGTH_LONG
                ).show()
            }
            return
        }

        val jobName = "Worklog-PingDulu-${month.trim()}"

        Handler(Looper.getMainLooper()).post {
            try {
                val activity = context.findActivity()
                if (activity == null || activity.isFinishing || activity.isDestroyed) {
                    Toast.makeText(
                        context.applicationContext,
                        "Halaman belum siap untuk mencetak dokumen.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@post
                }

                Toast.makeText(
                    activity,
                    "Menyiapkan lembar cetak A4 Landscape...",
                    Toast.LENGTH_SHORT
                ).show()

                // Release any previous background print WebView before creating a new one
                release()

                val webView = WebView(activity).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                }
                activePrintWebView = webView

                webView.webViewClient = object : WebViewClient() {
                    private var hasPrinted = false
                    private var hasFailed = false

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val targetUrl = request?.url?.toString().orEmpty()
                        // Strictly block non-HTTPS schemes (javascript:, data:, file:, intent:) and foreign hosts
                        return !TrustedOriginGuard.isAllowedWorklogNavigation(targetUrl, serverBaseUrl)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true && !hasFailed) {
                            hasFailed = true
                            release()
                            Toast.makeText(
                                context,
                                "Gagal memuat dokumen cetak dari server. Periksa koneksi internet.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        super.onReceivedHttpError(view, request, errorResponse)
                        if (request?.isForMainFrame == true && !hasFailed) {
                            hasFailed = true
                            release()
                            val code = errorResponse?.statusCode ?: 0
                            Toast.makeText(
                                context,
                                "Server menolak permintaan cetak worklog (HTTP $code).",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (url.isNullOrBlank() || url == "about:blank") return
                        val hostActivity = context.findActivity()
                        if (hostActivity == null || hostActivity.isFinishing || hostActivity.isDestroyed) {
                            release()
                            return
                        }
                        if (!hasPrinted && !hasFailed) {
                            hasPrinted = true
                            val printManager = hostActivity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                            if (printManager != null) {
                                val printAdapter = webView.createPrintDocumentAdapter(jobName)
                                val printAttributes = PrintAttributes.Builder()
                                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                    .build()
                                printManager.print(jobName, printAdapter, printAttributes)
                            } else {
                                release()
                                Toast.makeText(
                                    hostActivity,
                                    "Fitur PrintManager tidak tersedia di perangkat ini.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }

                if (cleanPrintToken == null && token.isNotBlank()) {
                    webView.loadUrl(renderUrl, mapOf("Authorization" to "Bearer ${token.trim()}"))
                } else {
                    webView.loadUrl(renderUrl)
                }
            } catch (e: Exception) {
                release()
                Toast.makeText(
                    context,
                    "Gagal memproses cetak: ${e.localizedMessage ?: "Terjadi kesalahan"}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /**
     * Opsi alternatif: Membuka URL render worklog di browser eksternal.
     * Menggunakan short-lived `print_token` saat didukung server agar token login utama
     * tidak pernah terekspos di riwayat browser atau log akses.
     */
    fun openWorklogInBrowser(
        context: Context,
        serverBaseUrl: String,
        month: String,
        token: String,
        shortLivedPrintToken: String? = null
    ) {
        val cleanPrintToken = shortLivedPrintToken?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanPrintToken == null && token.isBlank()) {
            Toast.makeText(
                context,
                "Silakan login terlebih dahulu untuk membuka laporan worklog.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val renderUrl = if (cleanPrintToken != null) {
            buildShortLivedRenderUrl(
                serverBaseUrl = serverBaseUrl,
                month = month,
                printToken = cleanPrintToken,
                autoPrint = false
            )
        } else {
            buildRenderUrl(
                serverBaseUrl = serverBaseUrl,
                month = month,
                token = token,
                autoPrint = false
            )
        }
        if (!TrustedOriginGuard.isAllowedWorklogNavigation(renderUrl, serverBaseUrl)) {
            Toast.makeText(
                context,
                "Alamat server laporan tidak valid atau tidak menggunakan HTTPS.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(renderUrl)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "Tidak ditemukan aplikasi browser di perangkat ini.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

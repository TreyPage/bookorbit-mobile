package com.vangeaux.lagrange

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.net.URI
import java.util.UUID

internal fun managementServerUrl(raw: String): String? {
    val value = raw.trim().trimEnd('/')
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    if (uri.scheme?.lowercase() !in setOf("http", "https") ||
        uri.host.isNullOrBlank() || uri.userInfo != null ||
        uri.rawQuery != null || uri.rawFragment != null) return null
    return "$value/"
}

internal fun managementNavigationAllowed(url: String, serverUrl: String): Boolean =
    managementServerUrl(serverUrl) != null && isSameOrigin(url, serverUrl) &&
        runCatching { URI(url).userInfo == null }.getOrDefault(false)

private const val MANAGEMENT_PROFILE_PREFIX = "tomeward-management-"

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun ServerManagementDialog(serverUrl: String, onClose: () -> Unit) {
    val url = remember(serverUrl) { managementServerUrl(serverUrl) }
    val supported = remember { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }
    val profileName = remember(serverUrl) { MANAGEMENT_PROFILE_PREFIX + UUID.randomUUID() }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Int?>(null) }
    var canGoBack by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.management_title), modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { webView?.goBack() }, enabled = canGoBack) {
                        Text(stringResource(R.string.browse_back))
                    }
                    TextButton(onClick = { error = null; webView?.reload() }, enabled = webView != null) {
                        Text(stringResource(R.string.management_reload))
                    }
                    TextButton(onClick = onClose) { Text(stringResource(R.string.common_close)) }
                }
                Text(stringResource(R.string.management_session_notice),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall)
                if (url == null || !supported) {
                    Text(stringResource(if (url == null) R.string.signin_server_address_invalid
                        else R.string.management_webview_unsupported), modifier = Modifier.padding(16.dp))
                } else {
                    if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    error?.let { Text(stringResource(it), modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.error) }
                    AndroidView(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        factory = { context ->
                            // Never reuse the native reader's default cookie/storage profile.
                            runCatching {
                                val store = ProfileStore.getInstance()
                                store.getAllProfileNames().filter {
                                    it.startsWith(MANAGEMENT_PROFILE_PREFIX) && it != profileName
                                }.forEach { runCatching { store.deleteProfile(it) } }
                            }
                            WebView(context).apply {
                                WebViewCompat.setProfile(this, profileName)
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.javaScriptCanOpenWindowsAutomatically = false
                                settings.setSupportMultipleWindows(false)
                                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                        if (managementNavigationAllowed(request.url.toString(), url)) return false
                                        if (request.isForMainFrame) {
                                            error = R.string.management_external_blocked
                                            loading = false
                                        }
                                        return true
                                    }
                                    override fun onPageStarted(view: WebView, page: String, favicon: Bitmap?) {
                                        if (!managementNavigationAllowed(page, url)) {
                                            view.stopLoading()
                                            error = R.string.management_external_blocked
                                            loading = false
                                            return
                                        }
                                        loading = true
                                    }
                                    override fun onPageFinished(view: WebView, page: String) {
                                        loading = false
                                        canGoBack = view.canGoBack()
                                    }
                                    override fun doUpdateVisitedHistory(view: WebView, page: String, isReload: Boolean) {
                                        canGoBack = view.canGoBack()
                                    }
                                    override fun onReceivedError(view: WebView, request: WebResourceRequest, failure: WebResourceError) {
                                        if (request.isForMainFrame) {
                                            loading = false
                                            error = R.string.signin_page_load_failed
                                        }
                                    }
                                    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                        if (request.isForMainFrame) {
                                            loading = false
                                            error = R.string.signin_page_load_failed
                                        }
                                    }
                                    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, failure: SslError) {
                                        handler.cancel()
                                        loading = false
                                        error = R.string.signin_tls_error
                                    }
                                }
                                webView = this
                                loadUrl(url)
                            }
                        },
                        onRelease = { view ->
                            webView = null
                            view.stopLoading()
                            view.destroy()
                            // Deletion can be deferred by WebView; a fresh profile is used each open.
                            runCatching { ProfileStore.getInstance().deleteProfile(profileName) }
                        },
                        update = {}
                    )
                }
            }
        }
    }
}

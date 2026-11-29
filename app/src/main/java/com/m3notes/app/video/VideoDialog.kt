package com.m3notes.app.video

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.m3notes.app.data.PublicAddress
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap

internal fun noteVideoLinks(text: String): List<String> = Regex("https://[^\\s<>\\\"`]+", RegexOption.IGNORE_CASE)
    .findAll(text).map { it.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}') }
    .filter { safeVideoUrl(it) != null }.distinct().take(12).toList()

/** A temporary player. Only the provider's iframe URL is used, never arbitrary oEmbed HTML. */
@Composable
internal fun VideoDialog(activity: Activity, noteContent: String, vault: Boolean, initialUrl: String? = null, autoResolve: Boolean = false, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val links = remember(noteContent) { noteVideoLinks(noteContent) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl ?: links.firstOrNull().orEmpty()) }
    var player by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(player, attempt) { playerError = null }
    LaunchedEffect(initialUrl, autoResolve) {
        if (autoResolve && initialUrl != null) {
            loading = true; error = null
            val resolved = VideoResolver.resolve(initialUrl)
            loading = false
            if (resolved != null) player = resolved
            else error = "Aucun lecteur compatible trouvé. Essaie d’ouvrir ce lien ailleurs."
        }
    }
    val openExternal: () -> Unit = {
        if (safeVideoUrl(url) != null) runCatching { activity.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
            .onFailure { if (player != null) playerError = "Aucune application ne peut ouvrir ce lien." else error = "Aucune application ne peut ouvrir ce lien." }
        else if (player != null) playerError = "Lien HTTPS non valide." else error = "Lien HTTPS non valide ou fichier vidéo direct non pris en charge."
        Unit
    }
    if (player != null) {
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Lecteur vidéo", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onClose) { Text("Fermer", color = Color.White, maxLines = 1) }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        key(attempt) { EmbeddedPlayer(activity, player!!, Modifier.fillMaxWidth().aspectRatio(16f / 9f)) { playerError = it } }
                    }
                    playerError?.let { Text(it, color = Color(0xffffb4ab), fontSize = 13.sp) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { player = null }) { Text("Changer", color = Color.White, maxLines = 1) }
                        TextButton(onClick = { attempt++ }) { Text("Réessayer", color = Color.White, maxLines = 1) }
                        TextButton(onClick = openExternal) { Text("Ouvrir ailleurs", color = Color.White, maxLines = 1) }
                    }
                }
            }
        }
    } else {
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Lecteur vidéo", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(if (vault) "Note du coffre : rechercher le lecteur contactera le site et peut lui révéler ton adresse IP et le lien. Les autres liens de la note ne sont pas envoyés." else "La recherche contacte le site uniquement après ton clic. Le lecteur dépend du site et peut ne pas être disponible.", fontSize = 13.sp)
                    if (links.isNotEmpty()) {
                        Text("Liens de la note :", fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                        Column(Modifier.heightIn(max = 110.dp).verticalScroll(rememberScrollState())) {
                            links.forEach { item -> TextButton(onClick = { url = item; error = null }) { Text(item, maxLines = 1) } }
                        }
                    }
                    OutlinedTextField(value = url, onValueChange = { url = it.trim(); error = null }, label = { Text("Lien vidéo HTTPS") },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp), singleLine = true)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
                    // Two rows leave enough width for translated labels on a narrow phone.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onClose) { Text("Fermer", maxLines = 1) }
                        TextButton(enabled = !loading, onClick = openExternal) { Text("Ouvrir ailleurs", maxLines = 1) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(enabled = !loading && url.isNotBlank(), onClick = {
                            val requested = url
                            if (safeVideoUrl(requested) == null) error = "Lien HTTPS non valide ou fichier vidéo direct non pris en charge."
                            else { loading = true; error = null; scope.launch {
                                val resolved = VideoResolver.resolve(requested)
                                loading = false
                                if (resolved == null) error = "Aucun lecteur compatible trouvé. Le site peut bloquer l’intégration ; essaie d’ouvrir le lien ailleurs."
                                else player = resolved
                            } }
                        }) { Text(if (loading) "Recherche…" else "Chercher le lecteur", maxLines = 1) }
                    }
                }
            }
        }
    }
}

private fun blocked(): WebResourceResponse = WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))

@Composable
private fun EmbeddedPlayer(activity: Activity, embed: String, modifier: Modifier, onError: (String) -> Unit) {
    key(embed) {
        AndroidView(modifier = modifier, factory = { context ->
            WebView(context).apply {
                setBackgroundColor(AndroidColor.BLACK)
                isVerticalScrollBarEnabled = false
                settings.javaScriptEnabled = true // Required by official embedded players; no JavaScript bridge is provided.
                // Many providers require DOM storage. Clear this app's WebView data on close,
                // and retry cleanup at the next process start if the app is interrupted.
                context.getSharedPreferences("video-player-cleanup", android.content.Context.MODE_PRIVATE).edit().putBoolean("pending", true).commit()
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                settings.mediaPlaybackRequiresUserGesture = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                val publicHosts = ConcurrentHashMap<String, Pair<Long, Boolean>>()
                val initial = android.net.Uri.parse(embed)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                        val target = request.url
                        if (target.scheme != "https") return true
                        // Allow redirects to the same player only, never arbitrary page navigation.
                        if (request.isForMainFrame && (target.host != initial.host || target.path != initial.path)) {
                            onError("Le site a redirigé hors du lecteur. Essaie d’ouvrir le lien ailleurs.")
                            return true
                        }
                        return false
                    }
                    override fun onReceivedError(view: WebView?, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                        if (request.isForMainFrame) onError("Chargement du lecteur impossible (erreur ${error.errorCode}).")
                    }
                    override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest, response: WebResourceResponse) {
                        if (request.isForMainFrame && response.statusCode >= 400) onError("Le site a refusé le lecteur (HTTP ${response.statusCode}).")
                    }
                    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler, error: android.net.http.SslError?) { handler.cancel() }
                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest): WebResourceResponse? {
                        val u = request.url
                        if (u.scheme in listOf("blob", "data", "about")) return null
                        if (u.scheme != "https" || (u.port != -1 && u.port != 443) || u.userInfo != null) return blocked()
                        val host = u.host?.lowercase() ?: return blocked()
                        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return blocked()
                        val now = System.currentTimeMillis()
                        val cached = publicHosts[host]
                        val allowed = if (cached != null && now - cached.first < 60_000) cached.second else {
                            val safe = runCatching { InetAddress.getAllByName(host).let { it.isNotEmpty() && it.all(PublicAddress::isAllowed) } }.getOrDefault(false)
                            publicHosts[host] = now to safe; safe
                        }
                        return if (allowed) null else blocked()
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    private var full: android.app.Dialog? = null
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        if (full != null) { callback.onCustomViewHidden(); return }
                        full = android.app.Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen).apply {
                            setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                            setOnDismissListener { full = null; callback.onCustomViewHidden() }
                            show()
                        }
                    }
                    override fun onHideCustomView() { full?.dismiss(); full = null }
                }
                // Load only the provider's official embed URL, not its watch page.
                // YouTube requires a Referer identifying the installed application.
                loadUrl(embed, mapOf("Referer" to "https://${activity.packageName}/"))
            }
        }, update = {}, onRelease = { web ->
            web.webChromeClient?.onHideCustomView(); web.stopLoading(); web.clearHistory(); web.clearCache(true); web.destroy()
            runCatching { android.webkit.WebStorage.getInstance().deleteAllData() }
            runCatching { CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush() }
            // Leave the cleanup marker set so a later startup can retry after an interruption.
        })
    }
}

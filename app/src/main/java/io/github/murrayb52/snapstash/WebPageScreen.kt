package io.github.murrayb52.snapstash

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * A scanned link's page, shown inside SnapStash rather than in a browser, so that finishing with
 * it is one tap: **Done** closes the page and takes SnapStash off the recent-apps list ([onDone]).
 * Back steps back through the page's own history, then returns to the scanner ([onBack]).
 *
 * Logins and cookies persist between visits, like a browser's. Links to other apps (a banking
 * app for a card check, an email address) open those apps; anything else stays in this page.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPageScreen(url: String, buttonLabel: String, onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var pageTitle by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf(url) }
    var canGoBack by remember { mutableStateOf(false) }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            // Card payments often run their bank's check in a frame from another site.
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val link = request?.url ?: return false
                    val scheme = link.scheme?.lowercase()
                    if (scheme == "http" || scheme == "https") return false
                    openOutside(context, this@apply, link.toString())
                    return true
                }

                override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                    if (pageUrl != null) currentUrl = pageUrl
                }

                override fun doUpdateVisitedHistory(view: WebView?, pageUrl: String?, isReload: Boolean) {
                    if (pageUrl != null) currentUrl = pageUrl
                    canGoBack = this@apply.canGoBack()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress = newProgress
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    pageTitle = title
                }
            }
            // A receipt or ticket to download goes to the browser, which knows how to save it.
            setDownloadListener { downloadUrl, _, _, _, _ -> openInBrowser(context, downloadUrl) }
            loadUrl(url)
        }
    }
    DisposableEffect(webView) {
        onDispose {
            CookieManager.getInstance().flush()
            webView.destroy()
        }
    }

    BackHandler {
        if (webView.canGoBack()) webView.goBack() else onBack()
    }

    Column(Modifier.fillMaxSize().background(Stash.Cabinet).safeDrawingPadding()) {
        WebPageBar(
            title = pageTitle?.takeIf { it.isNotBlank() && !it.startsWith("http") } ?: buttonLabel,
            host = ScanLinks.hostOf(currentUrl) ?: currentUrl,
            secure = currentUrl.startsWith("https:", ignoreCase = true),
            loading = progress in 0..99,
            progress = progress / 100f,
            onBack = { if (canGoBack) webView.goBack() else onBack() },
            onReload = { webView.reload() },
            onOpenInBrowser = { openInBrowser(context, currentUrl) },
            onDone = onDone,
        )
        AndroidView(factory = { webView }, modifier = Modifier.weight(1f).fillMaxWidth())
    }
}

/**
 * The bar above the page: back, the page's title and site, a menu, and Done. Separate from the
 * WebView so it can be screenshot-tested.
 */
@Composable
fun WebPageBar(
    title: String,
    host: String,
    secure: Boolean,
    loading: Boolean,
    progress: Float,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDone: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(Stash.Drawer)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Stash.Paper)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = Stash.Paper,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (secure) Icons.Filled.Lock else Icons.Filled.Warning,
                        contentDescription = if (secure) "Secure connection" else "Not secure",
                        tint = if (secure) Stash.Muted else Stash.Danger,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        host,
                        color = if (secure) Stash.Muted else Stash.Danger,
                        fontFamily = Stash.Mono,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = Stash.Muted)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Reload") },
                        leadingIcon = { Icon(Icons.Filled.Refresh, null) },
                        onClick = { menu = false; onReload() },
                    )
                    DropdownMenuItem(
                        text = { Text("Open in browser") },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_open_in_browser), null) },
                        onClick = { menu = false; onOpenInBrowser() },
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Button(onClick = onDone, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(44.dp)) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Done", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            if (loading) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize(), color = Stash.Manila, trackColor = Stash.Drawer)
        }
    }
}

/** Hands a link the page can't show (another app's link, an "intent:" link) to the system. */
private fun openOutside(context: Context, view: WebView, link: String) {
    val intent = if (link.startsWith("intent:", ignoreCase = true)) {
        runCatching { Intent.parseUri(link, Intent.URI_INTENT_SCHEME) }.getOrNull()?.apply {
            // A page may only ask for an app that opens links, never a particular screen of one.
            addCategory(Intent.CATEGORY_BROWSABLE)
            component = null
            selector = null
        }
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE)
    }
    try {
        if (intent == null) throw ActivityNotFoundException()
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        val fallback = intent?.getStringExtra("browser_fallback_url")
        if (fallback != null && ScanLinks.hostOf(fallback) != null) {
            view.loadUrl(fallback)
        } else {
            Toast.makeText(context, "No app on this phone opens that link", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun openInBrowser(context: Context, link: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No browser on this phone", Toast.LENGTH_SHORT).show()
    }
}

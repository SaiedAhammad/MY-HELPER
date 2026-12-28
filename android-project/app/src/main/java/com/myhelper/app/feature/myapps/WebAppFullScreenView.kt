package com.myhelper.app.feature.myapps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.myhelper.app.R
import com.myhelper.app.core.data.WebAppEntity
import com.myhelper.app.feature.downloads.DownloadForegroundService
import java.util.UUID

private fun isGoogleOAuthUrl(url: String): Boolean {
    val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
    val path = runCatching { Uri.parse(url).path?.lowercase().orEmpty() }.getOrDefault("")
    return host == "accounts.google.com" && (path.contains("oauth") || path.contains("signin"))
}

private fun cleanChromeUserAgent(rawUa: String): String {
    return rawUa
        .replace("; wv", "")
        .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebAppFullScreenView(
    app: WebAppEntity,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val bgColor = MaterialTheme.colorScheme.background
    val bgColorArgb = bgColor.toArgb()
    val surfaceColorArgb = MaterialTheme.colorScheme.surface.toArgb()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var pageTitle by remember(app.id) { mutableStateOf(app.name) }
    var currentUrl by remember(app.id) { mutableStateOf(app.url) }
    var loadProgress by remember(app.id) { mutableIntStateOf(0) }
    var hasError by remember(app.id) { mutableStateOf(false) }
    var errorDetail by remember(app.id) { mutableStateOf<String?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        filePathCallback?.onReceiveValue(uris)
        filePathCallback = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onExit()
        }
    }

    DisposableEffect(app.id) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Compact non-overlapping header so status bar and site controls never collide
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val wv = webViewRef
                    if (wv != null && wv.canGoBack()) {
                        wv.goBack()
                    } else {
                        onExit()
                    }
                }
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back_label),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = pageTitle.ifBlank { app.name },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val hostLabel = remember(currentUrl) {
                    runCatching { Uri.parse(currentUrl).host?.removePrefix("www.").orEmpty() }
                        .getOrDefault("")
                }
                if (hostLabel.isNotBlank()) {
                    Text(
                        text = hostLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = {
                    hasError = false
                    errorDetail = null
                    webViewRef?.reload()
                }
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.webview_reload),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = { CustomTabsHelper.open(context, currentUrl, surfaceColorArgb) }
            ) {
                Icon(
                    Icons.Rounded.OpenInBrowser,
                    contentDescription = stringResource(R.string.webview_open_chrome_tab),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.menu_title),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.webview_open_chrome_tab)) },
                        leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            CustomTabsHelper.open(context, currentUrl, surfaceColorArgb)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.open_in_browser)) },
                        leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.webview_reload)) },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            hasError = false
                            errorDetail = null
                            webViewRef?.reload()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.webview_exit)) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onExit()
                        }
                    )
                }
            }
        }

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface
            )
        } else {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(bgColor)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(bgColorArgb)

                        val cookies = CookieManager.getInstance()
                        cookies.setAcceptCookie(true)
                        cookies.setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            allowFileAccess = true
                            javaScriptCanOpenWindowsAutomatically = true
                            setSupportMultipleWindows(true)
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            cacheMode = WebSettings.LOAD_DEFAULT
                            useWideViewPort = true
                            loadWithOverviewMode = false
                            textZoom = 100
                            builtInZoomControls = true
                            displayZoomControls = false
                            userAgentString = cleanChromeUserAgent(settings.userAgentString)
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val targetUri = request?.url ?: return false
                                val targetUrl = targetUri.toString()
                                val scheme = targetUri.scheme?.lowercase().orEmpty()

                                if (scheme == "http" || scheme == "https") {
                                    // Google blocks OAuth sign-in inside embedded WebViews; route to Chrome Tab
                                    if (isGoogleOAuthUrl(targetUrl)) {
                                        Toast.makeText(ctx, R.string.webview_google_chrome_toast, Toast.LENGTH_LONG).show()
                                        CustomTabsHelper.open(ctx, targetUrl, surfaceColorArgb)
                                        return true
                                    }
                                    currentUrl = targetUrl
                                    return false
                                }

                                return runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, targetUri))
                                    true
                                }.getOrDefault(true)
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                                hasError = false
                                errorDetail = null
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                                loadProgress = 100
                                runCatching { CookieManager.getInstance().flush() }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    hasError = true
                                    errorDetail = error?.description?.toString()
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: WebResourceResponse?
                            ) {
                                val code = errorResponse?.statusCode ?: return
                                if (request?.isForMainFrame == true && (code == 404 || code >= 500)) {
                                    hasError = true
                                    errorDetail = "HTTP $code"
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                hasError = true
                                errorDetail = null
                                return true
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank() && title != "about:blank") {
                                    pageTitle = title
                                }
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val temp = WebView(ctx)
                                temp.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        popupView: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val popupUrl = request?.url?.toString().orEmpty()
                                        if (popupUrl.isNotBlank()) {
                                            if (isGoogleOAuthUrl(popupUrl)) {
                                                CustomTabsHelper.open(ctx, popupUrl, surfaceColorArgb)
                                            } else {
                                                view?.loadUrl(popupUrl)
                                            }
                                        }
                                        popupView?.destroy()
                                        return true
                                    }
                                }
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                transport.webView = temp
                                resultMsg.sendToTarget()
                                return true
                            }

                            override fun onShowFileChooser(
                                webView: WebView?,
                                callback: ValueCallback<Array<Uri>>?,
                                params: FileChooserParams?
                            ): Boolean {
                                filePathCallback?.onReceiveValue(null)
                                filePathCallback = callback
                                val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                    addCategory(Intent.CATEGORY_OPENABLE)
                                    type = "*/*"
                                }
                                return runCatching {
                                    fileChooserLauncher.launch(intent)
                                    true
                                }.getOrDefault(false)
                            }

                            override fun onPermissionRequest(request: PermissionRequest?) {
                                if (request?.resources?.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE) == true) {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                                request?.grant(request.resources)
                            }
                        }

                        setOnLongClickListener {
                            val result = hitTestResult
                            if (result.type == WebView.HitTestResult.IMAGE_TYPE ||
                                result.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                            ) {
                                val imageUrl = result.extra
                                if (!imageUrl.isNullOrBlank()) {
                                    DownloadForegroundService.enqueue(ctx, "img_${UUID.randomUUID()}", imageUrl)
                                    Toast.makeText(ctx, R.string.save_image, Toast.LENGTH_SHORT).show()
                                    return@setOnLongClickListener true
                                }
                            }
                            false
                        }

                        loadUrl(app.url)
                    }
                }
            )

            if (hasError) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgColor)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = app.name,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = stringResource(R.string.webview_load_error),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        if (!errorDetail.isNullOrBlank()) {
                            Text(
                                text = errorDetail!!,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    hasError = false
                                    errorDetail = null
                                    webViewRef?.reload()
                                }
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                            Button(
                                onClick = {
                                    CustomTabsHelper.open(context, currentUrl, surfaceColorArgb)
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.OpenInBrowser,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.webview_open_chrome_tab))
                            }
                        }
                    }
                }
            }
        }
    }
}

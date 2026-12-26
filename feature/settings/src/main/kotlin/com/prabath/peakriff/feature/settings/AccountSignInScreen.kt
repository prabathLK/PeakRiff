package com.prabath.peakriff.feature.settings

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.prabath.peakriff.core.designsystem.component.PeakRiffBadgePill
import com.prabath.peakriff.core.designsystem.component.PeakRiffCard
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillButton
import com.prabath.peakriff.core.designsystem.component.PeakRiffPillIconButton
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffMotion
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.ui.R as UiR
import kotlinx.coroutines.delay

object AccountAuthAllowlist {
    private val allowedDomains = setOf(
        "accounts.google.com",
        "myaccount.google.com",
        "consent.google.com",
        "gds.google.com",
        "ogs.google.com",
        "apis.google.com",
        "content.googleapis.com",
        "www.google.com",
        "accounts.youtube.com",
        "consent.youtube.com",
        "music.youtube.com",
        "m.youtube.com",
        "www.youtube.com",
        "youtube.com",
        "gstatic.com",
        "googleusercontent.com",
        "ggpht.com",
        "gvt1.com",
        "recaptcha.net",
    )

    private val regionalGoogleAuthHost =
        Regex("^(accounts|www|consent|myaccount)\\.google(\\.[a-z]{2,3}){1,2}$")

    private val signedInHosts = setOf(
        "music.youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "youtube.com",
    )

    fun isAllowedUrl(url: String?, isMainFrame: Boolean = true): Boolean {
        if (url.isNullOrBlank()) return false
        if (!isMainFrame && (url == "about:blank" || url == "about:srcdoc")) return true
        val uri = runCatching { url.toUri() }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (regionalGoogleAuthHost.matches(host)) return true
        return allowedDomains.any { domain -> host == domain || host.endsWith(".$domain") }
    }

    fun isSignedInDestination(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { url.toUri() }.getOrNull() ?: return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        return host in signedInHosts
    }

    fun readMergedSessionCookie(requireFullSession: Boolean = false): String? {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return null
        runCatching { cm.flush() }
        val merged = LinkedHashMap<String, String>()
        val origins = listOf(
            "https://youtube.com",
            "https://www.youtube.com",
            "https://m.youtube.com",
            "https://music.youtube.com",
        )
        for (origin in origins) {
            val raw = runCatching { cm.getCookie(origin) }.getOrNull().orEmpty()
            if (raw.isBlank()) continue
            raw.split(';').forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val key = part.substring(0, idx).trim()
                    val value = part.substring(idx + 1).trim()
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        merged[key] = value
                    }
                }
            }
        }
        val hasSigner = merged.containsKey("__Secure-3PAPISID") ||
            merged.containsKey("SAPISID") ||
            merged.containsKey("__Secure-1PAPISID")
        if (!hasSigner) return null
        val hasIdentity = merged.containsKey("LOGIN_INFO") ||
            merged.containsKey("SID") ||
            merged.containsKey("__Secure-1PSID") ||
            merged.containsKey("__Secure-3PSID")
        if (requireFullSession && !hasIdentity) return null
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun wipeWebViewData(
        webView: WebView?,
        onComplete: (() -> Unit)? = null,
    ) {
        runCatching {
            webView?.stopLoading()
            webView?.clearCache(true)
            webView?.clearHistory()
            webView?.clearFormData()
            webView?.clearSslPreferences()
            webView?.loadUrl("about:blank")
        }
        runCatching { WebStorage.getInstance().deleteAllData() }
        val cm = runCatching { CookieManager.getInstance() }.getOrNull()
        if (cm != null) {
            runCatching {
                cm.removeAllCookies {
                    runCatching { cm.flush() }
                    if (onComplete != null) {
                        Handler(Looper.getMainLooper()).post(onComplete)
                    }
                }
            }.onFailure {
                onComplete?.invoke()
            }
        } else {
            onComplete?.invoke()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSignInScreen(
    onBack: () -> Unit,
    onSaveSessionCookie: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var consentAccepted by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var blockedNotice by remember { mutableStateOf(false) }
    var notDetectedNotice by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var readyToCapture by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    var didClose by remember { mutableStateOf(false) }

    val latestOnBack by rememberUpdatedState(onBack)
    val latestOnSave by rememberUpdatedState(onSaveSessionCookie)

    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette

    val closeAndWipe: () -> Unit = remember {
        {
            if (!didClose) {
                didClose = true
                val ref = webViewRef
                webViewRef = null
                Handler(Looper.getMainLooper()).post {
                    AccountAuthAllowlist.wipeWebViewData(ref) {
                        runCatching { ref?.destroy() }
                    }
                    latestOnBack()
                }
            }
        }
    }

    val tryCaptureSession: (String?, Boolean) -> Unit = remember {
        { url, forceCheck ->
            if (!completed && !didClose && (readyToCapture || forceCheck)) {
                val targetUrl = url ?: currentUrl
                val onDestination = AccountAuthAllowlist.isSignedInDestination(targetUrl)
                val cookie = AccountAuthAllowlist.readMergedSessionCookie(
                    requireFullSession = !onDestination && !forceCheck,
                )
                if (!cookie.isNullOrBlank() && latestOnSave(cookie)) {
                    completed = true
                    notDetectedNotice = false
                    blockedNotice = false
                    closeAndWipe()
                } else if (forceCheck) {
                    notDetectedNotice = true
                }
            }
        }
    }

    LaunchedEffect(consentAccepted, completed, readyToCapture) {
        if (!consentAccepted || completed || !readyToCapture) return@LaunchedEffect
        while (!completed && !didClose) {
            delay(450L)
            val activeUrl = runCatching { webViewRef?.url }.getOrNull() ?: currentUrl
            if (activeUrl.isNotBlank() && activeUrl != "about:blank") {
                currentUrl = activeUrl
            }
            tryCaptureSession(activeUrl.ifBlank { currentUrl }, false)
        }
    }

    BackHandler {
        val view = webViewRef
        if (consentAccepted && view != null && view.canGoBack()) {
            view.goBack()
        } else {
            closeAndWipe()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val ref = webViewRef
            webViewRef = null
            if (ref != null) {
                AccountAuthAllowlist.wipeWebViewData(ref)
                runCatching { ref.destroy() }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = colors.canvas,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (consentAccepted) R.string.auth_webview_title else R.string.auth_consent_title,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    PeakRiffPillIconButton(
                        icon = PeakRiffIcons.Back,
                        contentDescription = stringResource(UiR.string.common_back),
                        onClick = closeAndWipe,
                        size = 40.dp,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.canvas,
                    titleContentColor = colors.textPrimary,
                ),
            )
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = consentAccepted,
            transitionSpec = {
                val dir = if (targetState) 1 else -1
                (slideInHorizontally(tween(300, easing = PeakRiffMotion.PageSlideEasing)) { (it * 0.24f).toInt() * dir } +
                    fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(tween(260, easing = PeakRiffMotion.PageSlideEasing)) { -(it * 0.24f).toInt() * dir } +
                            fadeOut(tween(180)),
                    )
            },
            label = "auth_consent_webview",
            modifier = Modifier.fillMaxSize(),
        ) { accepted ->
        if (!accepted) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PeakRiffCard(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                    shape = PeakRiffShapes.Sheet,
                    contentPadding = PaddingValues(22.dp),
                ) {
                    PeakRiffBadgePill(
                        text = stringResource(R.string.auth_consent_badge),
                        leadingIcon = PeakRiffIcons.Verified,
                        containerColor = palette.pillTint,
                        borderColor = palette.accent.copy(alpha = 0.4f),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.auth_consent_heading),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.auth_consent_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    ConsentPoint(PeakRiffIcons.Lock, stringResource(R.string.auth_point_keystore))
                    Spacer(modifier = Modifier.height(10.dp))
                    ConsentPoint(PeakRiffIcons.Shield, stringResource(R.string.auth_point_no_server))
                    Spacer(modifier = Modifier.height(10.dp))
                    ConsentPoint(PeakRiffIcons.Network, stringResource(R.string.auth_point_allowlist))
                    Spacer(modifier = Modifier.height(10.dp))
                    ConsentPoint(PeakRiffIcons.Delete, stringResource(R.string.auth_point_purge))
                }

                Column(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PeakRiffPillButton(
                        text = stringResource(R.string.auth_consent_continue),
                        icon = PeakRiffIcons.Login,
                        onClick = { consentAccepted = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PeakRiffPillButton(
                        text = stringResource(R.string.auth_consent_stay_guest),
                        onClick = closeAndWipe,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        borderColor = colors.outline,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isLoading) {
                    LinearProgressIndicator(
                        color = palette.accent,
                        trackColor = colors.outlineSubtle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (blockedNotice) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.cardElevated)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = PeakRiffIcons.Shield,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.auth_blocked_domain),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                    }
                }
                if (notDetectedNotice) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.cardElevated)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = PeakRiffIcons.Info,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.auth_not_detected_yet),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                    }
                }

                HardenedSignInWebView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    onWebViewReady = { webViewRef = it },
                    onReadyToCapture = { readyToCapture = true },
                    onLoadingChanged = { isLoading = it },
                    onBlockedDomain = { blocked -> blockedNotice = blocked },
                    onUrlChanged = { url ->
                        if (url != "about:blank") {
                            currentUrl = url
                            notDetectedNotice = false
                            tryCaptureSession(url, false)
                        }
                    },
                )

                if (AccountAuthAllowlist.isSignedInDestination(currentUrl)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.canvas)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        PeakRiffPillButton(
                            text = stringResource(R.string.auth_finish_button),
                            icon = PeakRiffIcons.Verified,
                            onClick = { tryCaptureSession(currentUrl, true) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HardenedSignInWebView(
    onWebViewReady: (WebView) -> Unit,
    onReadyToCapture: () -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onBlockedDomain: (Boolean) -> Unit,
    onUrlChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestLoading by rememberUpdatedState(onLoadingChanged)
    val latestBlocked by rememberUpdatedState(onBlockedDomain)
    val latestUrlChanged by rememberUpdatedState(onUrlChanged)
    val latestReady by rememberUpdatedState(onWebViewReady)
    val latestReadyToCapture by rememberUpdatedState(onReadyToCapture)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    javaScriptCanOpenWindowsAutomatically = false
                    setSupportMultipleWindows(false)
                    setGeolocationEnabled(false)
                    safeBrowsingEnabled = true
                    val rawUa = userAgentString.orEmpty()
                    if (rawUa.isNotBlank()) {
                        userAgentString = rawUa
                            .replace("; wv", "")
                            .replace("Version/4.0 ", "")
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val target = request?.url?.toString()
                        val isMainFrame = request?.isForMainFrame != false
                        if (!AccountAuthAllowlist.isAllowedUrl(target, isMainFrame = isMainFrame)) {
                            if (isMainFrame) {
                                val scheme = request?.url?.scheme?.lowercase()
                                if (scheme == "http" || scheme == "https") {
                                    latestBlocked(true)
                                }
                            }
                            return true
                        }
                        if (isMainFrame) {
                            latestBlocked(false)
                            if (target != null) latestUrlChanged(target)
                        }
                        return false
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        latestLoading(true)
                        if (url != null && AccountAuthAllowlist.isAllowedUrl(url)) {
                            latestBlocked(false)
                        }
                        if (url != null) latestUrlChanged(url)
                    }

                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                        if (url != null) latestUrlChanged(url)
                    }

                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                        if (url != null) latestUrlChanged(url)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        latestLoading(false)
                        if (url != null) latestUrlChanged(url)
                    }
                }
                latestReady(this)
                AccountAuthAllowlist.wipeWebViewData(this) {
                    val cm = runCatching { CookieManager.getInstance() }.getOrNull()
                    if (cm != null) {
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                    }
                    latestReadyToCapture()
                    runCatching { loadUrl(SIGN_IN_ENTRY_URL) }
                }
            }
        },
    )
}

@Composable
private fun ConsentPoint(icon: ImageVector, text: String) {
    val colors = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(palette.pillTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f).padding(top = 3.dp),
        )
    }
}

private const val SIGN_IN_ENTRY_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

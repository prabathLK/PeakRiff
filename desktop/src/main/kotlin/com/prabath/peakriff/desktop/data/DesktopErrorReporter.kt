package com.prabath.peakriff.desktop.data

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.FileNotFoundException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.file.AccessDeniedException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.net.ssl.SSLException
import javax.sound.sampled.LineUnavailableException

enum class ErrorCategory(val label: String) {
    PLAYBACK("Playback"),
    STREAM("Stream"),
    ACCOUNT("Account"),
    SYNC("Sync"),
    NETWORK("Network"),
    DOWNLOAD("Download"),
    LIBRARY("Library"),
    SYSTEM("System"),
}

@Immutable
data class AppErrorReport(
    val id: String = UUID.randomUUID().toString().take(8),
    val category: ErrorCategory,
    val title: String,
    val summary: String,
    val realReason: String,
    val exceptionType: String = "",
    val timestampIso: String = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
        .withZone(ZoneId.systemDefault())
        .format(Instant.now()),
    val contextNote: String = "",
) {
    fun toCopyableText(): String = buildString {
        appendLine("PeakRiff Desktop Error Report")
        appendLine("=============================")
        appendLine("Version   : 1.0.4")
        appendLine("OS        : ${System.getProperty("os.name", "Unknown")} ${System.getProperty("os.version", "")} (${System.getProperty("os.arch", "")})".trim())
        appendLine("Runtime   : Java ${System.getProperty("java.version", "Unknown")}")
        appendLine("Time      : $timestampIso")
        appendLine("Category  : ${category.label}")
        appendLine("Title     : $title")
        if (contextNote.isNotBlank()) {
            appendLine("Context   : $contextNote")
        }
        appendLine("Summary   : $summary")
        appendLine("Reason    : $realReason")
        if (exceptionType.isNotBlank()) {
            appendLine("ErrorType : $exceptionType")
        }
        appendLine()
        append("Note: Cookies, auth tokens, signed URL queries, emails, IPs, and local usernames were automatically redacted.")
    }
}

object ErrorSanitizer {
    private val headerSecretRegex = Regex(
        pattern = "(?i)\\b(cookie|set-cookie|authorization|proxy-authorization|x-goog-visitor-id|x-goog-authuser|x-goog-pageid|x-api-key)\\s*[:=]\\s*[^\\r\\n]+",
    )
    private val authSchemeRegex = Regex(
        pattern = "(?i)\\b(bearer|basic|sapisidhash|sapisid1phash|sapisid3phash)\\s+[A-Za-z0-9._~+/=:-]+",
    )
    private val namedSecretRegex = Regex(
        pattern = "(?i)\\b(__Secure-[A-Za-z0-9_-]+|SAPISID|APISID|HSID|SSID|SID|SIDCC|LOGIN_INFO|PREF|VISITOR_INFO1_LIVE|YSC|visitorData|access_token|refresh_token|id_token|api[_-]?key|password|passwd|secret|client_secret|session[_-]?id|token|pot|lsig)\\s*[:=]\\s*\"?[^\\s,;\"'&)]+\"?",
    )
    private val urlQueryRegex = Regex(
        pattern = "(https?://[^\\s?#\"')>]+)\\?[^\\s#\"')>]+",
        option = RegexOption.IGNORE_CASE,
    )
    private val emailRegex = Regex(
        pattern = "\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b",
    )
    private val ipv4Regex = Regex(
        pattern = "\\b(?!127\\.0\\.0\\.1\\b)(?!0\\.0\\.0\\.0\\b)(?:\\d{1,3}\\.){3}\\d{1,3}\\b",
    )
    private val ipv6Regex = Regex(
        pattern = "(?i)\\b(?:[0-9a-f]{1,4}:){3,7}[0-9a-f]{0,4}\\b",
    )
    private val winUserPathRegex = Regex(
        pattern = "(?i)[A-Z]:\\\\Users\\\\[^\\\\\\s\"')>]+",
    )
    private val unixUserPathRegex = Regex(
        pattern = "(?:/home/|/Users/)[^/\\s\"')>]+",
    )
    private val longTokenRegex = Regex(
        pattern = "\\b[A-Za-z0-9_-]{48,}\\b",
    )
    private val httpCodeRegex = Regex(
        pattern = "(?i)\\b(?:HTTP|status|code|returned)\\s*[:=]?\\s*([45]\\d{2})\\b",
    )

    fun sanitize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var text = raw.replace('\r', ' ').replace('\n', ' ').trim()

        val home = System.getProperty("user.home").orEmpty()
        if (home.length >= 3) {
            text = text.replace(home, "~", ignoreCase = true)
        }
        text = winUserPathRegex.replace(text, "~")
        text = unixUserPathRegex.replace(text, "~")

        val user = System.getProperty("user.name").orEmpty()
        if (user.length >= 3) {
            text = text.replace(Regex("\\b${Regex.escape(user)}\\b", RegexOption.IGNORE_CASE), "[user]")
        }

        text = headerSecretRegex.replace(text) { m -> "${m.groupValues[1]}: [REDACTED]" }
        text = authSchemeRegex.replace(text) { m -> "${m.groupValues[1]} [REDACTED]" }
        text = namedSecretRegex.replace(text) { m -> "${m.groupValues[1]}=[REDACTED]" }
        text = urlQueryRegex.replace(text) { m -> "${m.groupValues[1]}?<redacted>" }
        text = emailRegex.replace(text, "[redacted-email]")
        text = ipv4Regex.replace(text, "[redacted-ip]")
        text = ipv6Regex.replace(text, "[redacted-ip]")
        text = longTokenRegex.replace(text, "[redacted-token]")

        text = text.replace(Regex("\\s{2,}"), " ").trim()
        return if (text.length > 600) text.take(597) + "..." else text
    }

    fun explainThrowable(throwable: Throwable?, fallbackSummary: String): Triple<String, String, String> {
        if (throwable == null) {
            val safe = sanitize(fallbackSummary).ifBlank { "An unexpected error occurred." }
            return Triple(safe, safe, "")
        }
        val chain = generateSequence(throwable) { it.cause }.take(6).toList()
        val root = chain.last()
        val rawCombined = chain.mapNotNull { it.message?.takeIf { m -> m.isNotBlank() } }
            .distinct()
            .joinToString(" -> ")
        val safeDetail = sanitize(rawCombined)
        val typeChain = chain.map { it::class.java.simpleName.ifBlank { "Throwable" } }
            .distinct()
            .joinToString(" -> ")
        val httpCode = httpCodeRegex.find(safeDetail)?.groupValues?.getOrNull(1)?.toIntOrNull()

        val (summary, reason) = when {
            chain.any { it is UnknownHostException } ->
                "No internet or DNS failed" to appendDetail("Could not resolve the server hostname (DNS lookup failed). Check your internet connection, VPN, or toggle 'Prefer IPv4 DNS' in Settings.", safeDetail)
            chain.any { it is SocketTimeoutException } ->
                "Connection timed out" to appendDetail("The server took too long to respond and the request timed out. Try again or check network stability.", safeDetail)
            chain.any { it is ConnectException || it is NoRouteToHostException } ->
                "Could not connect to server" to appendDetail("The network connection was refused or unreachable. Check your internet connection, firewall, or proxy.", safeDetail)
            chain.any { it is SSLException } ->
                "Secure TLS connection failed" to appendDetail("Could not establish a secure HTTPS connection. Check that your PC clock/date is accurate and no proxy is intercepting TLS traffic.", safeDetail)
            chain.any { it is LineUnavailableException } ->
                "Audio output device unavailable" to appendDetail("Could not open your system audio output device. Check if another app holds exclusive audio control or verify your speakers/headphones.", safeDetail)
            chain.any { it is AccessDeniedException } ||
                chain.any {
                    it is FileNotFoundException &&
                        (it.message?.contains("access is denied", ignoreCase = true) == true ||
                            it.message?.contains("permission denied", ignoreCase = true) == true)
                } ->
                "File access denied" to appendDetail("PeakRiff could not write to a protected local file. Check folder permissions or antivirus/file locks.", safeDetail)
            chain.any { it is FileNotFoundException } ->
                "File not found" to appendDetail("The requested file does not exist or was moved/deleted.", safeDetail)
            httpCode == 401 ->
                "Session expired or unauthorized (HTTP 401)" to appendDetail("The remote music service rejected the request with HTTP 401. Your account session may have expired — try signing in again.", safeDetail)
            httpCode == 403 ->
                "Access denied by server (HTTP 403)" to appendDetail("The server refused the request with HTTP 403. The stream URL may have expired, the region/track may be restricted, or your session may need refreshing.", safeDetail)
            httpCode == 404 ->
                "Content not found (HTTP 404)" to appendDetail("The requested track, playlist, or resource was not found on the server (HTTP 404).", safeDetail)
            httpCode == 429 ->
                "Too many requests (HTTP 429)" to appendDetail("The server temporarily rate-limited requests (HTTP 429). Wait a moment and try again.", safeDetail)
            httpCode != null && httpCode >= 500 ->
                "Server error (HTTP $httpCode)" to appendDetail("The upstream server returned a temporary error (HTTP $httpCode). Try again shortly.", safeDetail)
            chain.any { it is SocketException } ->
                "Network connection interrupted" to appendDetail("The network connection closed unexpectedly before finishing the transfer.", safeDetail)
            safeDetail.isNotBlank() ->
                sanitize(fallbackSummary).ifBlank { root::class.java.simpleName } to safeDetail
            else ->
                sanitize(fallbackSummary).ifBlank { "Operation failed" } to "Failed with ${root::class.java.simpleName} (no additional message provided)."
        }
        return Triple(summary, reason, typeChain)
    }

    private fun appendDetail(friendly: String, safeDetail: String): String {
        if (safeDetail.isBlank()) return friendly
        if (friendly.contains(safeDetail, ignoreCase = true)) return friendly
        return "$friendly\n\nCause: $safeDetail"
    }
}

class DesktopErrorReporter {
    private val _history = MutableStateFlow<List<AppErrorReport>>(emptyList())
    val history: StateFlow<List<AppErrorReport>> = _history.asStateFlow()

    private val _latestBanner = MutableStateFlow<AppErrorReport?>(null)
    val latestBanner: StateFlow<AppErrorReport?> = _latestBanner.asStateFlow()

    private val _events = MutableSharedFlow<AppErrorReport>(extraBufferCapacity = 16)
    val events: SharedFlow<AppErrorReport> = _events.asSharedFlow()

    fun report(
        category: ErrorCategory,
        title: String,
        fallbackSummary: String,
        throwable: Throwable? = null,
        contextNote: String = "",
        showBanner: Boolean = true,
    ): AppErrorReport {
        val (summary, reason, typeChain) = ErrorSanitizer.explainThrowable(throwable, fallbackSummary)
        val report = AppErrorReport(
            category = category,
            title = ErrorSanitizer.sanitize(title).ifBlank { "${category.label} Error" },
            summary = summary,
            realReason = reason,
            exceptionType = typeChain,
            contextNote = ErrorSanitizer.sanitize(contextNote),
        )
        _history.update { (listOf(report) + it).take(40) }
        if (showBanner) {
            _latestBanner.value = report
        }
        _events.tryEmit(report)
        return report
    }

    fun reportMessage(
        category: ErrorCategory,
        title: String,
        summary: String,
        reason: String,
        contextNote: String = "",
        showBanner: Boolean = true,
    ): AppErrorReport {
        val safeSummary = ErrorSanitizer.sanitize(summary).ifBlank { "Operation failed" }
        val safeReason = ErrorSanitizer.sanitize(reason).ifBlank { safeSummary }
        val report = AppErrorReport(
            category = category,
            title = ErrorSanitizer.sanitize(title).ifBlank { "${category.label} Error" },
            summary = safeSummary,
            realReason = safeReason,
            contextNote = ErrorSanitizer.sanitize(contextNote),
        )
        _history.update { (listOf(report) + it).take(40) }
        if (showBanner) {
            _latestBanner.value = report
        }
        _events.tryEmit(report)
        return report
    }

    fun dismissBanner() {
        _latestBanner.value = null
    }

    fun clearHistory() {
        _history.value = emptyList()
        _latestBanner.value = null
    }
}

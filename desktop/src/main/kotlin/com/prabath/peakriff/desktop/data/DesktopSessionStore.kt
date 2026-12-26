package com.prabath.peakriff.desktop.data

import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.stream.SessionHeaderProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.AclEntryFlag
import java.nio.file.attribute.AclEntryPermission
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.AclFileAttributeView
import java.nio.file.attribute.DosFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

sealed interface CookieParseResult {
    data class Valid(val cookieHeader: String, val detectedFormat: String) : CookieParseResult
    data class Invalid(val summary: String, val reason: String) : CookieParseResult
}

/**
 * Extracts a normalized HTTP Cookie header from common user-pasted browser session formats:
 * - Raw Cookie header (`cookie: ...` or `SAPISID=...; ...`)
 * - Copy as cURL (bash or Windows cmd)
 * - Copy as fetch / JSON headers object
 * - Netscape cookies.txt export
 */
object SessionCookieParser {
    private val curlHeaderRegex = Regex(
        pattern = "(?i)(?:--header|-H)\\s+(?:'([^']+)'|\"([^\"]+)\")",
    )
    private val curlCookieFlagRegex = Regex(
        pattern = "(?i)(?:--cookie|-b)\\s+(?:'([^']+)'|\"([^\"]+)\")",
    )
    private val jsonCookieRegex = Regex(
        pattern = "(?i)\"cookie\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])+)\"",
    )
    private val cookieLineRegex = Regex(
        pattern = "(?im)^\\s*cookie\\s*:\\s*(.+)$",
    )
    private val signingKeys = listOf("__Secure-3PAPISID", "SAPISID", "__Secure-1PAPISID")

    fun parse(rawInput: String): CookieParseResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return CookieParseResult.Invalid(
                summary = "Nothing pasted",
                reason = "Paste a session cookie header, Copy as cURL, or Copy as fetch snippet from your browser first.",
            )
        }

        // 1. Copy as cURL (handle Windows cmd `^` line continuations & escapes)
        if (trimmed.startsWith("curl ", ignoreCase = true) || trimmed.contains("\ncurl ", ignoreCase = true)) {
            val normalizedCmd = unescapeCmdCurl(trimmed)
            val fromFlag = curlCookieFlagRegex.findAll(normalizedCmd)
                .mapNotNull { it.groupValues[1].ifBlank { it.groupValues[2] }.takeIf { s -> s.isNotBlank() } }
                .firstOrNull { it.contains('=') }
            val fromHeader = curlHeaderRegex.findAll(normalizedCmd)
                .mapNotNull { it.groupValues[1].ifBlank { it.groupValues[2] }.takeIf { s -> s.isNotBlank() } }
                .firstOrNull { it.trimStart().startsWith("cookie:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
            val candidate = fromHeader ?: fromFlag
            if (!candidate.isNullOrBlank()) {
                return validateAndNormalize(candidate, "cURL snippet")
            }
            return CookieParseResult.Invalid(
                summary = "No cookie found in cURL",
                reason = "The pasted cURL command does not include a cookie header (-H \"cookie: ...\" or -b \"...\"). Make sure you signed in and copied an authenticated 'browse' or 'next' request from the Network tab.",
            )
        }

        // 2. Copy as fetch / JSON headers
        jsonCookieRegex.find(trimmed)?.let { match ->
            val unescaped = match.groupValues[1]
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .trim()
            if (unescaped.contains('=')) {
                return validateAndNormalize(unescaped, "fetch / JSON headers")
            }
        }

        // 3. Netscape cookies.txt
        if (trimmed.contains("# Netscape HTTP Cookie File", ignoreCase = true) ||
            trimmed.lineSequence().count { line -> !line.startsWith("#") && line.count { it == '\t' } >= 6 } >= 3
        ) {
            val merged = LinkedHashMap<String, String>()
            trimmed.lineSequence().forEach { line ->
                val clean = line.trim()
                if (clean.isEmpty() || (clean.startsWith("#") && !clean.startsWith("#HttpOnly_"))) return@forEach
                val parts = clean.removePrefix("#HttpOnly_").split('\t')
                if (parts.size >= 7) {
                    val domain = parts[0].lowercase()
                    if (domain.endsWith("youtube.com")) {
                        val name = parts[5].trim()
                        val value = parts[6].trim()
                        if (name.isNotEmpty() && value.isNotEmpty()) {
                            merged[name] = value
                        }
                    }
                }
            }
            if (merged.isEmpty()) {
                return CookieParseResult.Invalid(
                    summary = "No matching music session cookies",
                    reason = "The pasted cookies.txt file did not contain any entries for the music service domain.",
                )
            }
            val joined = merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
            return validateAndNormalize(joined, "cookies.txt")
        }

        // 4. Multi-line request headers containing `Cookie: ...`
        cookieLineRegex.find(trimmed)?.let { match ->
            val value = match.groupValues[1].trim()
            if (value.contains('=')) {
                return validateAndNormalize(value, "HTTP Cookie header")
            }
        }

        // 5. Raw `KEY=VAL; KEY2=VAL2` string
        val singleLine = trimmed.replace(Regex("\\s*[\\r\\n]+\\s*"), " ").trim()
        if (singleLine.contains('=')) {
            return validateAndNormalize(singleLine, "raw cookie string")
        }

        return CookieParseResult.Invalid(
            summary = "Unrecognized session format",
            reason = "Expected a Cookie header, Copy as cURL, Copy as fetch, or Netscape cookies.txt containing your signed-in session.",
        )
    }

    private fun unescapeCmdCurl(raw: String): String {
        val joined = raw
            .replace(Regex("\\^\\r?\\n\\s*"), " ")
            .replace(Regex("\\\\\\r?\\n\\s*"), " ")
        val sb = StringBuilder(joined.length)
        var i = 0
        while (i < joined.length) {
            val ch = joined[i]
            if (ch == '^' && i + 1 < joined.length && raw.contains("^\"")) {
                val next = joined[i + 1]
                if (next == '%' || next == '"' || next == '^' || next == '&' || next == '|' || next == '<' || next == '>' || next == '!') {
                    sb.append(next)
                    i += 2
                    continue
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }

    private fun validateAndNormalize(rawCookie: String, format: String): CookieParseResult {
        val merged = LinkedHashMap<String, String>()
        rawCookie.trim().trim('"', '\'').split(';').forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val key = part.substring(0, idx).trim()
                val value = part.substring(idx + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty() && key.none { it.isWhitespace() || it == ':' }) {
                    merged[key] = value
                }
            }
        }
        val signer = signingKeys.firstNotNullOfOrNull { key -> merged[key]?.takeIf { it.length >= 8 } }
        if (signer == null) {
            return CookieParseResult.Invalid(
                summary = "Missing required signing cookie",
                reason = "Parsed as $format, but none of the required session signing tokens (SAPISID / __Secure-3PAPISID / __Secure-1PAPISID) were found. Make sure you are signed in and copy from the Network tab (not an incognito or signed-out request).",
            )
        }
        val normalized = merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
        return CookieParseResult.Valid(normalized, format)
    }
}

/**
 * AES-256-GCM encrypted desktop session store matching Android's EncryptedSessionStore.
 * Keys and encrypted blobs live strictly inside the user's local `~/.peakriff/` directory
 * with owner-only OS file permissions and are never sent to any PeakRiff server.
 */
class DesktopSessionStore(
    private val rootDir: File = File(System.getProperty("user.home"), ".peakriff"),
) : SessionHeaderProvider {
    private val keyFile = File(rootDir, ".session.key")
    private val cookieFile = File(rootDir, ".session.enc")
    private val profileFile = File(rootDir, ".profile.enc")
    private val random = SecureRandom()

    private val _isSignedIn = MutableStateFlow(cookieFile.isFile && keyFile.isFile && cookieFile.length() > 16L)
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    private val _accountProfile = MutableStateFlow(readAccountProfile())
    val accountProfile: StateFlow<AccountProfile?> = _accountProfile.asStateFlow()

    init {
        rootDir.mkdirs()
        if (_isSignedIn.value && readSessionCookie() == null) {
            _isSignedIn.value = false
            _accountProfile.value = null
        }
    }

    @Synchronized
    fun saveSessionCookie(rawCookie: String): Boolean {
        val trimmed = rawCookie.trim()
        val sapisid = extractAuthToken(trimmed) ?: return false
        if (sapisid.length < 8) return false

        val encoded = runCatching { encrypt(trimmed) }.getOrNull() ?: return false
        writeProtectedFile(cookieFile, encoded)
        _isSignedIn.value = true
        return true
    }

    @Synchronized
    fun saveAccountProfile(profile: AccountProfile) {
        val cleanName = profile.displayName.trim()
        if (cleanName.isEmpty()) return
        val serialized = listOf(
            cleanName.replace(FIELD_SEP, " "),
            profile.handle.trim().replace(FIELD_SEP, " "),
            profile.avatarUrl.orEmpty().trim().replace(FIELD_SEP, ""),
        ).joinToString(FIELD_SEP)
        val encoded = runCatching { encrypt(serialized) }.getOrNull() ?: return
        writeProtectedFile(profileFile, encoded)
        _accountProfile.value = profile.copy(displayName = cleanName)
    }

    @Synchronized
    fun readAccountProfile(): AccountProfile? {
        if (!cookieFile.isFile || !profileFile.isFile || !keyFile.isFile) return null
        val blob = runCatching { profileFile.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return null
        val decoded = runCatching { decrypt(blob) }.getOrNull() ?: return null
        val parts = decoded.split(FIELD_SEP)
        val name = parts.getOrNull(0)?.trim().orEmpty()
        if (name.isEmpty()) return null
        val handle = parts.getOrNull(1)?.trim().orEmpty()
        val avatar = parts.getOrNull(2)?.trim()?.takeIf { it.startsWith("https://") }
        return AccountProfile(displayName = name, handle = handle, avatarUrl = avatar)
    }

    @Synchronized
    fun readSessionCookie(): String? {
        if (!cookieFile.isFile || !keyFile.isFile) return null
        val blob = runCatching { cookieFile.readText(StandardCharsets.UTF_8) }.getOrNull() ?: return null
        return runCatching { decrypt(blob) }.getOrElse {
            purgeAllSessionData()
            null
        }
    }

    override fun headersForOrigin(origin: String): Map<String, String> = computeAuthHeaders(origin)

    fun computeAuthHeaders(origin: String): Map<String, String> {
        if (origin != ALLOWED_AUTH_ORIGIN) return emptyMap()
        val cookie = readSessionCookie() ?: return emptyMap()
        val sapisid = extractCookieValue(cookie, "__Secure-3PAPISID")
            ?: extractCookieValue(cookie, "SAPISID")
            ?: extractCookieValue(cookie, "__Secure-1PAPISID")
            ?: return emptyMap()
        val timestamp = System.currentTimeMillis() / 1000L
        val authValues = mutableListOf("SAPISIDHASH ${timestamp}_${sha1Hex("$timestamp $sapisid $origin")}")
        extractCookieValue(cookie, "__Secure-1PAPISID")?.let { tok ->
            authValues.add("SAPISID1PHASH ${timestamp}_${sha1Hex("$timestamp $tok $origin")}")
        }
        extractCookieValue(cookie, "__Secure-3PAPISID")?.let { tok ->
            authValues.add("SAPISID3PHASH ${timestamp}_${sha1Hex("$timestamp $tok $origin")}")
        }
        return mapOf(
            "Cookie" to cookie,
            "Authorization" to authValues.joinToString(" "),
            "X-Origin" to origin,
            "X-Goog-AuthUser" to "0",
        )
    }

    @Synchronized
    fun purgeAllSessionData() {
        runCatching { if (cookieFile.isFile) cookieFile.delete() }
        runCatching { if (profileFile.isFile) profileFile.delete() }
        runCatching { if (keyFile.isFile) keyFile.delete() }
        _accountProfile.value = null
        _isSignedIn.value = false
    }

    private fun extractAuthToken(cookieHeader: String): String? =
        extractCookieValue(cookieHeader, "__Secure-3PAPISID")
            ?: extractCookieValue(cookieHeader, "SAPISID")
            ?: extractCookieValue(cookieHeader, "__Secure-1PAPISID")

    private fun getOrCreateKey(): SecretKey {
        if (keyFile.isFile && keyFile.length() > 0L) {
            val raw = Base64.getDecoder().decode(keyFile.readText(StandardCharsets.UTF_8).trim())
            if (raw.size == 32) {
                return SecretKeySpec(raw, "AES")
            }
        }
        val keyBytes = ByteArray(32)
        random.nextBytes(keyBytes)
        writeProtectedFile(keyFile, Base64.getEncoder().encodeToString(keyBytes))
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun encrypt(plainText: String): String {
        val iv = ByteArray(12)
        random.nextBytes(iv)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.getDecoder().decode(encoded.trim())
        require(combined.size > 14) { "Corrupt encrypted session blob" }
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val payload = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(payload), StandardCharsets.UTF_8)
    }

    private fun writeProtectedFile(file: File, content: String) {
        val parent = file.parentFile ?: rootDir
        parent.mkdirs()
        // Write to a fresh temp file first and move into place. On Windows, FileOutputStream
        // throws FileNotFoundException (Access is denied) when overwriting an existing HIDDEN file.
        val tmp = File(parent, "${file.name}.tmp.${System.nanoTime()}")
        try {
            tmp.writeText(content, StandardCharsets.UTF_8)
            applyOwnerOnlyPermissions(tmp, hideOnWindows = false)
            if (file.exists()) {
                clearWindowsAttributes(file)
            }
            try {
                Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Throwable) {
                Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            applyOwnerOnlyPermissions(file, hideOnWindows = true)
        } finally {
            if (tmp.exists()) {
                runCatching { tmp.delete() }
            }
        }
    }

    private fun clearWindowsAttributes(file: File) {
        runCatching {
            val dos = Files.getFileAttributeView(file.toPath(), DosFileAttributeView::class.java) ?: return@runCatching
            dos.setReadOnly(false)
            dos.setHidden(false)
        }
    }

    private fun applyOwnerOnlyPermissions(file: File, hideOnWindows: Boolean) {
        val path = file.toPath()
        val posixSet = runCatching {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"))
            true
        }.getOrDefault(false)
        if (!posixSet) {
            runCatching {
                val aclView = Files.getFileAttributeView(path, AclFileAttributeView::class.java) ?: return@runCatching
                val owner = Files.getOwner(path)
                val entry = AclEntry.newBuilder()
                    .setType(AclEntryType.ALLOW)
                    .setPrincipal(owner)
                    .setPermissions(AclEntryPermission.entries.toSet())
                    .setFlags(emptySet<AclEntryFlag>())
                    .build()
                aclView.acl = listOf(entry)
            }
        }
        if (hideOnWindows) {
            runCatching {
                val dos = Files.getFileAttributeView(path, DosFileAttributeView::class.java)
                dos?.setHidden(true)
            }
        }
    }

    private fun extractCookieValue(cookieHeader: String, name: String): String? =
        cookieHeader.split(';')
            .asSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun sha1Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val SIGN_IN_ENTRY_URL =
            "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"
        private const val ALLOWED_AUTH_ORIGIN = "https://music.youtube.com"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val FIELD_SEP = "\u001F"
    }
}

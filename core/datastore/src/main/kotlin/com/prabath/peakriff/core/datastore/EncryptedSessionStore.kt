package com.prabath.peakriff.core.datastore

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.prabath.peakriff.core.model.AccountProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedSessionStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _isSignedIn = MutableStateFlow(prefs.contains(KEY_COOKIE_BLOB))
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    private val _accountProfile = MutableStateFlow(readAccountProfile())
    val accountProfile: StateFlow<AccountProfile?> = _accountProfile.asStateFlow()

    @Synchronized
    fun saveSessionCookie(rawCookie: String): Boolean {
        val trimmed = rawCookie.trim()
        val sapisid = extractAuthToken(trimmed) ?: return false
        if (sapisid.length < 8) return false

        val encoded = runCatching { encrypt(trimmed) }.getOrNull() ?: return false
        prefs.edit().putString(KEY_COOKIE_BLOB, encoded).commit()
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
        prefs.edit().putString(KEY_PROFILE_BLOB, encoded).commit()
        _accountProfile.value = profile.copy(displayName = cleanName)
    }

    @Synchronized
    fun readAccountProfile(): AccountProfile? {
        if (!prefs.contains(KEY_COOKIE_BLOB)) return null
        val blob = prefs.getString(KEY_PROFILE_BLOB, null) ?: return null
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
        val blob = prefs.getString(KEY_COOKIE_BLOB, null) ?: return null
        return runCatching { decrypt(blob) }.getOrElse {
            purgeAllSessionData()
            null
        }
    }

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
        prefs.edit().clear().commit()
        runCatching {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS)
            }
        }
        _accountProfile.value = null
        _isSignedIn.value = false
    }

    private fun extractAuthToken(cookieHeader: String): String? =
        extractCookieValue(cookieHeader, "__Secure-3PAPISID")
            ?: extractCookieValue(cookieHeader, "SAPISID")
            ?: extractCookieValue(cookieHeader, "__Secure-1PAPISID")

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val payload = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(payload), StandardCharsets.UTF_8)
    }

    private fun extractCookieValue(cookieHeader: String, name: String): String? {
        return cookieHeader.split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    private fun sha1Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "peakriff_session_aes256_gcm"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val PREFS_NAME = "peakriff_encrypted_session"
        const val KEY_COOKIE_BLOB = "session_blob_v1"
        const val KEY_PROFILE_BLOB = "profile_blob_v1"
        const val FIELD_SEP = "\u001F"
        const val ALLOWED_AUTH_ORIGIN = "https://music.youtube.com"
    }
}

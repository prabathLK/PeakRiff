package com.prabath.peakriff.core.stream

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.Closeable
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Arrays
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * High-security, zero-cloud local Wi-Fi pairing protocol (v2) allowing a signed-in PeakRiff Mobile
 * client to link PeakRiff Desktop on the same private network using a single-use 6-digit PIN.
 *
 * Security properties:
 * 1. Ephemeral ECDH P-256 (secp256r1) key agreement on every session -> 256-bit forward secrecy,
 *    making offline GPU brute-forcing of the 6-digit PIN from captured Wi-Fi traffic infeasible.
 * 2. 3-step Mutual PIN Proof (HMAC-SHA256 bound to sessionId + both public keys) BEFORE any
 *    session cookie ever leaves the phone:
 *      - Wrong PIN: phone NEVER transmits the cookie; desktop decrements attempts and locks after 5 tries.
 *      - Rogue/MITM PC on Wi-Fi: fails constant-time `serverProof` check -> phone aborts before sending cookie.
 * 3. AES-256-GCM authenticated encryption with transcript-bound AAD (`v2|sessionId|clientPub|serverPub`).
 * 4. Strict private-LAN / loopback host guard (refuses public internet IPs before opening a socket).
 * 5. Ephemeral single-use server: closes and wipes key material immediately after 1 pairing, 5 failed tries, or 180s TTL.
 */
object LanPairingProtocol {
    const val PROTOCOL_VERSION: Int = 2
    const val DISCOVERY_PORT: Int = 47_829
    const val DISCOVERY_PROBE: String = "PEAKRIFF_DISCOVER_V2"
    const val DEFAULT_TTL_MS: Long = 180_000L
    const val MAX_FAILED_ATTEMPTS: Int = 5
    private const val PBKDF2_ITERATIONS: Int = 100_000
    private const val KEY_BITS: Int = 256
    private const val GCM_TAG_BITS: Int = 128
    private const val IV_BYTES: Int = 12
    private const val SALT_BYTES: Int = 16
    private const val MAX_LINE_BYTES: Int = 32_768

    private val random = SecureRandom()
    internal val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    data class PairingPayload(
        val cookie: String,
        val displayName: String = "",
        val handle: String = "",
        val avatarUrl: String? = null,
    )

    @Serializable
    data class DiscoveredDesktop(
        val deviceName: String,
        val host: String,
        val port: Int,
        val sessionId: String,
    )

    @Serializable
    internal data class DiscoveryBeacon(
        val type: String = "beacon",
        val v: Int = PROTOCOL_VERSION,
        val name: String,
        val host: String,
        val port: Int,
        val sessionId: String,
    )

    @Serializable
    internal data class WireRequest(
        val op: String,
        val sessionId: String = "",
        val clientPub: String = "",
        val clientProof: String = "",
        val iv: String = "",
        val ciphertext: String = "",
    )

    @Serializable
    internal data class WireResponse(
        val ok: Boolean,
        val v: Int = PROTOCOL_VERSION,
        val name: String = "",
        val sessionId: String = "",
        val salt: String = "",
        val serverPub: String = "",
        val serverProof: String = "",
        val expiresInSec: Int = 0,
        val status: String = "",
        val error: String = "",
        val attemptsLeft: Int = 0,
    )

    internal data class DerivedKeys(
        val authKey: ByteArray,
        val encKey: SecretKeySpec,
    ) {
        fun wipe() {
            Arrays.fill(authKey, 0.toByte())
        }
    }

    sealed interface PairingSendResult {
        data class Success(val desktopName: String) : PairingSendResult
        data class WrongPin(val attemptsLeft: Int) : PairingSendResult
        data object Expired : PairingSendResult
        data object Locked : PairingSendResult
        data object NotLocalNetwork : PairingSendResult
        data object ServerVerificationFailed : PairingSendResult
        data class NetworkError(val reason: String) : PairingSendResult
    }

    fun generatePin(): String {
        val value = random.nextInt(1_000_000)
        return "%06d".format(value)
    }

    fun normalizePin(raw: String): String = raw.filter { it.isDigit() }.take(6)

    fun formatPinForDisplay(pin: String): String {
        val clean = normalizePin(pin)
        return if (clean.length == 6) "${clean.substring(0, 3)} ${clean.substring(3)}" else clean
    }

    fun generateSessionId(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { random.nextBytes(it) }

    internal fun generateEphemeralEcKeyPair(): KeyPair {
        val gen = KeyPairGenerator.getInstance("EC")
        gen.initialize(ECGenParameterSpec("secp256r1"), random)
        return gen.generateKeyPair()
    }

    internal fun encodePublicKey(pub: PublicKey): String =
        Base64.getEncoder().encodeToString(pub.encoded)

    internal fun decodeEcPublicKey(b64: String): PublicKey {
        val bytes = Base64.getDecoder().decode(b64.trim())
        require(bytes.size in 60..200) { "Invalid EC public key length" }
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
    }

    internal fun computeEcdhSharedSecret(privateKey: PrivateKey, peerPublicKey: PublicKey): ByteArray {
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(privateKey)
        ka.doPhase(peerPublicKey, true)
        return ka.generateSecret()
    }

    internal fun buildTranscript(sessionId: String, clientPubB64: String, serverPubB64: String): ByteArray =
        "peakriff-pair-v$PROTOCOL_VERSION|$sessionId|$clientPubB64|$serverPubB64".toByteArray(StandardCharsets.UTF_8)

    internal fun deriveSessionKeys(
        ecdhSecret: ByteArray,
        pin: String,
        salt: ByteArray,
        transcript: ByteArray,
    ): DerivedKeys {
        val cleanPin = normalizePin(pin)
        require(cleanPin.length == 6) { "PIN must be 6 digits" }
        val spec = PBEKeySpec(cleanPin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val pinKey = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()

        // HKDF-Extract(salt = salt, IKM = ecdhSecret || pinKey)
        val ikm = ByteArray(ecdhSecret.size + pinKey.size)
        System.arraycopy(ecdhSecret, 0, ikm, 0, ecdhSecret.size)
        System.arraycopy(pinKey, 0, ikm, ecdhSecret.size, pinKey.size)
        val prk = hmacSha256(salt, ikm)
        Arrays.fill(pinKey, 0.toByte())
        Arrays.fill(ikm, 0.toByte())

        // HKDF-Expand for separate domain-isolated keys
        val transcriptHash = MessageDigest.getInstance("SHA-256").digest(transcript)
        val authKey = hmacSha256(prk, "peakriff-auth-v$PROTOCOL_VERSION".toByteArray(StandardCharsets.UTF_8) + transcriptHash + byteArrayOf(1))
        val encBytes = hmacSha256(prk, "peakriff-enc-v$PROTOCOL_VERSION".toByteArray(StandardCharsets.UTF_8) + transcriptHash + byteArrayOf(2))
        Arrays.fill(prk, 0.toByte())

        val encKey = SecretKeySpec(encBytes, "AES")
        Arrays.fill(encBytes, 0.toByte())
        return DerivedKeys(authKey = authKey, encKey = encKey)
    }

    internal fun computeProof(authKey: ByteArray, roleLabel: String, transcript: ByteArray): String {
        val msg = roleLabel.toByteArray(StandardCharsets.UTF_8) + "|".toByteArray(StandardCharsets.UTF_8) + transcript
        return Base64.getEncoder().encodeToString(hmacSha256(authKey, msg))
    }

    internal fun constantTimeEqualsB64(expectedB64: String, actualB64: String): Boolean {
        val a = runCatching { Base64.getDecoder().decode(expectedB64.trim()) }.getOrNull() ?: return false
        val b = runCatching { Base64.getDecoder().decode(actualB64.trim()) }.getOrNull() ?: return false
        return a.size == 32 && b.size == 32 && MessageDigest.isEqual(a, b)
    }

    internal fun encryptPayload(
        payload: PairingPayload,
        encKey: SecretKeySpec,
        transcript: ByteArray,
    ): Pair<String, String> {
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, encKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(transcript)
        val plain = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)
        val encrypted = cipher.doFinal(plain)
        Arrays.fill(plain, 0.toByte())
        return Base64.getEncoder().encodeToString(iv) to Base64.getEncoder().encodeToString(encrypted)
    }

    internal fun decryptPayload(
        ivBase64: String,
        ciphertextBase64: String,
        encKey: SecretKeySpec,
        transcript: ByteArray,
    ): PairingPayload {
        val iv = Base64.getDecoder().decode(ivBase64)
        val ciphertext = Base64.getDecoder().decode(ciphertextBase64)
        require(iv.size == IV_BYTES && ciphertext.size > 16) { "Invalid encrypted envelope" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, encKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(transcript)
        val plainBytes = cipher.doFinal(ciphertext)
        val decoded = String(plainBytes, StandardCharsets.UTF_8)
        Arrays.fill(plainBytes, 0.toByte())
        return json.decodeFromString(decoded)
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    /**
     * Strict safety guard: pairing credentials are ONLY ever sent to private LAN or loopback
     * addresses (RFC 1918 / RFC 4193 / loopback), never to public internet hosts.
     */
    fun isPrivateOrLoopbackHost(host: String): Boolean {
        val trimmed = host.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val addr = InetAddress.getByName(trimmed)
            if (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress) {
                return@runCatching true
            }
            val bytes = addr.address
            if (bytes.size == 4) {
                val b0 = bytes[0].toInt() and 0xFF
                val b1 = bytes[1].toInt() and 0xFF
                b0 == 10 ||
                    (b0 == 172 && b1 in 16..31) ||
                    (b0 == 192 && b1 == 168) ||
                    b0 == 127
            } else if (bytes.size == 16) {
                val first = bytes[0].toInt() and 0xFF
                (first and 0xFE) == 0xFC
            } else {
                false
            }
        }.getOrDefault(false)
    }

    /** Parses either `192.168.1.5:51234` or `[::1]:51234`. */
    fun parseHostPort(raw: String): Pair<String, Int>? {
        val cleaned = raw.trim().removePrefix("peakriff://").trim()
        val lastColon = cleaned.lastIndexOf(':')
        if (lastColon <= 0 || lastColon >= cleaned.lastIndex) return null
        val host = cleaned.substring(0, lastColon).trim().removePrefix("[").removeSuffix("]")
        val port = cleaned.substring(lastColon + 1).trim().toIntOrNull() ?: return null
        if (host.isEmpty() || port !in 1..65535) return null
        return host to port
    }

    fun detectLocalLanIpv4(): String {
        val candidates = mutableListOf<Pair<Int, String>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val lowerName = (iface.displayName + " " + iface.name).lowercase()
                val virtualPenalty = if (
                    lowerName.contains("virtual") ||
                    lowerName.contains("vmware") ||
                    lowerName.contains("vbox") ||
                    lowerName.contains("hyper-v") ||
                    lowerName.contains("docker") ||
                    lowerName.contains("wsl") ||
                    lowerName.contains("tailscale") ||
                    lowerName.contains("zerotier")
                ) 50 else 0
                val wifiBonus = if (lowerName.contains("wi-fi") || lowerName.contains("wlan") || lowerName.contains("en0")) -10 else 0
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        val subnetRank = when {
                            ip.startsWith("192.168.") -> 0
                            ip.startsWith("10.") -> 5
                            else -> 15
                        }
                        candidates.add((subnetRank + virtualPenalty + wifiBonus) to ip)
                    }
                }
            }
        }
        return candidates.minByOrNull { it.first }?.second ?: "127.0.0.1"
    }

    internal fun collectBroadcastAddresses(): List<InetAddress> {
        val out = LinkedHashSet<InetAddress>()
        runCatching { out.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                for (ia in iface.interfaceAddresses) {
                    ia.broadcast?.let { out.add(it) }
                }
            }
        }
        return out.toList()
    }

    internal fun readBoundedLine(reader: BufferedReader): String? {
        val sb = StringBuilder()
        while (true) {
            val ch = reader.read()
            if (ch == -1) return if (sb.isEmpty()) null else sb.toString()
            if (ch == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length >= MAX_LINE_BYTES) return null
            sb.append(ch.toChar())
        }
    }
}

/**
 * Ephemeral single-use Desktop pairing server with ECDH P-256 + mutual HMAC PIN proof.
 * Closes automatically after 1 successful pairing, 5 failed PIN attempts, TTL expiration, or [close].
 */
class LanPairingServer(
    val deviceName: String,
    val ttlMs: Long = LanPairingProtocol.DEFAULT_TTL_MS,
    private val enableDiscovery: Boolean = true,
    private val onPayloadDecrypted: (LanPairingProtocol.PairingPayload) -> Boolean,
    private val onStatusChange: (Status) -> Unit = {},
) : Closeable {

    enum class Status {
        LISTENING,
        VERIFYING,
        PAIRED,
        LOCKED,
        EXPIRED,
        CLOSED,
    }

    val pin: String = LanPairingProtocol.generatePin()
    val formattedPin: String = LanPairingProtocol.formatPinForDisplay(pin)
    val sessionId: String = LanPairingProtocol.generateSessionId()
    val salt: ByteArray = LanPairingProtocol.generateSalt()
    private val saltBase64: String = Base64.getEncoder().encodeToString(salt)
    private val keyPair: KeyPair = LanPairingProtocol.generateEphemeralEcKeyPair()
    private val serverPubBase64: String = LanPairingProtocol.encodePublicKey(keyPair.public)
    val hostAddress: String = LanPairingProtocol.detectLocalLanIpv4()
    val expiresAtEpochMs: Long = System.currentTimeMillis() + ttlMs

    private val running = AtomicBoolean(false)
    private val failedAttempts = AtomicInteger(0)
    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var tcpThread: Thread? = null
    private var udpThread: Thread? = null

    val port: Int
        get() = serverSocket?.localPort ?: 0

    val addressLabel: String
        get() = "$hostAddress:$port"

    fun remainingSeconds(nowMs: Long = System.currentTimeMillis()): Int =
        ((expiresAtEpochMs - nowMs) / 1000L).toInt().coerceAtLeast(0)

    fun start(): Int {
        if (!running.compareAndSet(false, true)) return port
        val srv = ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(0))
            soTimeout = 1_000
        }
        serverSocket = srv
        onStatusChange(Status.LISTENING)

        tcpThread = Thread({ acceptLoop(srv) }, "PeakRiff-LanPair-TCP").apply {
            isDaemon = true
            start()
        }
        if (enableDiscovery) {
            udpThread = Thread({ discoveryLoop(srv.localPort) }, "PeakRiff-LanPair-UDP").apply {
                isDaemon = true
                start()
            }
        }
        return srv.localPort
    }

    private fun acceptLoop(srv: ServerSocket) {
        try {
            while (running.get()) {
                if (System.currentTimeMillis() >= expiresAtEpochMs) {
                    onStatusChange(Status.EXPIRED)
                    close()
                    return
                }
                val client = try {
                    srv.accept()
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (_: Throwable) {
                    break
                }
                handleClient(client)
            }
        } finally {
            close()
        }
    }

    private fun handleClient(socket: Socket) {
        var derivedKeys: LanPairingProtocol.DerivedKeys? = null
        var transcript: ByteArray? = null
        var verified = false

        try {
            socket.use { s ->
                runCatching {
                    s.soTimeout = 10_000
                    val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))
                    val writer = BufferedWriter(OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))

                    fun send(resp: LanPairingProtocol.WireResponse) {
                        writer.write(LanPairingProtocol.json.encodeToString(resp))
                        writer.write("\n")
                        writer.flush()
                    }

                    // Strict 3-step state machine: hello -> verify -> pair
                    repeat(4) {
                        val line = LanPairingProtocol.readBoundedLine(reader) ?: return
                        val req = runCatching {
                            LanPairingProtocol.json.decodeFromString<LanPairingProtocol.WireRequest>(line)
                        }.getOrNull() ?: run {
                            send(LanPairingProtocol.WireResponse(ok = false, error = "bad_request"))
                            return
                        }

                        if (System.currentTimeMillis() >= expiresAtEpochMs) {
                            send(LanPairingProtocol.WireResponse(ok = false, error = "expired"))
                            onStatusChange(Status.EXPIRED)
                            close()
                            return
                        }
                        if (failedAttempts.get() >= LanPairingProtocol.MAX_FAILED_ATTEMPTS) {
                            send(LanPairingProtocol.WireResponse(ok = false, error = "locked"))
                            onStatusChange(Status.LOCKED)
                            close()
                            return
                        }

                        when (req.op) {
                            "hello" -> {
                                if (req.clientPub.isBlank()) {
                                    send(LanPairingProtocol.WireResponse(ok = false, error = "missing_pubkey"))
                                    return
                                }
                                val clientPubKey = runCatching {
                                    LanPairingProtocol.decodeEcPublicKey(req.clientPub)
                                }.getOrNull() ?: run {
                                    send(LanPairingProtocol.WireResponse(ok = false, error = "invalid_pubkey"))
                                    return
                                }
                                val ecdh = LanPairingProtocol.computeEcdhSharedSecret(keyPair.private, clientPubKey)
                                val tr = LanPairingProtocol.buildTranscript(sessionId, req.clientPub.trim(), serverPubBase64)
                                derivedKeys?.wipe()
                                derivedKeys = LanPairingProtocol.deriveSessionKeys(ecdh, pin, salt, tr)
                                Arrays.fill(ecdh, 0.toByte())
                                transcript = tr
                                verified = false

                                send(
                                    LanPairingProtocol.WireResponse(
                                        ok = true,
                                        name = deviceName,
                                        sessionId = sessionId,
                                        salt = saltBase64,
                                        serverPub = serverPubBase64,
                                        expiresInSec = remainingSeconds(),
                                    ),
                                )
                            }
                            "verify" -> {
                                val keys = derivedKeys
                                val tr = transcript
                                if (keys == null || tr == null || req.sessionId != sessionId) {
                                    send(LanPairingProtocol.WireResponse(ok = false, error = "session_mismatch"))
                                    return
                                }
                                val expectedClientProof = LanPairingProtocol.computeProof(keys.authKey, "client", tr)
                                if (!LanPairingProtocol.constantTimeEqualsB64(expectedClientProof, req.clientProof)) {
                                    val tries = failedAttempts.incrementAndGet()
                                    val left = (LanPairingProtocol.MAX_FAILED_ATTEMPTS - tries).coerceAtLeast(0)
                                    if (left == 0) {
                                        send(LanPairingProtocol.WireResponse(ok = false, error = "locked", attemptsLeft = 0))
                                        onStatusChange(Status.LOCKED)
                                        close()
                                    } else {
                                        send(LanPairingProtocol.WireResponse(ok = false, error = "wrong_pin", attemptsLeft = left))
                                    }
                                    return
                                }
                                verified = true
                                val serverProof = LanPairingProtocol.computeProof(keys.authKey, "server", tr)
                                send(
                                    LanPairingProtocol.WireResponse(
                                        ok = true,
                                        name = deviceName,
                                        sessionId = sessionId,
                                        serverProof = serverProof,
                                    ),
                                )
                            }
                            "pair" -> {
                                val keys = derivedKeys
                                val tr = transcript
                                if (!verified || keys == null || tr == null || req.sessionId != sessionId) {
                                    send(LanPairingProtocol.WireResponse(ok = false, error = "unverified"))
                                    return
                                }
                                val payload = runCatching {
                                    LanPairingProtocol.decryptPayload(
                                        ivBase64 = req.iv,
                                        ciphertextBase64 = req.ciphertext,
                                        encKey = keys.encKey,
                                        transcript = tr,
                                    )
                                }.getOrNull()

                                if (payload == null) {
                                    send(LanPairingProtocol.WireResponse(ok = false, error = "decrypt_failed"))
                                    return
                                }

                                onStatusChange(Status.VERIFYING)
                                val accepted = runCatching { onPayloadDecrypted(payload) }.getOrDefault(false)
                                if (accepted) {
                                    send(LanPairingProtocol.WireResponse(ok = true, name = deviceName, status = "paired"))
                                    onStatusChange(Status.PAIRED)
                                    close()
                                } else {
                                    send(LanPairingProtocol.WireResponse(ok = false, error = "rejected"))
                                    onStatusChange(Status.LISTENING)
                                }
                                return
                            }
                            else -> {
                                send(LanPairingProtocol.WireResponse(ok = false, error = "unknown_op"))
                                return
                            }
                        }
                    }
                }
            }
        } finally {
            derivedKeys?.wipe()
        }
    }

    private fun discoveryLoop(tcpPort: Int) {
        val beaconBytes = LanPairingProtocol.json.encodeToString(
            LanPairingProtocol.DiscoveryBeacon(
                name = deviceName,
                host = hostAddress,
                port = tcpPort,
                sessionId = sessionId,
            ),
        ).toByteArray(StandardCharsets.UTF_8)

        val sock = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                soTimeout = 1_500
                bind(InetSocketAddress(LanPairingProtocol.DISCOVERY_PORT))
            }
        }.getOrElse {
            runCatching {
                DatagramSocket().apply {
                    broadcast = true
                    soTimeout = 1_500
                }
            }.getOrNull()
        } ?: return

        udpSocket = sock
        val buf = ByteArray(1024)
        var lastBeaconMs = 0L

        try {
            while (running.get() && System.currentTimeMillis() < expiresAtEpochMs) {
                val now = System.currentTimeMillis()
                if (now - lastBeaconMs >= 2_200L) {
                    lastBeaconMs = now
                    for (bcast in LanPairingProtocol.collectBroadcastAddresses()) {
                        runCatching {
                            sock.send(DatagramPacket(beaconBytes, beaconBytes.size, bcast, LanPairingProtocol.DISCOVERY_PORT))
                        }
                    }
                }
                val packet = DatagramPacket(buf, buf.size)
                try {
                    sock.receive(packet)
                    val msg = String(packet.data, 0, packet.length, StandardCharsets.UTF_8).trim()
                    if (msg == LanPairingProtocol.DISCOVERY_PROBE) {
                        val reply = DatagramPacket(beaconBytes, beaconBytes.size, packet.address, packet.port)
                        runCatching { sock.send(reply) }
                    }
                } catch (_: SocketTimeoutException) {
                    // Normal poll tick
                } catch (_: Throwable) {
                    break
                }
            }
        } finally {
            runCatching { sock.close() }
        }
    }

    override fun close() {
        if (!running.compareAndSet(true, false)) return
        runCatching { serverSocket?.close() }
        runCatching { udpSocket?.close() }
        onStatusChange(Status.CLOSED)
    }
}

/**
 * Mobile pairing client: discovers PeakRiff Desktop instances on local Wi-Fi, performs ephemeral
 * ECDH P-256 key exchange + mutual HMAC PIN proof BEFORE ever transmitting the encrypted cookie.
 */
object LanPairingClient {

    suspend fun discoverDesktops(timeoutMs: Long = 2_400L): List<LanPairingProtocol.DiscoveredDesktop> =
        withContext(Dispatchers.IO) {
            val found = LinkedHashMap<String, LanPairingProtocol.DiscoveredDesktop>()
            val probeBytes = LanPairingProtocol.DISCOVERY_PROBE.toByteArray(StandardCharsets.UTF_8)
            val deadline = System.currentTimeMillis() + timeoutMs

            runCatching {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    sock.soTimeout = 450

                    fun sendProbes() {
                        for (bcast in LanPairingProtocol.collectBroadcastAddresses()) {
                            runCatching {
                                sock.send(DatagramPacket(probeBytes, probeBytes.size, bcast, LanPairingProtocol.DISCOVERY_PORT))
                            }
                        }
                    }

                    sendProbes()
                    var secondProbeSent = false
                    val buf = ByteArray(2048)

                    while (System.currentTimeMillis() < deadline) {
                        if (!secondProbeSent && System.currentTimeMillis() > deadline - (timeoutMs / 2)) {
                            secondProbeSent = true
                            sendProbes()
                        }
                        val pkt = DatagramPacket(buf, buf.size)
                        try {
                            sock.receive(pkt)
                            val raw = String(pkt.data, 0, pkt.length, StandardCharsets.UTF_8).trim()
                            val beacon = runCatching {
                                LanPairingProtocol.json.decodeFromString<LanPairingProtocol.DiscoveryBeacon>(raw)
                            }.getOrNull() ?: continue
                            if (beacon.type != "beacon" || beacon.v != LanPairingProtocol.PROTOCOL_VERSION || beacon.port !in 1..65535) continue
                            val resolvedHost = pkt.address?.hostAddress
                                ?.takeIf { LanPairingProtocol.isPrivateOrLoopbackHost(it) }
                                ?: beacon.host
                            if (!LanPairingProtocol.isPrivateOrLoopbackHost(resolvedHost)) continue
                            val key = "${beacon.sessionId}@$resolvedHost:${beacon.port}"
                            found[key] = LanPairingProtocol.DiscoveredDesktop(
                                deviceName = beacon.name.ifBlank { "PeakRiff Desktop" },
                                host = resolvedHost,
                                port = beacon.port,
                                sessionId = beacon.sessionId,
                            )
                        } catch (_: SocketTimeoutException) {
                            // Continue until deadline
                        }
                    }
                }
            }
            found.values.toList()
        }

    suspend fun sendSessionToDesktop(
        host: String,
        port: Int,
        pin: String,
        payload: LanPairingProtocol.PairingPayload,
    ): LanPairingProtocol.PairingSendResult = withContext(Dispatchers.IO) {
        val cleanPin = LanPairingProtocol.normalizePin(pin)
        if (cleanPin.length != 6) {
            return@withContext LanPairingProtocol.PairingSendResult.NetworkError("Enter all 6 digits shown on your PC.")
        }
        if (!LanPairingProtocol.isPrivateOrLoopbackHost(host)) {
            return@withContext LanPairingProtocol.PairingSendResult.NotLocalNetwork
        }
        if (port !in 1..65535) {
            return@withContext LanPairingProtocol.PairingSendResult.NetworkError("Invalid PC port number.")
        }

        var keys: LanPairingProtocol.DerivedKeys? = null
        try {
            runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host.trim(), port), 5_000)
                    socket.soTimeout = 10_000
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                    val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))

                    fun sendReq(req: LanPairingProtocol.WireRequest) {
                        writer.write(LanPairingProtocol.json.encodeToString(req))
                        writer.write("\n")
                        writer.flush()
                    }

                    // Step 1: Ephemeral ECDH P-256 hello
                    val clientKp = LanPairingProtocol.generateEphemeralEcKeyPair()
                    val clientPubB64 = LanPairingProtocol.encodePublicKey(clientKp.public)
                    sendReq(LanPairingProtocol.WireRequest(op = "hello", clientPub = clientPubB64))

                    val helloLine = LanPairingProtocol.readBoundedLine(reader)
                        ?: return@runCatching LanPairingProtocol.PairingSendResult.NetworkError("PC closed the connection.")
                    val hello = LanPairingProtocol.json.decodeFromString<LanPairingProtocol.WireResponse>(helloLine)
                    if (!hello.ok) {
                        return@runCatching when (hello.error) {
                            "expired" -> LanPairingProtocol.PairingSendResult.Expired
                            "locked" -> LanPairingProtocol.PairingSendResult.Locked
                            else -> LanPairingProtocol.PairingSendResult.NetworkError("PC rejected pairing handshake.")
                        }
                    }
                    if (hello.v != LanPairingProtocol.PROTOCOL_VERSION || hello.serverPub.isBlank() || hello.salt.isBlank()) {
                        return@runCatching LanPairingProtocol.PairingSendResult.NetworkError("Please update PeakRiff on both devices so pairing versions match.")
                    }

                    val serverPubKey = LanPairingProtocol.decodeEcPublicKey(hello.serverPub)
                    val saltBytes = Base64.getDecoder().decode(hello.salt)
                    val ecdh = LanPairingProtocol.computeEcdhSharedSecret(clientKp.private, serverPubKey)
                    val transcript = LanPairingProtocol.buildTranscript(hello.sessionId, clientPubB64, hello.serverPub.trim())
                    keys = LanPairingProtocol.deriveSessionKeys(ecdh, cleanPin, saltBytes, transcript)
                    Arrays.fill(ecdh, 0.toByte())

                    // Step 2: Mutual PIN proof BEFORE sending any session cookie!
                    val clientProof = LanPairingProtocol.computeProof(keys!!.authKey, "client", transcript)
                    sendReq(
                        LanPairingProtocol.WireRequest(
                            op = "verify",
                            sessionId = hello.sessionId,
                            clientProof = clientProof,
                        ),
                    )

                    val verifyLine = LanPairingProtocol.readBoundedLine(reader)
                        ?: return@runCatching LanPairingProtocol.PairingSendResult.NetworkError("PC closed during verification.")
                    val verifyResp = LanPairingProtocol.json.decodeFromString<LanPairingProtocol.WireResponse>(verifyLine)
                    if (!verifyResp.ok) {
                        return@runCatching when (verifyResp.error) {
                            "wrong_pin" -> LanPairingProtocol.PairingSendResult.WrongPin(verifyResp.attemptsLeft)
                            "expired" -> LanPairingProtocol.PairingSendResult.Expired
                            "locked" -> LanPairingProtocol.PairingSendResult.Locked
                            else -> LanPairingProtocol.PairingSendResult.NetworkError("Verification failed (${verifyResp.error}).")
                        }
                    }

                    // Verify server's cryptographic proof that it ALSO holds the exact PIN + ECDH private key
                    val expectedServerProof = LanPairingProtocol.computeProof(keys!!.authKey, "server", transcript)
                    if (!LanPairingProtocol.constantTimeEqualsB64(expectedServerProof, verifyResp.serverProof)) {
                        // Do NOT transmit session cookie to an unverified peer!
                        return@runCatching LanPairingProtocol.PairingSendResult.ServerVerificationFailed
                    }

                    // Step 3: Peer is cryptographically verified — encrypt & transmit session payload
                    val (ivB64, ctB64) = LanPairingProtocol.encryptPayload(
                        payload = payload,
                        encKey = keys!!.encKey,
                        transcript = transcript,
                    )
                    sendReq(
                        LanPairingProtocol.WireRequest(
                            op = "pair",
                            sessionId = hello.sessionId,
                            iv = ivB64,
                            ciphertext = ctB64,
                        ),
                    )

                    val pairLine = LanPairingProtocol.readBoundedLine(reader)
                        ?: return@runCatching LanPairingProtocol.PairingSendResult.NetworkError("No confirmation from PC.")
                    val resp = LanPairingProtocol.json.decodeFromString<LanPairingProtocol.WireResponse>(pairLine)
                    when {
                        resp.ok -> LanPairingProtocol.PairingSendResult.Success(
                            resp.name.ifBlank { hello.name.ifBlank { "PeakRiff Desktop" } },
                        )
                        resp.error == "expired" -> LanPairingProtocol.PairingSendResult.Expired
                        resp.error == "locked" -> LanPairingProtocol.PairingSendResult.Locked
                        else -> LanPairingProtocol.PairingSendResult.NetworkError(
                            "Desktop could not save the session (${resp.error.ifBlank { "unknown" }}).",
                        )
                    }
                }
            }.getOrElse { err ->
                LanPairingProtocol.PairingSendResult.NetworkError(
                    err.message?.takeIf { it.isNotBlank() } ?: "Could not reach PC on your local Wi-Fi.",
                )
            }
        } finally {
            keys?.wipe()
        }
    }
}

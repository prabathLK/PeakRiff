package com.prabath.peakriff.core.stream

import okhttp3.Dns
import java.net.Inet4Address
import java.net.InetAddress

class Ipv4FirstDns(
    private val preferIpv4Provider: () -> Boolean,
) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = Dns.SYSTEM.lookup(hostname)
        if (!preferIpv4Provider() || addresses.size <= 1) return addresses
        val (v4, other) = addresses.partition { it is Inet4Address }
        return if (v4.isEmpty()) addresses else v4 + other
    }
}

fun interface SessionHeaderProvider {
    fun headersForOrigin(origin: String): Map<String, String>
}

object StreamTrackIds {
    const val ONLINE_PREFIX = "online_"
    const val STREAM_URI_SCHEME = "peakriff://stream/"

    fun toTrackId(remoteId: String): String =
        if (remoteId.startsWith(ONLINE_PREFIX)) remoteId else "$ONLINE_PREFIX$remoteId"

    fun toRemoteId(trackIdOrUri: String): String? {
        val stripped = trackIdOrUri
            .removePrefix(STREAM_URI_SCHEME)
            .removePrefix(ONLINE_PREFIX)
            .trim()
        return stripped.takeIf { it.length in 6..32 && it.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' } }
    }

    fun toStreamUri(remoteId: String): String = "$STREAM_URI_SCHEME$remoteId"
}

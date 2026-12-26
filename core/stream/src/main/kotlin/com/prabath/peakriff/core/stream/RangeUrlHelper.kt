package com.prabath.peakriff.core.stream

object RangeUrlHelper {
    const val DEFAULT_CHUNK_BYTES = 512L * 1024L

    private val clenRegex = Regex("[?&]clen=(\\d+)")
    private val rangeRegex = Regex("([?&])range=[^&]*(&?)")
    private val rnRegex = Regex("([?&])rn=[^&]*(&?)")

    fun isGoogleVideoHost(host: String?): Boolean {
        val lower = host?.lowercase()?.trimEnd('.') ?: return false
        return lower == "googlevideo.com" || lower.endsWith(".googlevideo.com")
    }

    fun extractContentLength(url: String): Long? {
        val match = clenRegex.find(url) ?: return null
        return match.groupValues.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
    }

    fun withRange(
        url: String,
        start: Long,
        endInclusive: Long,
        requestNumber: Int? = null,
    ): String {
        val safeStart = start.coerceAtLeast(0L)
        val safeEnd = endInclusive.coerceAtLeast(safeStart)
        var cleaned = stripQueryParam(url, rangeRegex)
        if (requestNumber != null) {
            cleaned = stripQueryParam(cleaned, rnRegex)
        }
        val sep = if (cleaned.contains('?')) '&' else '?'
        val rnSuffix = if (requestNumber != null) "&rn=${requestNumber.coerceAtLeast(0)}" else ""
        return "${cleaned}${sep}range=${safeStart}-${safeEnd}${rnSuffix}"
    }

    private fun stripQueryParam(url: String, regex: Regex): String {
        var cleaned = url
        while (regex.containsMatchIn(cleaned)) {
            cleaned = regex.replace(cleaned) { m ->
                val prefix = m.groupValues[1]
                val suffix = m.groupValues[2]
                when {
                    prefix == "?" && suffix == "&" -> "?"
                    prefix == "&" && suffix == "&" -> "&"
                    else -> ""
                }
            }
        }
        return cleaned
    }

    fun nextChunkEnd(
        start: Long,
        totalLength: Long?,
        requestLimitEndInclusive: Long? = null,
        chunkBytes: Long = DEFAULT_CHUNK_BYTES,
    ): Long {
        var end = start + chunkBytes.coerceAtLeast(64L * 1024L) - 1L
        if (totalLength != null && totalLength > 0L) {
            end = minOf(end, totalLength - 1L)
        }
        if (requestLimitEndInclusive != null && requestLimitEndInclusive >= 0L) {
            end = minOf(end, requestLimitEndInclusive)
        }
        return end.coerceAtLeast(start)
    }
}

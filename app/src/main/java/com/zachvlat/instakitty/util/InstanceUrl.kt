package com.zachvlat.instakitty.util

/** Accepts http and https URLs. A bare host gets https:// prepended. */
object InstanceUrl {
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val scheme = withScheme.substringBefore("://").lowercase()
        if (scheme != "http" && scheme != "https") return null
        val rest = withScheme.substringAfter("://").trim().trimEnd('/')
        if (rest.isEmpty() || rest.any { it.isWhitespace() }) return null
        return "$scheme://$rest"
    }
}

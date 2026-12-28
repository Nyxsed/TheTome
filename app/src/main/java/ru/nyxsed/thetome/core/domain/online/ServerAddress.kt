package ru.nyxsed.thetome.core.domain.online

import java.net.URI

object ServerAddress {
    /**
     * Cleans up an address typed by the host. Without a scheme HTTPS is assumed.
     * Plain HTTP is only accepted when [allowHttp] is true (debug builds).
     * Returns null for something that can't be a server address.
     */
    fun normalize(input: String, allowHttp: Boolean = true): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        // the scheme goes first: cutting slashes off "https://" would turn "https" into a host name
        val withScheme = (if ("://" in trimmed) trimmed else "https://$trimmed").trimEnd('/')
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val schemes = if (allowHttp) listOf("http", "https") else listOf("https")
        val valid = uri.scheme?.lowercase() in schemes &&
            !uri.host.isNullOrEmpty() &&
            uri.port <= 65535 &&
            uri.userInfo == null && uri.query == null && uri.fragment == null
        return withScheme.takeIf { valid }
    }
}

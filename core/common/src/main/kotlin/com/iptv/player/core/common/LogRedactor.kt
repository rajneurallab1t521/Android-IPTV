package com.iptv.player.core.common

/**
 * Redacts sensitive information such as credentials, tokens, and query parameters
 * from URLs and log messages before they are emitted to logs or diagnostics.
 */
object LogRedactor {
    private val SENSITIVE_QUERY_KEYS = setOf(
        "password",
        "pass",
        "pwd",
        "username",
        "user",
        "token",
        "auth",
        "key",
        "apikey",
        "api_key",
        "session",
        "sid",
    )

    private val USERINFO_REGEX = Regex("(https?://)([^/@\\s]+)@", RegexOption.IGNORE_CASE)
    private val QUERY_PARAM_REGEX = Regex("([?&])([^=&\\s]+)=([^&\\s]*)")

    fun redactUrl(rawUrl: String): String {
        val withoutUserInfo = USERINFO_REGEX.replace(rawUrl) { match ->
            "${match.groupValues[1]}[REDACTED]@"
        }
        return QUERY_PARAM_REGEX.replace(withoutUserInfo) { match ->
            val prefix = match.groupValues[1]
            val key = match.groupValues[2]
            if (key.lowercase() in SENSITIVE_QUERY_KEYS) {
                "$prefix$key=[REDACTED]"
            } else {
                match.value
            }
        }
    }
}

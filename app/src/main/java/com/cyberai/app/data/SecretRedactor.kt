package com.cyberai.app.data

data class RedactionResult(
    val sanitizedText: String,
    val redactedCount: Int
)

object SecretRedactor {
    private val pemKeyRegex = Regex(
        """-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z0-9 ]*PRIVATE KEY-----"""
    )
    private val awsKeyRegex = Regex("""\bAKIA[0-9A-Z]{16}\b""")
    private val githubTokenRegex = Regex("""\b(?:gh[pousr]_[A-Za-z0-9_]{20,}|github_pat_[A-Za-z0-9_]{20,})\b""")
    private val googleApiKeyRegex = Regex("""\bAIza[0-9A-Za-z\-_]{30,}\b""")
    private val genericPrefixTokenRegex = Regex("""\b(?:sk-[A-Za-z0-9_\-]{20,}|xox[baprs]-[A-Za-z0-9-]{10,})\b""")
    private val jwtRegex = Regex("""\beyJ[A-Za-z0-9_-]{10,}\.eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\b""")
    private val bearerRegex = Regex("""(?i)\bBearer\s+[A-Za-z0-9\-._~+/]{16,}=*""")
    private val assignmentRegex = Regex(
        """(?im)\b(password|passwd|secret|api_key|apikey|access_token|refresh_token|service_role|service_role_key|client_secret|private_key)\b(\s*[:=]\s*["']?)([^\s"'\r\n]{6,})(["']?)"""
    )

    fun redact(input: String): RedactionResult {
        if (input.isBlank()) return RedactionResult(input, 0)
        var text = input
        var count = 0

        fun applyTokenRegex(regex: Regex, replacement: String) {
            text = regex.replace(text) { match ->
                if (match.value.contains("[REDACTED_")) {
                    match.value
                } else {
                    count++
                    replacement
                }
            }
        }

        applyTokenRegex(pemKeyRegex, "[REDACTED_PRIVATE_KEY]")
        applyTokenRegex(awsKeyRegex, "[REDACTED_AWS_KEY]")
        applyTokenRegex(githubTokenRegex, "[REDACTED_GITHUB_TOKEN]")
        applyTokenRegex(googleApiKeyRegex, "[REDACTED_API_KEY]")
        applyTokenRegex(genericPrefixTokenRegex, "[REDACTED_TOKEN]")
        applyTokenRegex(jwtRegex, "[REDACTED_JWT]")
        applyTokenRegex(bearerRegex, "Bearer [REDACTED_TOKEN]")

        text = assignmentRegex.replace(text) { match ->
            val value = match.groupValues[3]
            if (value.startsWith("[REDACTED_") || value.contains("DEFAULT_VALUE")) {
                match.value
            } else {
                count++
                "${match.groupValues[1]}${match.groupValues[2]}[REDACTED_SECRET]${match.groupValues[4]}"
            }
        }

        return RedactionResult(sanitizedText = text, redactedCount = count)
    }
}

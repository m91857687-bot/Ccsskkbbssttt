package com.cyberai.app.data

import org.json.JSONObject
import java.time.Instant
import java.util.Base64
import kotlin.math.ceil
import kotlin.math.log2
import kotlin.math.min

data class JwtInspectionResult(
    val validStructure: Boolean,
    val headerJson: String = "",
    val payloadJson: String = "",
    val algorithm: String = "",
    val expiresAtIso: String? = null,
    val isExpired: Boolean = false,
    val warnings: List<String> = emptyList(),
    val error: String? = null
)

object JwtInspector {
    fun inspect(rawToken: String, nowEpochSec: Long = Instant.now().epochSecond): JwtInspectionResult {
        val token = rawToken.trim().removePrefix("Bearer ").trim()
        if (token.isEmpty()) {
            return JwtInspectionResult(validStructure = false, error = "Paste a JWT to inspect it locally.")
        }
        val parts = token.split('.')
        if (parts.size != 3) {
            return JwtInspectionResult(
                validStructure = false,
                error = "Invalid JWT format: expected 3 dot-separated Base64URL segments, got ${parts.size}."
            )
        }

        val decoder = Base64.getUrlDecoder()
        val headerStr = runCatching { String(decoder.decode(padBase64Url(parts[0])), Charsets.UTF_8) }
            .getOrNull()
            ?: return JwtInspectionResult(validStructure = false, error = "Could not Base64URL-decode JWT header.")
        val payloadStr = runCatching { String(decoder.decode(padBase64Url(parts[1])), Charsets.UTF_8) }
            .getOrNull()
            ?: return JwtInspectionResult(validStructure = false, error = "Could not Base64URL-decode JWT payload.")

        val headerObj = runCatching { JSONObject(headerStr) }.getOrNull()
            ?: return JwtInspectionResult(validStructure = false, error = "JWT header is not valid JSON.")
        val payloadObj = runCatching { JSONObject(payloadStr) }.getOrNull()
            ?: return JwtInspectionResult(validStructure = false, error = "JWT payload is not valid JSON.")

        val alg = headerObj.optString("alg", "")
        val warnings = mutableListOf<String>()

        if (alg.equals("none", ignoreCase = true) || alg.isBlank()) {
            warnings += "CRITICAL: Algorithm is '$alg'. Reject unsigned tokens on the server and pin allowed algorithms."
        } else if (alg.startsWith("HS", ignoreCase = true)) {
            warnings += "INFO: Symmetric HMAC ($alg). Ensure strong key entropy and never expose the signing secret to clients."
        }

        if (parts[2].isBlank()) {
            warnings += "CRITICAL: Signature segment is empty."
        }

        var expIso: String? = null
        var expired = false
        if (!payloadObj.has("exp")) {
            warnings += "WARNING: Missing 'exp' (expiration) claim — tokens without expiration cannot naturally expire."
        } else {
            val expSec = payloadObj.optLong("exp", -1L)
            if (expSec > 0) {
                expIso = Instant.ofEpochSecond(expSec).toString()
                if (expSec <= nowEpochSec) {
                    expired = true
                    warnings += "NOTICE: Token expired at $expIso."
                }
            }
        }

        if (!payloadObj.has("iss")) {
            warnings += "RECOMMENDATION: Missing 'iss' (issuer) claim check."
        }
        if (!payloadObj.has("aud")) {
            warnings += "RECOMMENDATION: Missing 'aud' (audience) claim check."
        }

        val sensitiveKeys = listOf("password", "secret", "private_key", "ssn", "pin", "cvv")
        val foundSensitive = mutableListOf<String>()
        payloadObj.keys().forEach { key ->
            if (sensitiveKeys.any { s -> key.contains(s, ignoreCase = true) }) {
                foundSensitive += key
            }
        }
        if (foundSensitive.isNotEmpty()) {
            warnings += "CRITICAL: Sensitive field(s) ${foundSensitive.joinToString()} in JWT payload. JWTs are encoded, not encrypted!"
        }

        return JwtInspectionResult(
            validStructure = true,
            headerJson = headerObj.toString(2),
            payloadJson = payloadObj.toString(2),
            algorithm = alg.ifBlank { "unknown" },
            expiresAtIso = expIso,
            isExpired = expired,
            warnings = warnings
        )
    }

    private fun padBase64Url(segment: String): String {
        val rem = segment.length % 4
        return if (rem == 0) segment else segment + "=".repeat(4 - rem)
    }
}

enum class CvssAttackVector(val code: String, val label: String, val weight: Double) {
    NETWORK("N", "Network", 0.85),
    ADJACENT("A", "Adjacent", 0.62),
    LOCAL("L", "Local", 0.55),
    PHYSICAL("P", "Physical", 0.20)
}

enum class CvssAttackComplexity(val code: String, val label: String, val weight: Double) {
    LOW("L", "Low", 0.77),
    HIGH("H", "High", 0.44)
}

enum class CvssPrivilegesRequired(val code: String, val label: String) {
    NONE("N", "None"),
    LOW("L", "Low"),
    HIGH("H", "High");

    fun weight(scopeChanged: Boolean): Double = when (this) {
        NONE -> 0.85
        LOW -> if (scopeChanged) 0.68 else 0.62
        HIGH -> if (scopeChanged) 0.50 else 0.27
    }
}

enum class CvssUserInteraction(val code: String, val label: String, val weight: Double) {
    NONE("N", "None", 0.85),
    REQUIRED("R", "Required", 0.62)
}

enum class CvssScope(val code: String, val label: String, val changed: Boolean) {
    UNCHANGED("U", "Unchanged", false),
    CHANGED("C", "Changed", true)
}

enum class CvssImpact(val code: String, val label: String, val weight: Double) {
    NONE("N", "None", 0.0),
    LOW("L", "Low", 0.22),
    HIGH("H", "High", 0.56)
}

enum class CvssSeverity(val labelEn: String, val labelAr: String) {
    NONE("None", "معدوم"),
    LOW("Low", "منخفض"),
    MEDIUM("Medium", "متوسط"),
    HIGH("High", "مرتفع"),
    CRITICAL("Critical", "حرج")
}

data class CvssResult(
    val score: Double,
    val severity: CvssSeverity,
    val vector: String
)

object CvssCalculator {
    fun calculate(
        av: CvssAttackVector,
        ac: CvssAttackComplexity,
        pr: CvssPrivilegesRequired,
        ui: CvssUserInteraction,
        scope: CvssScope,
        c: CvssImpact,
        i: CvssImpact,
        a: CvssImpact
    ): CvssResult {
        val iss = 1.0 - ((1.0 - c.weight) * (1.0 - i.weight) * (1.0 - a.weight))
        val impact = if (!scope.changed) {
            6.42 * iss
        } else {
            7.52 * (iss - 0.029) - 3.25 * Math.pow(iss - 0.02, 15.0)
        }
        val exploitability = 8.22 * av.weight * ac.weight * pr.weight(scope.changed) * ui.weight

        val baseScore = if (impact <= 0.0) {
            0.0
        } else if (!scope.changed) {
            roundUp(min(impact + exploitability, 10.0))
        } else {
            roundUp(min(1.08 * (impact + exploitability), 10.0))
        }

        val severity = when {
            baseScore == 0.0 -> CvssSeverity.NONE
            baseScore <= 3.9 -> CvssSeverity.LOW
            baseScore <= 6.9 -> CvssSeverity.MEDIUM
            baseScore <= 8.9 -> CvssSeverity.HIGH
            else -> CvssSeverity.CRITICAL
        }

        val vector = "CVSS:3.1/AV:${av.code}/AC:${ac.code}/PR:${pr.code}/UI:${ui.code}/S:${scope.code}/C:${c.code}/I:${i.code}/A:${a.code}"
        return CvssResult(score = baseScore, severity = severity, vector = vector)
    }

    private fun roundUp(value: Double): Double {
        val intInput = Math.round(value * 100000.0)
        return if (intInput % 10000L == 0L) {
            intInput / 100000.0
        } else {
            ceil(intInput / 10000.0) / 10.0
        }
    }
}

data class HeaderFinding(
    val header: String,
    val status: String,
    val isPass: Boolean
)

object HeaderAndEntropyAnalyzer {
    fun analyzeHeaders(rawHeaders: String): List<HeaderFinding> {
        val map = linkedMapOf<String, String>()
        rawHeaders.lines().forEach { line ->
            val colon = line.indexOf(':')
            if (colon > 0) {
                val key = line.substring(0, colon).trim().lowercase()
                val value = line.substring(colon + 1).trim()
                map[key] = value
            }
        }
        if (map.isEmpty()) return emptyList()

        val findings = mutableListOf<HeaderFinding>()

        fun requireHeader(name: String, okHint: String, missingHint: String) {
            val valStr = map[name.lowercase()]
            if (valStr.isNullOrBlank()) {
                findings += HeaderFinding(name, missingHint, isPass = false)
            } else {
                findings += HeaderFinding(name, "$okHint ($valStr)", isPass = true)
            }
        }

        requireHeader(
            "Strict-Transport-Security",
            "Present",
            "Missing HSTS — add max-age=31536000; includeSubDomains"
        )
        requireHeader(
            "Content-Security-Policy",
            "Present",
            "Missing CSP — restricts XSS and unauthorized script/frame origins"
        )
        val xcto = map["x-content-type-options"]
        findings += if (xcto.equals("nosniff", ignoreCase = true)) {
            HeaderFinding("X-Content-Type-Options", "Properly set to nosniff", isPass = true)
        } else {
            HeaderFinding("X-Content-Type-Options", "Set to 'nosniff' to prevent MIME sniffing", isPass = false)
        }
        requireHeader(
            "X-Frame-Options",
            "Present",
            "Missing clickjacking guard (or set CSP frame-ancestors 'none')"
        )
        requireHeader(
            "Referrer-Policy",
            "Present",
            "Missing Referrer-Policy (recommended: strict-origin-when-cross-origin)"
        )

        val acao = map["access-control-allow-origin"]
        if (acao == "*") {
            findings += HeaderFinding(
                "Access-Control-Allow-Origin",
                "Wildcard '*' detected — restrict origins for authenticated APIs",
                isPass = false
            )
        }
        val poweredBy = map["x-powered-by"]
        if (!poweredBy.isNullOrBlank()) {
            findings += HeaderFinding(
                "X-Powered-By",
                "Exposes framework ($poweredBy) — consider removing to reduce fingerprinting",
                isPass = false
            )
        }

        return findings
    }

    fun estimatePasswordEntropyBits(input: String): Pair<Double, String> {
        if (input.isEmpty()) return 0.0 to "Empty"
        var pool = 0
        if (input.any { it in 'a'..'z' }) pool += 26
        if (input.any { it in 'A'..'Z' }) pool += 26
        if (input.any { it in '0'..'9' }) pool += 10
        if (input.any { !it.isLetterOrDigit() }) pool += 32
        if (pool == 0) pool = 26
        val bits = input.length * log2(pool.toDouble())
        val rating = when {
            bits < 40 -> "Weak (<40 bits)"
            bits < 60 -> "Moderate (40–59 bits)"
            bits < 80 -> "Strong (60–79 bits)"
            else -> "Very Strong (80+ bits)"
        }
        return bits to rating
    }
}

object CryptoAndCodecTools {
    fun encodeBase64(input: String, urlSafe: Boolean = false): String {
        val bytes = input.toByteArray(Charsets.UTF_8)
        return if (urlSafe) {
            Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        } else {
            Base64.getEncoder().encodeToString(bytes)
        }
    }

    fun decodeBase64(input: String): Result<String> = runCatching {
        val clean = input.trim()
        val padded = when (clean.length % 4) {
            0 -> clean
            else -> clean + "=".repeat(4 - (clean.length % 4))
        }
        val bytes = if ('-' in padded || '_' in padded) {
            Base64.getUrlDecoder().decode(padded)
        } else {
            Base64.getDecoder().decode(padded)
        }
        String(bytes, Charsets.UTF_8)
    }

    fun encodeUrl(input: String): String =
        java.net.URLEncoder.encode(input, Charsets.UTF_8.name())

    fun decodeUrl(input: String): Result<String> = runCatching {
        java.net.URLDecoder.decode(input, Charsets.UTF_8.name())
    }

    fun encodeHex(input: String): String =
        input.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }

    fun decodeHex(input: String): Result<String> = runCatching {
        val clean = input.replace(Regex("\\s+"), "")
        require(clean.length % 2 == 0) { "Hex length must be even." }
        val bytes = ByteArray(clean.length / 2) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        String(bytes, Charsets.UTF_8)
    }

    fun sha256Hex(input: String): String = digestHex("SHA-256", input)

    fun sha512Hex(input: String): String = digestHex("SHA-512", input)

    fun hmacSha256Hex(message: String, secret: String): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun digestHex(algorithm: String, input: String): String {
        val digest = java.security.MessageDigest.getInstance(algorithm)
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object CspPolicyBuilder {
    fun build(
        blockInlineScripts: Boolean = true,
        allowSelfStyles: Boolean = true,
        allowSelfImages: Boolean = true,
        blockObjectEmbed: Boolean = true,
        blockFraming: Boolean = true,
        upgradeInsecureRequests: Boolean = true
    ): String {
        val directives = mutableListOf(
            "default-src 'self'",
            if (blockInlineScripts) "script-src 'self'" else "script-src 'self' 'unsafe-inline'",
            if (allowSelfStyles) "style-src 'self'" else "style-src 'self' 'unsafe-inline'",
            if (allowSelfImages) "img-src 'self' data:" else "img-src 'none'"
        )
        if (blockObjectEmbed) directives += "object-src 'none'"
        if (blockFraming) directives += "frame-ancestors 'none'"
        directives += "base-uri 'self'"
        directives += "form-action 'self'"
        if (upgradeInsecureRequests) directives += "upgrade-insecure-requests"
        return "Content-Security-Policy: ${directives.joinToString("; ")}"
    }
}

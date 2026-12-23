package com.cyberai.app.data

import com.cyberai.app.BuildConfig
import okhttp3.CertificatePinner
import java.net.URI

object AppConfig {
    fun supabaseUrl(): String = BuildConfig.SUPABASE_URL.trim()
    fun supabasePublishableKey(): String = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()
    fun workerUrl(): String = BuildConfig.CYBERAI_WORKER_URL.trim().trimEnd('/')
    fun workerCertPins(): List<String> = BuildConfig.WORKER_CERT_PINS
        .split(',')
        .map { it.trim() }
        .filter { it.startsWith("sha256/") && !it.contains("DEFAULT_VALUE") }

    fun buildWorkerCertificatePinner(): CertificatePinner? {
        val pins = workerCertPins()
        if (pins.isEmpty()) return null
        val host = runCatching { URI(workerUrl()).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return CertificatePinner.Builder().apply {
            pins.forEach { add(host, it) }
        }.build()
    }

    fun isConfiguredUrl(value: String): Boolean =
        value.startsWith("https://") && !value.contains("DEFAULT_VALUE")

    fun isConfiguredKey(value: String): Boolean =
        value.isNotBlank() && !value.contains("DEFAULT_VALUE")

    fun isSupabaseConfigured(): Boolean =
        isConfiguredUrl(supabaseUrl()) && isConfiguredKey(supabasePublishableKey())

    fun isWorkerConfigured(): Boolean =
        isConfiguredUrl(workerUrl())

    fun requireSupabaseConfig(): Pair<String, String> {
        val url = supabaseUrl()
        val key = supabasePublishableKey()
        require(isConfiguredUrl(url)) {
            "SUPABASE_URL is missing. Configure it in the Secrets panel."
        }
        require(isConfiguredKey(key)) {
            "SUPABASE_PUBLISHABLE_KEY is missing. Configure it in the Secrets panel."
        }
        return url to key
    }

    fun requireWorkerUrl(): String {
        val url = workerUrl()
        require(isConfiguredUrl(url)) {
            "CYBERAI_WORKER_URL is missing. Configure it in the Secrets panel."
        }
        return url
    }
}

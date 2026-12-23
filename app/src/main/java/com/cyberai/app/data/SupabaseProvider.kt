package com.cyberai.app.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.serialization.json.Json

object SupabaseProvider {
    val client: SupabaseClient by lazy {
        val (url, key) = AppConfig.requireSupabaseConfig()
        createSupabaseClient(
            supabaseUrl = url,
            supabaseKey = key
        ) {
            defaultSerializer = KotlinXSerializer(
                Json {
                    ignoreUnknownKeys = true
                    encodeDefaults = true
                }
            )
            install(Auth) {
                scheme = "com.cyberai.app"
                host = "login-callback"
                flowType = FlowType.PKCE
            }
            install(Postgrest)
        }
    }
}

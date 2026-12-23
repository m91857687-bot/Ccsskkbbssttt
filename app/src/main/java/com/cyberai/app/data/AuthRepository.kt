package com.cyberai.app.data

import com.cyberai.app.model.AuthenticatedUser
import com.cyberai.app.model.SessionExpiredException
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Github
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.status.SessionStatus

interface AuthGateway {
    suspend fun signInWithGoogle()
    suspend fun signInWithGitHub()
    suspend fun currentSessionUser(): AuthenticatedUser?
    suspend fun requireAuthenticatedUser(): AuthenticatedUser
    suspend fun refreshSession(): AuthenticatedUser
    suspend fun signOut()
}

class SupabaseAuthRepository : AuthGateway {
    private val auth get() = SupabaseProvider.client.auth

    override suspend fun signInWithGoogle() {
        AppConfig.requireSupabaseConfig()
        auth.signInWith(Google)
    }

    override suspend fun signInWithGitHub() {
        AppConfig.requireSupabaseConfig()
        auth.signInWith(Github)
    }

    override suspend fun currentSessionUser(): AuthenticatedUser? {
        if (!AppConfig.isSupabaseConfigured()) return null
        auth.awaitInitialization()
        var session = auth.currentSessionOrNull() ?: return null
        if (session.expiresIn <= 30) {
            try {
                auth.refreshCurrentSession()
                session = auth.currentSessionOrNull() ?: return null
            } catch (_: Exception) {
                if (auth.sessionStatus.value is SessionStatus.NotAuthenticated) {
                    return null
                }
            }
        }
        val user = session.user ?: return null
        val userId = user.id
        if (userId.isBlank() || session.accessToken.isBlank()) return null

        val provider = user.appMetadata
            ?.get("provider")
            ?.toString()
            ?.trim('"')

        return AuthenticatedUser(
            id = userId,
            email = user.email,
            provider = provider,
            accessToken = session.accessToken
        )
    }

    override suspend fun requireAuthenticatedUser(): AuthenticatedUser {
        return currentSessionUser()
            ?: throw SessionExpiredException("You are not signed in or your session has expired. Please sign in again.")
    }

    override suspend fun refreshSession(): AuthenticatedUser {
        AppConfig.requireSupabaseConfig()
        auth.refreshCurrentSession()
        return currentSessionUser()
            ?: throw SessionExpiredException("Could not refresh your session. Please sign in again.")
    }

    override suspend fun signOut() {
        if (!AppConfig.isSupabaseConfigured()) return
        auth.signOut()
    }
}

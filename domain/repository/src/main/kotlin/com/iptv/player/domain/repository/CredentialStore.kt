package com.iptv.player.domain.repository

import com.iptv.player.domain.model.PlaylistCredentialReference

/**
 * Secrets for a playlist source. Never persisted in plaintext Room tables or DataStore.
 */
sealed interface ProviderCredentials {
    data class M3uUrl(val url: String) : ProviderCredentials
    data class M3uLocal(val storedFileName: String) : ProviderCredentials
    data class Xtream(
        val serverUrl: String,
        val username: String,
        val password: String,
    ) : ProviderCredentials
}

/**
 * Encrypted storage abstraction backed by Android Keystore.
 */
interface CredentialStore {
    suspend fun save(reference: PlaylistCredentialReference, credentials: ProviderCredentials)
    suspend fun load(reference: PlaylistCredentialReference): ProviderCredentials?
    suspend fun delete(reference: PlaylistCredentialReference)
}

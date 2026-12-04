package com.iptv.player.core.security

import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.repository.CredentialStore
import com.iptv.player.domain.repository.ProviderCredentials
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private sealed interface StoredCredentialPayload {
    @Serializable
    @SerialName("m3u_url")
    data class M3uUrl(val url: String) : StoredCredentialPayload

    @Serializable
    @SerialName("m3u_local")
    data class M3uLocal(val storedFileName: String) : StoredCredentialPayload

    @Serializable
    @SerialName("xtream")
    data class Xtream(
        val serverUrl: String,
        val username: String,
        val password: String,
    ) : StoredCredentialPayload
}

class EncryptedCredentialStore(
    private val storageDir: File,
    private val cipher: SecretCipher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CredentialStore {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun save(
        reference: PlaylistCredentialReference,
        credentials: ProviderCredentials,
    ) = withContext(ioDispatcher) {
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }
        val payload = when (credentials) {
            is ProviderCredentials.M3uUrl -> StoredCredentialPayload.M3uUrl(credentials.url)
            is ProviderCredentials.M3uLocal -> StoredCredentialPayload.M3uLocal(credentials.storedFileName)
            is ProviderCredentials.Xtream -> StoredCredentialPayload.Xtream(
                serverUrl = credentials.serverUrl,
                username = credentials.username,
                password = credentials.password,
            )
        }
        val serialized = json.encodeToString(payload).encodeToByteArray()
        val encrypted = cipher.encrypt(serialized)
        val targetFile = resolveCredentialFile(reference)
        val tempFile = File(storageDir, "${targetFile.name}.tmp")
        tempFile.writeBytes(encrypted)
        if (targetFile.exists()) {
            targetFile.delete()
        }
        check(tempFile.renameTo(targetFile)) { "Failed to persist encrypted credential file" }
    }

    override suspend fun load(reference: PlaylistCredentialReference): ProviderCredentials? =
        withContext(ioDispatcher) {
            val file = resolveCredentialFile(reference)
            if (!file.exists()) return@withContext null
            val decrypted = cipher.decrypt(file.readBytes()).decodeToString()
            when (val payload = json.decodeFromString<StoredCredentialPayload>(decrypted)) {
                is StoredCredentialPayload.M3uUrl -> ProviderCredentials.M3uUrl(payload.url)
                is StoredCredentialPayload.M3uLocal -> ProviderCredentials.M3uLocal(payload.storedFileName)
                is StoredCredentialPayload.Xtream -> ProviderCredentials.Xtream(
                    serverUrl = payload.serverUrl,
                    username = payload.username,
                    password = payload.password,
                )
            }
        }

    override suspend fun delete(reference: PlaylistCredentialReference) {
        withContext(ioDispatcher) {
            val file = resolveCredentialFile(reference)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    private fun resolveCredentialFile(reference: PlaylistCredentialReference): File {
        val id = reference.referenceId
        require(SAFE_ID_REGEX.matches(id)) { "Invalid credential reference ID" }
        return File(storageDir, "$id.enc")
    }

    companion object {
        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,64}$")
    }
}

package com.iptv.player.core.security

import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.repository.ProviderCredentials
import java.io.File
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EncryptedCredentialStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class JvmAesGcmCipher : SecretCipher {
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256, SecureRandom())
        }.generateKey()

        override fun encrypt(plaintext: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val out = cipher.doFinal(plaintext)
            return ByteBuffer.allocate(4 + iv.size + out.size)
                .putInt(iv.size)
                .put(iv)
                .put(out)
                .array()
        }

        override fun decrypt(ciphertextWithIv: ByteArray): ByteArray {
            val buf = ByteBuffer.wrap(ciphertextWithIv)
            val ivLen = buf.int
            val iv = ByteArray(ivLen).also { buf.get(it) }
            val ct = ByteArray(buf.remaining()).also { buf.get(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            return cipher.doFinal(ct)
        }
    }

    @Test
    fun `save and load Xtream credentials encrypts on disk and roundtrips`() = runTest {
        val dir = tempFolder.newFolder("creds")
        val store = EncryptedCredentialStore(dir, JvmAesGcmCipher())
        val ref = PlaylistCredentialReference("pl-xtream-1")
        val creds = ProviderCredentials.Xtream(
            serverUrl = "https://panel.example.com:8443",
            username = "demo_user",
            password = "super_secret_password_99",
        )

        store.save(ref, creds)

        val encryptedFile = File(dir, "pl-xtream-1.enc")
        assertTrue(encryptedFile.exists())
        val rawBytes = encryptedFile.readBytes().decodeToString()
        assertFalse(rawBytes.contains("super_secret_password_99"))
        assertFalse(rawBytes.contains("demo_user"))

        val loaded = store.load(ref)
        assertEquals(creds, loaded)
    }

    @Test
    fun `delete removes stored credential file`() = runTest {
        val dir = tempFolder.newFolder("creds-del")
        val store = EncryptedCredentialStore(dir, JvmAesGcmCipher())
        val ref = PlaylistCredentialReference("pl-m3u-1")
        store.save(ref, ProviderCredentials.M3uUrl("https://example.com/list.m3u8"))

        store.delete(ref)
        assertNull(store.load(ref))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects path traversal in credential reference id`() = runTest {
        val dir = tempFolder.newFolder("creds-bad")
        val store = EncryptedCredentialStore(dir, JvmAesGcmCipher())
        store.load(PlaylistCredentialReference("../evil"))
    }
}

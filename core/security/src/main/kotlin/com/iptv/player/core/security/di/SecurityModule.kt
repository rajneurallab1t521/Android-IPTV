package com.iptv.player.core.security.di

import android.content.Context
import com.iptv.player.core.security.EncryptedCredentialStore
import com.iptv.player.core.security.KeystoreSecretCipher
import com.iptv.player.core.security.SecretCipher
import com.iptv.player.domain.repository.CredentialStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SecurityModule {

    @Provides
    @Singleton
    fun provideSecretCipher(): SecretCipher = KeystoreSecretCipher()

    @Provides
    @Singleton
    fun provideCredentialStore(
        @ApplicationContext context: Context,
        cipher: SecretCipher,
    ): CredentialStore = EncryptedCredentialStore(
        storageDir = File(context.filesDir, "secure_credentials"),
        cipher = cipher,
    )
}

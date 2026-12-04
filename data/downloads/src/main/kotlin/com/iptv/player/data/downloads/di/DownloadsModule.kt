package com.iptv.player.data.downloads.di

import android.content.Context
import com.iptv.player.data.downloads.DownloadEligibilityPolicy
import com.iptv.player.data.downloads.StorageManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DownloadsModule {

    @Provides
    @Singleton
    fun provideDownloadEligibilityPolicy(): DownloadEligibilityPolicy = DownloadEligibilityPolicy()

    @Provides
    @Singleton
    fun provideStorageManager(@ApplicationContext context: Context): StorageManager =
        StorageManager.createFromContext(context)
}

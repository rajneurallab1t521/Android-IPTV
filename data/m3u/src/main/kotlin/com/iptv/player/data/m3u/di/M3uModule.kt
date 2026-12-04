package com.iptv.player.data.m3u.di

import com.iptv.player.data.m3u.M3uParser
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object M3uModule {

    @Provides
    @Singleton
    fun provideM3uParser(): M3uParser = M3uParser()
}

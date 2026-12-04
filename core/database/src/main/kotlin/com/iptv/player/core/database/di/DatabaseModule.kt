package com.iptv.player.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.iptv.player.core.database.IptvDatabase
import com.iptv.player.core.database.dao.CatalogueDao
import com.iptv.player.core.database.dao.DownloadDao
import com.iptv.player.core.database.dao.EpgDao
import com.iptv.player.core.database.dao.PlaylistDao
import com.iptv.player.core.database.dao.UserActivityDao
import com.iptv.player.core.database.repository.RoomCatalogueRepository
import com.iptv.player.core.database.repository.RoomDownloadRepository
import com.iptv.player.core.database.repository.RoomEpgRepository
import com.iptv.player.core.database.repository.RoomPlaylistRepository
import com.iptv.player.core.database.repository.RoomUserActivityRepository
import com.iptv.player.domain.repository.CatalogueRepository
import com.iptv.player.domain.repository.DownloadRepository
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.UserActivityRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE playlists ADD COLUMN allowVodDownloads INTEGER NOT NULL DEFAULT 0")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): IptvDatabase =
        Room.databaseBuilder(context, IptvDatabase::class.java, "iptv_player.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides fun providePlaylistDao(db: IptvDatabase): PlaylistDao = db.playlistDao()
    @Provides fun provideCatalogueDao(db: IptvDatabase): CatalogueDao = db.catalogueDao()
    @Provides fun provideEpgDao(db: IptvDatabase): EpgDao = db.epgDao()
    @Provides fun provideUserActivityDao(db: IptvDatabase): UserActivityDao = db.userActivityDao()
    @Provides fun provideDownloadDao(db: IptvDatabase): DownloadDao = db.downloadDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseBindingsModule {
    @Binds @Singleton abstract fun bindPlaylistRepository(impl: RoomPlaylistRepository): PlaylistRepository
    @Binds @Singleton abstract fun bindCatalogueRepository(impl: RoomCatalogueRepository): CatalogueRepository
    @Binds @Singleton abstract fun bindEpgRepository(impl: RoomEpgRepository): EpgRepository
    @Binds @Singleton abstract fun bindUserActivityRepository(impl: RoomUserActivityRepository): UserActivityRepository
    @Binds @Singleton abstract fun bindDownloadRepository(impl: RoomDownloadRepository): DownloadRepository
}

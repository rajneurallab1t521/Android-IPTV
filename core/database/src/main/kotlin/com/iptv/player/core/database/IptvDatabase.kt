package com.iptv.player.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.iptv.player.core.database.dao.CatalogueDao
import com.iptv.player.core.database.dao.DownloadDao
import com.iptv.player.core.database.dao.EpgDao
import com.iptv.player.core.database.dao.PlaylistDao
import com.iptv.player.core.database.dao.UserActivityDao
import com.iptv.player.core.database.entity.CategoryEntity
import com.iptv.player.core.database.entity.ChannelEntity
import com.iptv.player.core.database.entity.DownloadItemEntity
import com.iptv.player.core.database.entity.EpgChannelEntity
import com.iptv.player.core.database.entity.EpgProgramEntity
import com.iptv.player.core.database.entity.EpisodeEntity
import com.iptv.player.core.database.entity.FavoriteEntity
import com.iptv.player.core.database.entity.MovieEntity
import com.iptv.player.core.database.entity.PlaybackHistoryEntity
import com.iptv.player.core.database.entity.PlaylistEntity
import com.iptv.player.core.database.entity.SeriesEntity
import com.iptv.player.core.database.entity.WatchProgressEntity

@Database(
    entities = [
        PlaylistEntity::class,
        CategoryEntity::class,
        ChannelEntity::class,
        MovieEntity::class,
        SeriesEntity::class,
        EpisodeEntity::class,
        EpgChannelEntity::class,
        EpgProgramEntity::class,
        FavoriteEntity::class,
        WatchProgressEntity::class,
        PlaybackHistoryEntity::class,
        DownloadItemEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class IptvDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun catalogueDao(): CatalogueDao
    abstract fun epgDao(): EpgDao
    abstract fun userActivityDao(): UserActivityDao
    abstract fun downloadDao(): DownloadDao
}

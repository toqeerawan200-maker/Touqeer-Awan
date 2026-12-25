package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "favorites",
    indices = [Index("addedAt")],
)
data class FavoriteEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val subtitle: String,
    val kind: String,
    val durationMs: Long,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlists",
    indices = [Index("createdAt")],
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "uri"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index(value = ["playlistId", "addedAt"])],
)
data class PlaylistItemEntity(
    val playlistId: Long,
    val uri: String,
    val title: String,
    val subtitle: String,
    val kind: String,
    val durationMs: Long,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playback_progress",
    indices = [Index("updatedAt")],
)
data class PlaybackProgressEntity(
    @PrimaryKey val uri: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "locked_media",
    indices = [Index("lockedAt")],
)
data class LockedMediaEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val subtitle: String,
    val kind: String,
    val durationMs: Long,
    val lockedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "media_tags",
    indices = [Index("updatedAt")],
)
data class MediaTagEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val lyrics: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

// Phase 5 entities (v4)
@Entity(
    tableName = "recycle_bin",
    indices = [Index("deletedAt")],
)
data class RecycleBinEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val subtitle: String,
    val folderName: String,
    val kind: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val deletedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "video_bookmarks",
    indices = [Index("uri"), Index(value = ["uri", "positionMs"])],
)
data class VideoBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playback_history",
    indices = [Index("playedAt")],
)
data class PlaybackHistoryEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val subtitle: String,
    val folderName: String,
    val kind: String,
    val durationMs: Long,
    val playedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "stream_history",
    indices = [Index("lastPlayedAt")],
)
data class StreamHistoryEntity(
    @PrimaryKey val url: String,
    val title: String,
    val lastPlayedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "video_track_prefs")
data class VideoTrackPrefsEntity(
    @PrimaryKey val uri: String,
    val speed: Float = 1.0f,
    val subtitleLang: String? = null,
    val audioLang: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "folder_prefs")
data class FolderPrefEntity(
    @PrimaryKey val key: String,
    val sortOption: String? = null,
    val eqPresetName: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Dao
interface LibraryDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE uri = :uri")
    suspend fun deleteFavorite(uri: String)

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(entity: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("SELECT * FROM playlist_items ORDER BY addedAt DESC")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY addedAt ASC")
    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistItem(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND uri = :uri")
    suspend fun deletePlaylistItem(playlistId: Long, uri: String)

    @Query("SELECT * FROM playback_progress ORDER BY updatedAt DESC")
    fun observeAllProgress(): Flow<List<PlaybackProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: PlaybackProgressEntity)

    @Query("SELECT positionMs FROM playback_progress WHERE uri = :uri LIMIT 1")
    suspend fun getProgressPosition(uri: String): Long?

    @Query("DELETE FROM playback_progress WHERE uri = :uri")
    suspend fun deleteProgress(uri: String)

    // Private Vault
    @Query("SELECT * FROM locked_media ORDER BY lockedAt DESC")
    fun observeLockedMedia(): Flow<List<LockedMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLockedMedia(entity: LockedMediaEntity)

    @Query("DELETE FROM locked_media WHERE uri = :uri")
    suspend fun deleteLockedMedia(uri: String)

    // Custom Lyrics & Tag overrides
    @Query("SELECT * FROM media_tags")
    fun observeAllMediaTags(): Flow<List<MediaTagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMediaTag(entity: MediaTagEntity)

    @Query("DELETE FROM media_tags WHERE uri = :uri")
    suspend fun deleteMediaTag(uri: String)

    // Recycle Bin (30-day retention)
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAt DESC")
    fun observeRecycleBin(): Flow<List<RecycleBinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecycleBinItem(entity: RecycleBinEntity)

    @Query("DELETE FROM recycle_bin WHERE uri = :uri")
    suspend fun deleteFromRecycleBin(uri: String)

    @Query("DELETE FROM recycle_bin WHERE deletedAt < :cutoffMs")
    suspend fun purgeExpiredRecycleBin(cutoffMs: Long)

    @Query("DELETE FROM recycle_bin")
    suspend fun emptyRecycleBin()

    // Video Bookmarks
    @Query("SELECT * FROM video_bookmarks WHERE uri = :uri ORDER BY positionMs ASC")
    fun observeBookmarksForUri(uri: String): Flow<List<VideoBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(entity: VideoBookmarkEntity): Long

    @Query("DELETE FROM video_bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    // Playback History
    @Query("SELECT * FROM playback_history ORDER BY playedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<PlaybackHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history")
    suspend fun clearHistory()

    // Network Stream History
    @Query("SELECT * FROM stream_history ORDER BY lastPlayedAt DESC LIMIT 30")
    fun observeStreamHistory(): Flow<List<StreamHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreamHistory(entity: StreamHistoryEntity)

    @Query("DELETE FROM stream_history WHERE url = :url")
    suspend fun deleteStreamHistory(url: String)

    // Per-video track preferences (speed, subtitle, audio)
    @Query("SELECT * FROM video_track_prefs WHERE uri = :uri LIMIT 1")
    suspend fun getVideoTrackPrefs(uri: String): VideoTrackPrefsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoTrackPrefs(entity: VideoTrackPrefsEntity)

    // Per-folder sort & EQ overrides
    @Query("SELECT * FROM folder_prefs")
    fun observeFolderPrefs(): Flow<List<FolderPrefEntity>>

    @Query("SELECT * FROM folder_prefs WHERE `key` = :key LIMIT 1")
    suspend fun getFolderPref(key: String): FolderPrefEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolderPref(entity: FolderPrefEntity)
}

@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        PlaybackProgressEntity::class,
        LockedMediaEntity::class,
        MediaTagEntity::class,
        RecycleBinEntity::class,
        VideoBookmarkEntity::class,
        PlaybackHistoryEntity::class,
        StreamHistoryEntity::class,
        VideoTrackPrefsEntity::class,
        FolderPrefEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `locked_media` (
                        `uri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `lockedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`uri`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_tags` (
                        `uri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `lyrics` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`uri`)
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorites_addedAt` ON `favorites` (`addedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlists_createdAt` ON `playlists` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_items_playlistId_addedAt` ON `playlist_items` (`playlistId`, `addedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playback_progress_updatedAt` ON `playback_progress` (`updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_locked_media_lockedAt` ON `locked_media` (`lockedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_tags_updatedAt` ON `media_tags` (`updatedAt`)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recycle_bin` (
                        `uri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `folderName` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`uri`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recycle_bin_deletedAt` ON `recycle_bin` (`deletedAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `uri` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_bookmarks_uri` ON `video_bookmarks` (`uri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_bookmarks_uri_positionMs` ON `video_bookmarks` (`uri`, `positionMs`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playback_history` (
                        `uri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `folderName` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `playedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`uri`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playback_history_playedAt` ON `playback_history` (`playedAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stream_history` (
                        `url` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`url`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stream_history_lastPlayedAt` ON `stream_history` (`lastPlayedAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_track_prefs` (
                        `uri` TEXT NOT NULL,
                        `speed` REAL NOT NULL,
                        `subtitleLang` TEXT,
                        `audioLang` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`uri`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `folder_prefs` (
                        `key` TEXT NOT NULL,
                        `sortOption` TEXT,
                        `eqPresetName` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`key`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "veloplay.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

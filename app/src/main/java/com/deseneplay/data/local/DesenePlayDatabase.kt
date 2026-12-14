package com.deseneplay.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.deseneplay.data.local.dao.EpisodeDao
import com.deseneplay.data.local.dao.FavoriteDao
import com.deseneplay.data.local.dao.ProfileDao
import com.deseneplay.data.local.dao.ProgramDao
import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.dao.WatchHistoryDao
import com.deseneplay.data.local.entities.EpisodeEntity
import com.deseneplay.data.local.entities.FavoriteEntity
import com.deseneplay.data.local.entities.ProfileEntity
import com.deseneplay.data.local.entities.ProgramCacheEntity
import com.deseneplay.data.local.entities.ProgramSlotEntity
import com.deseneplay.data.local.entities.ShowEntity
import com.deseneplay.data.local.entities.WatchHistoryEntity

@Database(
    entities = [
        ShowEntity::class,
        EpisodeEntity::class,
        WatchHistoryEntity::class,
        FavoriteEntity::class,
        ProfileEntity::class,
        ProgramCacheEntity::class,
        ProgramSlotEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class DesenePlayDatabase : RoomDatabase() {

    abstract fun showDao(): ShowDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun profileDao(): ProfileDao
    abstract fun programDao(): ProgramDao

    companion object {
        @Volatile
        private var INSTANCE: DesenePlayDatabase? = null

        fun getDatabase(context: Context): DesenePlayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DesenePlayDatabase::class.java,
                    "deseneplay.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /** Stores the decoded TV guide so a cold start does not re-parse 6.4 MB. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `program_slots` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`channel` TEXT NOT NULL, " +
                        "`start_epoch_sec` INTEGER NOT NULL, " +
                        "`end_epoch_sec` INTEGER NOT NULL, " +
                        "`show_id` TEXT NOT NULL, " +
                        "`show_title` TEXT NOT NULL, " +
                        "`show_slug` TEXT NOT NULL, " +
                        "`season` INTEGER, `number` INTEGER, `available` INTEGER)",
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `program_cache` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`day_label` TEXT NOT NULL, " +
                        "`now_epoch_sec` INTEGER NOT NULL, " +
                        "`fetched_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }

        /** Adds the local account and its profiles; existing data is untouched. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `accounts` (" +
                        "`email` TEXT NOT NULL, " +
                        "`display_name` TEXT NOT NULL, " +
                        "`password_hash` TEXT NOT NULL, " +
                        "`password_salt` TEXT NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`email`))",
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `profiles` (" +
                        "`id` TEXT NOT NULL, " +
                        "`account_email` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`avatar_index` INTEGER NOT NULL, " +
                        "`kids` INTEGER NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_profiles_account_email` " +
                        "ON `profiles` (`account_email`)",
                )
            }
        }

        /**
         * Drops accounts and email/password columns. The existing profiles are
         * copied across, so a viewer who already had one keeps its name, avatar
         * and kids flag. The old accounts table is no longer read.
         */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `profiles_new` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`avatar_index` INTEGER NOT NULL, " +
                        "`kids` INTEGER NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                database.execSQL(
                    "INSERT OR IGNORE INTO `profiles_new` " +
                        "(`id`, `name`, `avatar_index`, `kids`, `created_at`) " +
                        "SELECT `id`, `name`, `avatar_index`, `kids`, `created_at` FROM `profiles`",
                )
                database.execSQL("DROP TABLE `profiles`")
                database.execSQL("ALTER TABLE `profiles_new` RENAME TO `profiles`")
                database.execSQL("DROP TABLE IF EXISTS `accounts`")
            }
        }
    }
}

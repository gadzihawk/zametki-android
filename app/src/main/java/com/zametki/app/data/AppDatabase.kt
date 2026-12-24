package com.zametki.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [NoteEntity::class, CategoryEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `checklistJson` TEXT NOT NULL,
                        `imagePathsJson` TEXT NOT NULL,
                        `isFullBleedImage` INTEGER NOT NULL,
                        `coverConfigJson` TEXT,
                        `colorIndex` INTEGER NOT NULL,
                        `categoryId` INTEGER,
                        `isPinned` INTEGER NOT NULL,
                        `decorationType` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `notes_new` (
                        `id`, `title`, `content`, `checklistJson`, `imagePathsJson`,
                        `isFullBleedImage`, `coverConfigJson`, `colorIndex`, `categoryId`,
                        `isPinned`, `decorationType`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`, `title`, `content`, `checklistJson`, `imagePathsJson`,
                        `isFullBleedImage`, NULL, `colorIndex`, `categoryId`,
                        `isPinned`, `decorationType`, `createdAt`, `updatedAt`
                    FROM `notes`
                    WHERE NOT (`audioPath` IS NOT NULL AND `content` = '' AND `checklistJson` = '[]' AND `imagePathsJson` = '[]')
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `notes`")
                db.execSQL("ALTER TABLE `notes_new` RENAME TO `notes`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_isPinned_updatedAt` ON `notes` (`isPinned`, `updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_categoryId` ON `notes` (`categoryId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `notes` ADD COLUMN `textBlocksJson` TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `notes` ADD COLUMN `checklistBlocksJson` TEXT NOT NULL DEFAULT '[]'"
                )
                db.execSQL(
                    "ALTER TABLE `categories` ADD COLUMN `isGridLayout` INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "zametki_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

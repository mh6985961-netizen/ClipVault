package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.CollectionIcons

@Database(
    entities = [
        ClipEntity::class,
        CollectionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class ClipVaultDatabase : RoomDatabase() {

    abstract fun clipDao(): ClipDao
    abstract fun collectionDao(): CollectionDao

    companion object {
        const val DATABASE_NAME = "clipvault.db"

        @Volatile
        private var INSTANCE: ClipVaultDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_clips_updated_at` ON `clips` (`updated_at`)")
            }
        }

        /**
         * Explicit migrations registry for future schema revisions without destructive data loss.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        fun getInstance(context: Context): ClipVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClipVaultDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun createInMemory(context: Context): ClipVaultDatabase =
            Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                ClipVaultDatabase::class.java,
            )
                .allowMainThreadQueries()
                .build()

        fun defaultCollections(now: Long = System.currentTimeMillis()): List<CollectionEntity> = listOf(
            CollectionEntity(
                name = "General",
                iconKey = CollectionIcons.FOLDER,
                colorArgb = 0xFF006A6A,
                isDefault = true,
                sortOrder = 0,
                createdAt = now,
            ),
            CollectionEntity(
                name = "Links",
                iconKey = CollectionIcons.LINK,
                colorArgb = 0xFF1E539B,
                isDefault = true,
                sortOrder = 1,
                createdAt = now,
            ),
            CollectionEntity(
                name = "Work Notes",
                iconKey = CollectionIcons.WORK,
                colorArgb = 0xFF9C4418,
                isDefault = true,
                sortOrder = 2,
                createdAt = now,
            ),
            CollectionEntity(
                name = "Code & Snippets",
                iconKey = CollectionIcons.CODE,
                colorArgb = 0xFF1F6A4A,
                isDefault = true,
                sortOrder = 3,
                createdAt = now,
            ),
        )
    }
}

package com.alper.trashphotos.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [PhotoEntity::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun photoDao(): PhotoDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE photos ADD COLUMN textSnippet TEXT")
                db.execSQL("ALTER TABLE photos ADD COLUMN reviewedAt INTEGER")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE photos ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE photos ADD COLUMN mlAttempts INTEGER NOT NULL DEFAULT 0")
                // Eski sürüm hatayı "hiçbir şey yok" diye yazıyordu; tamamen boş sonuçlar yeniden taranır.
                db.execSQL(
                    """UPDATE photos SET scanStage = 1, charCount = NULL, faceCount = NULL,
                       foodScore = NULL, hasBarcode = NULL
                       WHERE scanStage = 2 AND charCount = 0 AND faceCount = 0
                       AND hasBarcode = 0 AND labels IS NULL""",
                )
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "trashphotos.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .fallbackToDestructiveMigration()
                .build()
    }
}

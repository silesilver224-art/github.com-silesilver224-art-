package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MusicProjectEntity::class],
    version = 2,
    exportSchema = false
)
abstract class PersonallyMusicDatabase : RoomDatabase() {
    abstract fun musicProjectDao(): MusicProjectDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE music_projects ADD COLUMN subgenre TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var instance: PersonallyMusicDatabase? = null

        fun getInstance(context: Context): PersonallyMusicDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PersonallyMusicDatabase::class.java,
                    "personally_music_library.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

package com.zaraai.assistant.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatThreadEntity::class,
        ChatMessageEntity::class,
        MemoryNoteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZaraDatabase : RoomDatabase() {

    abstract fun zaraDao(): ZaraDao

    companion object {
        @Volatile
        private var INSTANCE: ZaraDatabase? = null

        fun getInstance(context: Context): ZaraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZaraDatabase::class.java,
                    "zara_ai.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

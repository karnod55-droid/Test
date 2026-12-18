package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TranscriptEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GapirDatabase : RoomDatabase() {
    abstract fun transcriptDao(): TranscriptDao

    companion object {
        @Volatile
        private var INSTANCE: GapirDatabase? = null

        fun getInstance(context: Context): GapirDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GapirDatabase::class.java,
                    "gapir_transcripts.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

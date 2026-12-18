package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transcripts")
data class TranscriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val languageCode: String,
    val durationSeconds: Int,
    val sourceType: String = SOURCE_MIC,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val SOURCE_MIC = "MIC"
        const val SOURCE_FILE = "FILE"
    }
}

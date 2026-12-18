package com.example.data

import com.example.data.local.TranscriptDao
import com.example.data.local.TranscriptEntity
import com.example.model.SpeechLanguage
import kotlinx.coroutines.flow.Flow

class TranscriptRepository(private val dao: TranscriptDao) {
    val allTranscripts: Flow<List<TranscriptEntity>> = dao.getAllTranscripts()

    suspend fun saveTranscript(
        text: String,
        language: SpeechLanguage,
        durationSeconds: Int,
        sourceType: String = TranscriptEntity.SOURCE_MIC
    ): Long {
        return dao.insert(
            TranscriptEntity(
                text = text.trim(),
                languageCode = language.code,
                durationSeconds = durationSeconds,
                sourceType = sourceType
            )
        )
    }

    suspend fun updateTranscriptScript(id: Long, convertedText: String, targetLanguage: SpeechLanguage) {
        dao.updateTextAndLanguage(id, convertedText, targetLanguage.code)
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}

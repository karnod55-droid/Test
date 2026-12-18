package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.TranscriptRepository
import com.example.data.UserPreferencesRepository
import com.example.data.local.GapirDatabase
import com.example.data.local.TranscriptEntity
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.SpeechLanguage
import com.example.speech.GapirSpeechRecognizer
import com.example.speech.SpeechErrorKind
import com.example.speech.SpeechEvent
import com.example.util.UzbekScriptConverter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val WAVEFORM_BAR_COUNT = 28

enum class GapirTab {
    RECORDER,
    KEYBOARD,
    HISTORY
}

data class GapirUiState(
    val activeTab: GapirTab = GapirTab.RECORDER,
    val appLanguage: AppLanguage = AppLanguage.RUSSIAN,
    val selectedLanguage: SpeechLanguage = SpeechLanguage.RUSSIAN,
    val isListening: Boolean = false,
    val continuousMode: Boolean = true,
    val speechAvailable: Boolean = true,
    val committedText: String = "",
    val livePartialText: String = "",
    val waveformBars: List<Float> = List(WAVEFORM_BAR_COUNT) { 0.14f },
    val elapsedSeconds: Int = 0,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val historyFilter: SpeechLanguage? = null,
    val searchQuery: String = "",
    val transcripts: List<TranscriptEntity> = emptyList(),
    val filteredTranscripts: List<TranscriptEntity> = emptyList()
) {
    val fullDisplayText: String
        get() = buildString {
            append(committedText)
            if (livePartialText.isNotBlank()) {
                if (committedText.isNotBlank() && !committedText.endsWith(" ") && !committedText.endsWith("\n")) {
                    append(" ")
                }
                append(livePartialText)
            }
        }

    val wordCount: Int
        get() = fullDisplayText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
}

class GapirViewModel(
    application: Application,
    private val transcriptRepository: TranscriptRepository,
    private val preferencesRepository: UserPreferencesRepository
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(GapirUiState())
    val uiState: StateFlow<GapirUiState> = _state.asStateFlow()

    private var shouldKeepListening = false
    private var timerJob: Job? = null
    private var restartJob: Job? = null

    private val speechRecognizer = GapirSpeechRecognizer(application.applicationContext) { event ->
        handleSpeechEvent(event)
    }

    private val strings: AppStrings
        get() = AppStrings.forLanguage(_state.value.appLanguage)

    init {
        _state.update { it.copy(speechAvailable = speechRecognizer.isAvailable()) }

        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _state.update { current ->
                    current.copy(
                        appLanguage = prefs.appLanguage,
                        selectedLanguage = prefs.selectedLanguage,
                        continuousMode = prefs.continuousMode
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                transcriptRepository.allTranscripts,
                _state
            ) { allItems, state ->
                val filtered = allItems.filter { item ->
                    val matchesLang = state.historyFilter == null || item.languageCode == state.historyFilter.code
                    val query = state.searchQuery.trim()
                    val matchesQuery = query.isEmpty() || item.text.contains(query, ignoreCase = true)
                    matchesLang && matchesQuery
                }
                allItems to filtered
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList<TranscriptEntity>() to emptyList()
            ).collect { (allItems, filtered) ->
                _state.update { it.copy(transcripts = allItems, filteredTranscripts = filtered) }
            }
        }
    }

    fun selectTab(tab: GapirTab) {
        _state.update { it.copy(activeTab = tab) }
    }

    fun selectAppLanguage(language: AppLanguage) {
        _state.update { it.copy(appLanguage = language, errorMessage = null) }
        viewModelScope.launch {
            preferencesRepository.setAppLanguage(language)
        }
    }

    fun syncLanguageFromIme() {
        val syncedSpeech = UserPreferencesRepository.readLanguageSync(getApplication())
        val syncedApp = UserPreferencesRepository.readAppLanguageSync(getApplication())
        _state.update { state ->
            state.copy(
                selectedLanguage = syncedSpeech,
                appLanguage = syncedApp
            )
        }
    }

    fun selectLanguage(language: SpeechLanguage) {
        val previous = _state.value.selectedLanguage
        val currentText = _state.value.committedText

        val convertedText = if (previous.isUzbek && language.isUzbek && currentText.isNotBlank()) {
            UzbekScriptConverter.normalizeForUzbek(
                text = currentText,
                toCyrillic = language == SpeechLanguage.UZ_CYRILLIC
            )
        } else {
            currentText
        }

        _state.update {
            it.copy(
                selectedLanguage = language,
                committedText = convertedText,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            preferencesRepository.setSelectedLanguage(language)
        }

        if (_state.value.isListening) {
            restartJob?.cancel()
            speechRecognizer.cancel()
            restartJob = viewModelScope.launch {
                delay(180)
                if (shouldKeepListening) {
                    speechRecognizer.startListening(language)
                }
            }
        }
    }

    fun toggleContinuousMode() {
        val next = !_state.value.continuousMode
        _state.update { it.copy(continuousMode = next) }
        viewModelScope.launch {
            preferencesRepository.setContinuousMode(next)
        }
    }

    fun startRecording() {
        if (_state.value.isListening) return
        val language = _state.value.selectedLanguage
        shouldKeepListening = true
        _state.update {
            it.copy(
                isListening = true,
                livePartialText = "",
                errorMessage = null,
                elapsedSeconds = 0,
                waveformBars = List(WAVEFORM_BAR_COUNT) { 0.18f }
            )
        }
        startTimer()
        speechRecognizer.startListening(language)
    }

    fun stopRecording() {
        shouldKeepListening = false
        restartJob?.cancel()
        stopTimer()
        speechRecognizer.stopListening()

        val remainingPartial = _state.value.livePartialText.trim()
        _state.update { state ->
            val merged = if (remainingPartial.isNotEmpty()) {
                appendPhrase(state.committedText, remainingPartial)
            } else {
                state.committedText
            }
            state.copy(
                isListening = false,
                committedText = merged,
                livePartialText = "",
                waveformBars = List(WAVEFORM_BAR_COUNT) { 0.14f }
            )
        }
    }

    fun updateCommittedText(newText: String) {
        _state.update { it.copy(committedText = newText) }
    }

    fun clearEditor() {
        if (_state.value.isListening) {
            stopRecording()
        }
        _state.update {
            it.copy(
                committedText = "",
                livePartialText = "",
                elapsedSeconds = 0,
                errorMessage = null
            )
        }
    }

    fun toggleUzbekScriptInEditor() {
        val current = _state.value
        val text = current.committedText
        if (text.isBlank()) {
            val nextLang = if (current.selectedLanguage == SpeechLanguage.UZ_CYRILLIC) {
                SpeechLanguage.UZ_LATIN
            } else {
                SpeechLanguage.UZ_CYRILLIC
            }
            selectLanguage(nextLang)
            return
        }

        val targetToCyrillic = when {
            current.selectedLanguage == SpeechLanguage.UZ_LATIN -> true
            current.selectedLanguage == SpeechLanguage.UZ_CYRILLIC -> false
            else -> !UzbekScriptConverter.containsCyrillic(text)
        }
        val converted = UzbekScriptConverter.normalizeForUzbek(text, toCyrillic = targetToCyrillic)
        val nextLang = if (targetToCyrillic) SpeechLanguage.UZ_CYRILLIC else SpeechLanguage.UZ_LATIN

        _state.update {
            it.copy(
                committedText = converted,
                selectedLanguage = if (current.selectedLanguage.isUzbek) nextLang else current.selectedLanguage,
                snackbarMessage = if (targetToCyrillic) {
                    strings.convertedToCyrillicToast
                } else {
                    strings.convertedToLatinToast
                }
            )
        }
        if (current.selectedLanguage.isUzbek) {
            viewModelScope.launch { preferencesRepository.setSelectedLanguage(nextLang) }
        }
    }

    fun saveCurrentTranscript() {
        val current = _state.value
        val text = current.fullDisplayText.trim()
        if (text.isEmpty()) {
            _state.update { it.copy(snackbarMessage = strings.emptySaveToast) }
            return
        }
        viewModelScope.launch {
            transcriptRepository.saveTranscript(
                text = text,
                language = current.selectedLanguage,
                durationSeconds = current.elapsedSeconds,
                sourceType = TranscriptEntity.SOURCE_MIC
            )
            _state.update { it.copy(snackbarMessage = strings.savedToast) }
        }
    }

    fun loadTranscriptIntoEditor(entity: TranscriptEntity) {
        if (_state.value.isListening) {
            stopRecording()
        }
        val lang = SpeechLanguage.fromCode(entity.languageCode)
        _state.update {
            it.copy(
                activeTab = GapirTab.RECORDER,
                selectedLanguage = lang,
                committedText = entity.text,
                livePartialText = "",
                elapsedSeconds = entity.durationSeconds,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            preferencesRepository.setSelectedLanguage(lang)
        }
    }

    fun flipHistoryItemScript(entity: TranscriptEntity) {
        val currentLang = SpeechLanguage.fromCode(entity.languageCode)
        val toCyrillic = when (currentLang) {
            SpeechLanguage.UZ_LATIN -> true
            SpeechLanguage.UZ_CYRILLIC -> false
            else -> !UzbekScriptConverter.containsCyrillic(entity.text)
        }
        val converted = UzbekScriptConverter.normalizeForUzbek(entity.text, toCyrillic = toCyrillic)
        val nextLang = if (toCyrillic) SpeechLanguage.UZ_CYRILLIC else SpeechLanguage.UZ_LATIN
        viewModelScope.launch {
            transcriptRepository.updateTranscriptScript(entity.id, converted, nextLang)
            _state.update {
                it.copy(
                    snackbarMessage = if (toCyrillic) {
                        strings.convertedToCyrillicToast
                    } else {
                        strings.convertedToLatinToast
                    }
                )
            }
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            transcriptRepository.deleteById(id)
            _state.update { it.copy(snackbarMessage = strings.deletedItemToast) }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            transcriptRepository.clearAll()
            _state.update { it.copy(snackbarMessage = strings.clearedHistoryToast) }
        }
    }

    fun setHistoryFilter(language: SpeechLanguage?) {
        _state.update { it.copy(historyFilter = language) }
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun showMessage(message: String) {
        _state.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun handleSpeechEvent(event: SpeechEvent) {
        when (event) {
            SpeechEvent.Ready -> {
                _state.update { it.copy(errorMessage = null) }
            }

            is SpeechEvent.RmsLevel -> {
                _state.update { state ->
                    val shifted = state.waveformBars.drop(1) + event.normalized
                    state.copy(waveformBars = shifted)
                }
            }

            is SpeechEvent.Partial -> {
                val formatted = formatForSelectedLanguage(event.text, _state.value.selectedLanguage)
                _state.update { it.copy(livePartialText = formatted) }
            }

            is SpeechEvent.Final -> {
                val formatted = formatForSelectedLanguage(event.text, _state.value.selectedLanguage)
                val keepGoing = shouldKeepListening && _state.value.continuousMode

                _state.update { state ->
                    val updatedCommitted = if (formatted.isNotBlank()) {
                        appendPhrase(state.committedText, formatted)
                    } else {
                        state.committedText
                    }
                    state.copy(
                        committedText = updatedCommitted,
                        livePartialText = "",
                        isListening = keepGoing
                    )
                }

                if (keepGoing) {
                    scheduleContinuousRestart(delayMs = 220L)
                } else {
                    shouldKeepListening = false
                    stopTimer()
                    _state.update { it.copy(waveformBars = List(WAVEFORM_BAR_COUNT) { 0.14f }) }
                }
            }

            is SpeechEvent.Error -> {
                if (event.isRecoverableSilence && shouldKeepListening && _state.value.continuousMode) {
                    scheduleContinuousRestart(delayMs = 350L)
                } else {
                    shouldKeepListening = false
                    stopTimer()
                    val localizedError = when (event.kind) {
                        SpeechErrorKind.SERVICE_UNAVAILABLE -> strings.speechUnavailable
                        SpeechErrorKind.START_FAILED -> strings.speechStartError
                        SpeechErrorKind.RECOGNIZER_CODE -> strings.speechErrorMessage(event.code)
                    }
                    _state.update {
                        it.copy(
                            isListening = false,
                            livePartialText = "",
                            errorMessage = localizedError,
                            waveformBars = List(WAVEFORM_BAR_COUNT) { 0.14f }
                        )
                    }
                }
            }

            SpeechEvent.Ended -> Unit
        }
    }

    private fun scheduleContinuousRestart(delayMs: Long) {
        restartJob?.cancel()
        restartJob = viewModelScope.launch {
            delay(delayMs)
            if (shouldKeepListening) {
                speechRecognizer.startListening(_state.value.selectedLanguage)
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun formatForSelectedLanguage(raw: String, language: SpeechLanguage): String {
        if (raw.isBlank()) return raw
        return when (language) {
            SpeechLanguage.UZ_LATIN -> UzbekScriptConverter.normalizeForUzbek(raw, toCyrillic = false)
            SpeechLanguage.UZ_CYRILLIC -> UzbekScriptConverter.normalizeForUzbek(raw, toCyrillic = true)
            SpeechLanguage.RUSSIAN, SpeechLanguage.ENGLISH -> raw
        }
    }

    private fun appendPhrase(existing: String, addition: String): String {
        val cleanAdd = addition.trim()
        if (cleanAdd.isEmpty()) return existing
        if (existing.isBlank()) return cleanAdd
        val separator = if (existing.endsWith(" ") || existing.endsWith("\n")) "" else " "
        return "$existing$separator$cleanAdd"
    }

    override fun onCleared() {
        super.onCleared()
        shouldKeepListening = false
        restartJob?.cancel()
        timerJob?.cancel()
        speechRecognizer.destroy()
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = GapirDatabase.getInstance(application)
            val transcriptRepo = TranscriptRepository(db.transcriptDao())
            val prefsRepo = UserPreferencesRepository(application)
            return GapirViewModel(application, transcriptRepo, prefsRepo) as T
        }
    }
}

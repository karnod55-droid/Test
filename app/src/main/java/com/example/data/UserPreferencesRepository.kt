package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.SpeechLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gapirDataStore: DataStore<Preferences> by preferencesDataStore(name = "gapir_prefs")

data class GapirPreferences(
    val appLanguage: AppLanguage = AppLanguage.RUSSIAN,
    val selectedLanguage: SpeechLanguage = SpeechLanguage.RUSSIAN,
    val continuousMode: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SELECTED_LANGUAGE = stringPreferencesKey("selected_language")
        val CONTINUOUS_MODE = booleanPreferencesKey("continuous_mode")
    }

    val preferencesFlow: Flow<GapirPreferences> = context.gapirDataStore.data.map { prefs ->
        val storedAppLang = prefs[Keys.APP_LANGUAGE]
        val appLanguage = if (storedAppLang != null) {
            AppLanguage.fromCode(storedAppLang)
        } else {
            readAppLanguageSync(context)
        }

        val storedSpeechLang = prefs[Keys.SELECTED_LANGUAGE]
        val speechLanguage = if (storedSpeechLang != null) {
            SpeechLanguage.fromCode(storedSpeechLang)
        } else {
            readLanguageSync(context)
        }

        GapirPreferences(
            appLanguage = appLanguage,
            selectedLanguage = speechLanguage,
            continuousMode = prefs[Keys.CONTINUOUS_MODE] ?: true
        )
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        writeAppLanguageSync(context, language)
        context.gapirDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.code
        }
    }

    suspend fun setSelectedLanguage(language: SpeechLanguage) {
        writeLanguageSync(context, language)
        context.gapirDataStore.edit { prefs ->
            prefs[Keys.SELECTED_LANGUAGE] = language.code
        }
    }

    suspend fun setContinuousMode(enabled: Boolean) {
        context.gapirDataStore.edit { prefs ->
            prefs[Keys.CONTINUOUS_MODE] = enabled
        }
    }

    companion object {
        private const val IME_SYNC_PREFS = "gapir_ime_sync"
        private const val KEY_APP_LANG_CODE = "app_language_code"
        private const val KEY_LANG_CODE = "selected_language_code"

        fun readAppLanguageSync(context: Context): AppLanguage {
            val sp = context.getSharedPreferences(IME_SYNC_PREFS, Context.MODE_PRIVATE)
            return AppLanguage.fromCode(sp.getString(KEY_APP_LANG_CODE, AppLanguage.RUSSIAN.code))
        }

        fun writeAppLanguageSync(context: Context, language: AppLanguage) {
            val sp = context.getSharedPreferences(IME_SYNC_PREFS, Context.MODE_PRIVATE)
            sp.edit().putString(KEY_APP_LANG_CODE, language.code).apply()
        }

        fun readLanguageSync(context: Context): SpeechLanguage {
            val sp = context.getSharedPreferences(IME_SYNC_PREFS, Context.MODE_PRIVATE)
            return SpeechLanguage.fromCode(sp.getString(KEY_LANG_CODE, SpeechLanguage.RUSSIAN.code))
        }

        fun writeLanguageSync(context: Context, language: SpeechLanguage) {
            val sp = context.getSharedPreferences(IME_SYNC_PREFS, Context.MODE_PRIVATE)
            sp.edit().putString(KEY_LANG_CODE, language.code).apply()
        }
    }
}

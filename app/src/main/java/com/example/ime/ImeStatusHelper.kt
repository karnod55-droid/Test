package com.example.ime

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

data class ImeStatus(
    val isEnabledInSettings: Boolean,
    val isSelectedAsDefault: Boolean
)

object ImeStatusHelper {

    fun queryStatus(context: Context): ImeStatus {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val expectedComponent = ComponentName(context, GapirVoiceImeService::class.java)
        val expectedIdShort = expectedComponent.flattenToShortString()
        val expectedIdFull = expectedComponent.flattenToString()

        val enabledList = imm?.enabledInputMethodList.orEmpty()
        val isEnabled = enabledList.any { info ->
            info.packageName == context.packageName ||
                info.id == expectedIdShort ||
                info.id == expectedIdFull
        }

        val currentDefault = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD
        ).orEmpty()
        val isSelected = currentDefault == expectedIdShort ||
            currentDefault == expectedIdFull ||
            currentDefault.startsWith("${context.packageName}/")

        return ImeStatus(
            isEnabledInSettings = isEnabled,
            isSelectedAsDefault = isSelected
        )
    }

    fun openInputMethodSettings(context: Context) {
        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun showInputMethodPicker(context: Context) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
    }
}

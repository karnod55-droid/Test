package com.example.ime

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.UserPreferencesRepository
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.SpeechLanguage
import com.example.speech.GapirSpeechRecognizer
import com.example.speech.SpeechErrorKind
import com.example.speech.SpeechEvent
import com.example.util.UzbekScriptConverter

/**
 * System-wide API-free Voice Keyboard (IME) for Gapir.
 * UI language follows the app's selected language (Russian default, Uzbek, English).
 */
class GapirVoiceImeService : InputMethodService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: GapirSpeechRecognizer? = null

    private var appLanguage: AppLanguage = AppLanguage.RUSSIAN
    private var strings: AppStrings = AppStrings.Russian
    private var selectedLanguage: SpeechLanguage = SpeechLanguage.RUSSIAN

    private var isListening = false
    private var isHoldingMic = false
    private var pressDownTimestamp = 0L
    private var lastPartialText = ""
    private var hasCommittedCurrentSession = false

    private var statusTextView: TextView? = null
    private var previewTextView: TextView? = null
    private var waveformView: ImeWaveformView? = null
    private var micButton: LinearLayout? = null
    private var micIconView: ImageView? = null
    private var micLabelView: TextView? = null
    private var permissionButton: TextView? = null
    private var scriptFlipButton: TextView? = null
    private var spaceKeyButton: TextView? = null
    private var actionKeyButton: TextView? = null
    private var switchKbButton: ImageButton? = null
    private var backspaceKeyButton: TextView? = null
    private val langPillViews = mutableMapOf<SpeechLanguage, TextView>()

    private val repeatDeleteRunnable = object : Runnable {
        override fun run() {
            deleteOneChar()
            mainHandler.postDelayed(this, 65L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        reloadSyncedLanguages()
        recognizer = GapirSpeechRecognizer(applicationContext) { event ->
            handleSpeechEvent(event)
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateInputView(): View {
        reloadSyncedLanguages()

        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val bgColor = if (isDark) 0xFF121A1A.toInt() else 0xFFF4F1EA.toInt()
        val cardColor = if (isDark) 0xFF1B2626.toInt() else 0xFFFFFFFF.toInt()
        val keyBgColor = if (isDark) 0xFF233131.toInt() else 0xFFE6E2D8.toInt()
        val inkPrimary = if (isDark) 0xFFEDF2F1.toInt() else 0xFF141A19.toInt()
        val inkMuted = if (isDark) 0xFF9BA9A7.toInt() else 0xFF53605E.toInt()
        val tealColor = if (isDark) 0xFF3CD4C8.toInt() else 0xFF0D7A73.toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
            setPadding(dp(12), dp(10), dp(12), dp(14))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Row 1: 4 Speech Language Selector Pills (UZ Lotin, ЎЗ Кирилл, RU, EN)
        val langRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        langPillViews.clear()
        SpeechLanguage.entries.forEachIndexed { index, lang ->
            val pill = TextView(this).apply {
                text = when (lang) {
                    SpeechLanguage.UZ_LATIN -> "UZ Lotin"
                    SpeechLanguage.UZ_CYRILLIC -> "ЎЗ Кирилл"
                    SpeechLanguage.RUSSIAN -> "RU"
                    SpeechLanguage.ENGLISH -> "EN"
                }
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minHeight = dp(42)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    if (lang.isUzbek) 1.25f else 0.85f
                ).apply {
                    if (index > 0) marginStart = dp(6)
                }
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    selectLanguage(lang)
                }
            }
            langPillViews[lang] = pill
            langRow.addView(pill)
        }
        root.addView(langRow)

        // Row 2: Live Preview + Waveform Card
        val previewCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable(cardColor, dp(16).toFloat(), 0x220D7A73)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        statusTextView = TextView(this).apply {
            text = strings.imeHintHoldToSpeak
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(tealColor)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusRow.addView(statusTextView)

        scriptFlipButton = TextView(this).apply {
            text = "Lotin ↔ Кирилл"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(tealColor)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = roundedDrawable(0x1F0D7A73, dp(10).toFloat())
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                flipFieldOrLanguageScript()
            }
        }
        statusRow.addView(scriptFlipButton)
        previewCard.addView(statusRow)

        previewTextView = TextView(this).apply {
            text = ""
            hint = strings.imePreviewPlaceholder
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(inkPrimary)
            setHintTextColor(inkMuted)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.START
            setPadding(0, dp(4), 0, dp(4))
        }
        previewCard.addView(previewTextView)

        waveformView = ImeWaveformView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(26)
            )
        }
        previewCard.addView(waveformView)

        permissionButton = TextView(this).apply {
            text = strings.imeGrantMicPermission
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = roundedDrawable(0xFFE05A3F.toInt(), dp(12).toFloat())
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            setOnClickListener {
                openAppForMicPermission()
            }
        }
        previewCard.addView(permissionButton)
        root.addView(previewCard)

        // Row 3: [Switch Keyboard] [BIG PRESS-AND-HOLD MIC] [Backspace]
        val mainControlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val switchKbBtn = createSideIconButton(
            iconRes = android.R.drawable.ic_menu_sort_alphabetically,
            contentDesc = strings.cdSwitchKeyboard,
            bgColor = keyBgColor,
            tintColor = inkPrimary
        ).apply {
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                switchBackToPreviousKeyboard()
            }
            setOnLongClickListener {
                ImeStatusHelper.showInputMethodPicker(this@GapirVoiceImeService)
                true
            }
        }
        switchKbButton = switchKbBtn
        mainControlsRow.addView(switchKbBtn)

        micButton = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = dp(64)
            setPadding(dp(20), dp(12), dp(20), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                0,
                dp(64),
                1f
            ).apply {
                marginStart = dp(10)
                marginEnd = dp(10)
            }
            contentDescription = strings.cdMicButton
        }

        micIconView = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_btn_speak_now)
            setColorFilter(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                marginEnd = dp(8)
            }
        }
        micLabelView = TextView(this).apply {
            text = strings.imeMicHoldLabel
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        micButton?.addView(micIconView)
        micButton?.addView(micLabelView)

        micButton?.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    pressDownTimestamp = System.currentTimeMillis()
                    if (isListening && !isHoldingMic) {
                        stopListeningAndCommit()
                    } else {
                        isHoldingMic = true
                        startListeningNow()
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val holdDuration = System.currentTimeMillis() - pressDownTimestamp
                    if (isHoldingMic) {
                        isHoldingMic = false
                        if (holdDuration >= 320L) {
                            val releaseFeedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                HapticFeedbackConstants.VIRTUAL_KEY_RELEASE
                            } else {
                                HapticFeedbackConstants.KEYBOARD_TAP
                            }
                            view.performHapticFeedback(releaseFeedback)
                            stopListeningAndCommit()
                        } else {
                            updateMicUi()
                        }
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    if (isHoldingMic) {
                        isHoldingMic = false
                        stopListeningAndCommit()
                    }
                    true
                }

                else -> false
            }
        }
        mainControlsRow.addView(micButton)

        val backspaceBtn = createSideTextKey(
            label = "⌫",
            contentDesc = strings.cdBackspace,
            bgColor = keyBgColor,
            textColor = inkPrimary
        ).apply {
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        deleteOneChar()
                        mainHandler.postDelayed(repeatDeleteRunnable, 380L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        mainHandler.removeCallbacks(repeatDeleteRunnable)
                        true
                    }
                    else -> false
                }
            }
        }
        backspaceKeyButton = backspaceBtn
        mainControlsRow.addView(backspaceBtn)
        root.addView(mainControlsRow)

        // Row 4: Bottom Utility Bar — [,] [.] [Space] [Send / Enter]
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val commaKey = createUtilityKey(",", keyBgColor, inkPrimary, 0.7f) {
            commitLiteral(", ")
        }
        val periodKey = createUtilityKey(".", keyBgColor, inkPrimary, 0.7f) {
            commitLiteral(". ")
        }
        val spaceKey = createUtilityKey(strings.imeKeySpace, cardColor, inkMuted, 2.4f) {
            commitLiteral(" ")
        }
        spaceKeyButton = spaceKey

        val enterKey = createUtilityKey(strings.imeKeySend, tealColor, Color.WHITE, 1.3f) {
            performEditorActionOrEnter()
        }
        actionKeyButton = enterKey

        bottomRow.addView(commaKey)
        bottomRow.addView(periodKey)
        bottomRow.addView(spaceKey)
        bottomRow.addView(enterKey)
        root.addView(bottomRow)

        applyLocalizedLabels()
        refreshLanguagePills()
        updateMicUi()
        refreshPermissionBanner()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        reloadSyncedLanguages()
        applyLocalizedLabels()
        refreshLanguagePills()
        refreshPermissionBanner()
        updateActionKeyLabel(info)
        updateMicUi()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        mainHandler.removeCallbacks(repeatDeleteRunnable)
        if (isListening) {
            isListening = false
            isHoldingMic = false
            recognizer?.cancel()
            currentInputConnection?.finishComposingText()
            updateMicUi()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }

    private fun reloadSyncedLanguages() {
        appLanguage = UserPreferencesRepository.readAppLanguageSync(this)
        strings = AppStrings.forLanguage(appLanguage)
        selectedLanguage = UserPreferencesRepository.readLanguageSync(this)
    }

    private fun applyLocalizedLabels() {
        if (!isListening) {
            statusTextView?.text = strings.imeHintHoldToSpeak
        }
        previewTextView?.hint = strings.imePreviewPlaceholder
        permissionButton?.text = strings.imeGrantMicPermission
        spaceKeyButton?.text = strings.imeKeySpace
        switchKbButton?.contentDescription = strings.cdSwitchKeyboard
        backspaceKeyButton?.contentDescription = strings.cdBackspace
        micButton?.contentDescription = strings.cdMicButton
    }

    private fun startListeningNow() {
        if (!hasAudioPermission()) {
            refreshPermissionBanner()
            statusTextView?.text = strings.permissionDeniedToast
            isHoldingMic = false
            isListening = false
            updateMicUi()
            return
        }

        hasCommittedCurrentSession = false
        lastPartialText = ""
        isListening = true
        previewTextView?.text = ""
        waveformView?.setListening(true)
        updateMicUi()
        recognizer?.startListening(selectedLanguage)
    }

    private fun stopListeningAndCommit() {
        if (!isListening) return
        statusTextView?.text = strings.imeStatusFinishing
        recognizer?.stopListening()
        isListening = false
        waveformView?.setListening(false)
        updateMicUi()

        mainHandler.postDelayed({
            if (!hasCommittedCurrentSession && lastPartialText.isNotBlank()) {
                commitRecognizedText(lastPartialText)
            }
        }, 1400L)
    }

    private fun handleSpeechEvent(event: SpeechEvent) {
        when (event) {
            SpeechEvent.Ready -> {
                statusTextView?.text = if (isHoldingMic) {
                    strings.imeHintReleaseToInsert
                } else {
                    strings.listeningEditorHint(selectedLanguage)
                }
            }

            is SpeechEvent.RmsLevel -> {
                waveformView?.pushLevel(event.normalized)
            }

            is SpeechEvent.Partial -> {
                val formatted = formatTextForLanguage(event.text, selectedLanguage)
                if (formatted.isNotBlank()) {
                    lastPartialText = formatted
                    previewTextView?.text = formatted
                    currentInputConnection?.setComposingText(formatted, 1)
                }
            }

            is SpeechEvent.Final -> {
                isListening = false
                isHoldingMic = false
                waveformView?.setListening(false)
                val finalRaw = event.text.ifBlank { lastPartialText }
                val formatted = formatTextForLanguage(finalRaw, selectedLanguage)
                if (formatted.isNotBlank()) {
                    commitRecognizedText(formatted)
                } else {
                    currentInputConnection?.finishComposingText()
                    statusTextView?.text = strings.imeHintHoldToSpeak
                }
                updateMicUi()
            }

            is SpeechEvent.Error -> {
                isListening = false
                isHoldingMic = false
                waveformView?.setListening(false)
                if (!hasCommittedCurrentSession && lastPartialText.isNotBlank()) {
                    commitRecognizedText(lastPartialText)
                } else {
                    currentInputConnection?.setComposingText("", 1)
                    currentInputConnection?.finishComposingText()
                    statusTextView?.text = when (event.kind) {
                        SpeechErrorKind.SERVICE_UNAVAILABLE -> strings.speechUnavailable
                        SpeechErrorKind.START_FAILED -> strings.speechStartError
                        SpeechErrorKind.RECOGNIZER_CODE -> strings.speechErrorMessage(event.code)
                    }
                }
                updateMicUi()
            }

            SpeechEvent.Ended -> {
                waveformView?.setListening(false)
            }
        }
    }

    private fun commitRecognizedText(text: String) {
        if (hasCommittedCurrentSession) return
        hasCommittedCurrentSession = true
        lastPartialText = ""

        val ic = currentInputConnection
        if (ic != null) {
            val beforeCursor = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            val needsLeadingSpace = beforeCursor.isNotEmpty() && !beforeCursor[0].isWhitespace()
            val payload = if (needsLeadingSpace) " $text " else "$text "
            ic.commitText(payload, 1)
        }
        previewTextView?.text = text
        statusTextView?.text = strings.imeStatusInserted
    }

    private fun flipFieldOrLanguageScript() {
        val ic = currentInputConnection
        val selected = ic?.getSelectedText(0)?.toString()
        if (!selected.isNullOrBlank()) {
            val toCyrillic = !UzbekScriptConverter.containsCyrillic(selected)
            val converted = UzbekScriptConverter.normalizeForUzbek(selected, toCyrillic)
            ic.commitText(converted, 1)
            previewTextView?.text = converted
            return
        }

        val nextLang = if (selectedLanguage == SpeechLanguage.UZ_CYRILLIC) {
            SpeechLanguage.UZ_LATIN
        } else {
            SpeechLanguage.UZ_CYRILLIC
        }
        selectLanguage(nextLang)
    }

    private fun selectLanguage(language: SpeechLanguage) {
        selectedLanguage = language
        UserPreferencesRepository.writeLanguageSync(this, language)
        refreshLanguagePills()
        if (isListening) {
            recognizer?.cancel()
            recognizer?.startListening(language)
        } else {
            statusTextView?.text = "${language.nativeLabel} (${language.scriptLabel}) · ${strings.imeHintHoldToSpeak}"
        }
    }

    private fun refreshLanguagePills() {
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val activeBg = if (isDark) 0xFF3CD4C8.toInt() else 0xFF0D7A73.toInt()
        val activeText = if (isDark) 0xFF003733.toInt() else Color.WHITE
        val inactiveBg = if (isDark) 0xFF1F2C2C.toInt() else 0xFFE6E2D8.toInt()
        val inactiveText = if (isDark) 0xFFD4DFDD.toInt() else 0xFF283331.toInt()

        langPillViews.forEach { (lang, view) ->
            val selected = lang == selectedLanguage
            view.background = roundedDrawable(
                fillColor = if (selected) activeBg else inactiveBg,
                radiusPx = dp(12).toFloat()
            )
            view.setTextColor(if (selected) activeText else inactiveText)
        }
        scriptFlipButton?.visibility = if (selectedLanguage.isUzbek) View.VISIBLE else View.GONE
    }

    private fun updateMicUi() {
        val color = if (isListening) 0xFFE05A3F.toInt() else 0xFF0D7A73.toInt()
        micButton?.background = roundedDrawable(color, dp(32).toFloat())
        micLabelView?.text = when {
            isListening && isHoldingMic -> strings.imeMicReleaseLabel
            isListening -> strings.imeMicStopLabel
            else -> strings.imeMicHoldLabel
        }
    }

    private fun refreshPermissionBanner() {
        val granted = hasAudioPermission()
        permissionButton?.visibility = if (granted) View.GONE else View.VISIBLE
    }

    private fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun openAppForMicPermission() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_REQUEST_MIC_PERMISSION, true)
        }
        startActivity(intent)
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun commitLiteral(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun performEditorActionOrEnter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val handled = when (actionId) {
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_DONE,
            EditorInfo.IME_ACTION_GO,
            EditorInfo.IME_ACTION_NEXT -> ic.performEditorAction(actionId)
            else -> false
        }
        if (!handled) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    private fun updateActionKeyLabel(info: EditorInfo?) {
        val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        actionKeyButton?.text = when (actionId) {
            EditorInfo.IME_ACTION_SEND -> strings.imeKeySend
            EditorInfo.IME_ACTION_SEARCH -> strings.imeKeySearch
            EditorInfo.IME_ACTION_DONE -> strings.imeKeyDone
            EditorInfo.IME_ACTION_NEXT -> strings.imeKeyNext
            else -> "↵"
        }
    }

    private fun switchBackToPreviousKeyboard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val switched = switchToPreviousInputMethod()
            if (switched) return
        }
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
    }

    private fun formatTextForLanguage(raw: String, language: SpeechLanguage): String {
        if (raw.isBlank()) return raw
        return when (language) {
            SpeechLanguage.UZ_LATIN -> UzbekScriptConverter.normalizeForUzbek(raw, toCyrillic = false)
            SpeechLanguage.UZ_CYRILLIC -> UzbekScriptConverter.normalizeForUzbek(raw, toCyrillic = true)
            SpeechLanguage.RUSSIAN, SpeechLanguage.ENGLISH -> raw
        }
    }

    private fun createSideIconButton(
        iconRes: Int,
        contentDesc: String,
        bgColor: Int,
        tintColor: Int
    ): ImageButton = ImageButton(this).apply {
        setImageResource(iconRes)
        setColorFilter(tintColor)
        contentDescription = contentDesc
        background = roundedDrawable(bgColor, dp(16).toFloat())
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
    }

    private fun createSideTextKey(
        label: String,
        contentDesc: String,
        bgColor: Int,
        textColor: Int
    ): TextView = TextView(this).apply {
        text = label
        contentDescription = contentDesc
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        setTextColor(textColor)
        gravity = Gravity.CENTER
        background = roundedDrawable(bgColor, dp(16).toFloat())
        layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
    }

    private fun createUtilityKey(
        label: String,
        bgColor: Int,
        textColor: Int,
        weight: Float,
        onClick: () -> Unit
    ): TextView = TextView(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTextColor(textColor)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minHeight = dp(48)
        background = roundedDrawable(bgColor, dp(12).toFloat())
        layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply {
            marginStart = dp(3)
            marginEnd = dp(3)
        }
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        }
    }

    private fun roundedDrawable(
        fillColor: Int,
        radiusPx: Float,
        strokeColor: Int? = null
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx
        setColor(fillColor)
        if (strokeColor != null) {
            setStroke(dp(1), strokeColor)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}

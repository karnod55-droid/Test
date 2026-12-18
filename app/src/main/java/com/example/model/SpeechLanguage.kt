package com.example.model

enum class SpeechLanguage(
    val code: String,
    val localeTag: String,
    val shortBadge: String,
    val nativeLabel: String,
    val scriptLabel: String,
    val emptyHint: String,
    val listeningHint: String
) {
    UZ_LATIN(
        code = "uz_latn",
        localeTag = "uz-UZ",
        shortBadge = "UZ",
        nativeLabel = "O‘zbekcha",
        scriptLabel = "Lotin",
        emptyHint = "Gapirish uchun mikrofon tugmasini bosing. Ovoz real vaqtda lotin yozuviga o‘giriladi.",
        listeningHint = "Tinglanmoqda... O‘zbek tilida gapiring"
    ),
    UZ_CYRILLIC(
        code = "uz_cyrl",
        localeTag = "uz-UZ",
        shortBadge = "ЎЗ",
        nativeLabel = "Ўзбекча",
        scriptLabel = "Кирилл",
        emptyHint = "Гапириш учун микрофон тугмасини босинг. Овоз реал вақтда кирилл ёзувига ўгирилади.",
        listeningHint = "Тингланмоқда... Ўзбек тилида гапиринг"
    ),
    RUSSIAN(
        code = "ru",
        localeTag = "ru-RU",
        shortBadge = "RU",
        nativeLabel = "Русский",
        scriptLabel = "Кириллица",
        emptyHint = "Нажмите на микрофон и говорите. Речь будет преобразована в текст в реальном времени.",
        listeningHint = "Слушаю... Говорите по-русски"
    ),
    ENGLISH(
        code = "en",
        localeTag = "en-US",
        shortBadge = "EN",
        nativeLabel = "English",
        scriptLabel = "Latin",
        emptyHint = "Tap the microphone and start speaking. Your voice will appear here in real time.",
        listeningHint = "Listening... Speak in English"
    );

    val isUzbek: Boolean
        get() = this == UZ_LATIN || this == UZ_CYRILLIC

    companion object {
        fun fromCode(code: String?): SpeechLanguage =
            entries.firstOrNull { it.code == code } ?: UZ_LATIN
    }
}

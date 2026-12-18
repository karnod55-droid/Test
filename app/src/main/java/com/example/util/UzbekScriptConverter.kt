package com.example.util

/**
 * Deterministic Uzbek Latin <-> Cyrillic transliterator supporting standard Uzbek
 * orthography (o‘, g‘, sh, ch, ng, yo, yu, ya, ye, ts, ʼ / ў, қ, ғ, ҳ, ш, ч, ё, ю, я, э, е, ъ).
 */
object UzbekScriptConverter {

    private val apostropheChars = setOf('\'', '‘', '’', 'ʼ', '`', 'ʻ', '´')
    private val latinVowels = setOf('a', 'e', 'i', 'o', 'u', 'A', 'E', 'I', 'O', 'U')
    private val cyrillicVowels = setOf(
        'а', 'е', 'ё', 'и', 'о', 'у', 'э', 'ю', 'я', 'ў',
        'А', 'Е', 'Ё', 'И', 'О', 'У', 'Э', 'Ю', 'Я', 'Ў'
    )

    fun containsCyrillic(text: String): Boolean =
        text.any { it in '\u0400'..'\u04FF' }

    fun containsLatin(text: String): Boolean =
        text.any { it in 'A'..'Z' || it in 'a'..'z' }

    fun normalizeForUzbek(text: String, toCyrillic: Boolean): String {
        if (text.isBlank()) return text
        return if (toCyrillic) {
            toCyrillic(text)
        } else {
            toLatin(text)
        }
    }

    fun toCyrillic(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        var i = 0
        val n = input.length

        while (i < n) {
            val ch = input[i]
            val next = if (i + 1 < n) input[i + 1] else null
            val prev = if (i > 0) input[i - 1] else null
            val isWordStart = prev == null || (!prev.isLetter() && prev !in apostropheChars)

            // Handle o' / g' with any apostrophe variant
            if ((ch == 'o' || ch == 'O') && next != null && next in apostropheChars) {
                sb.append(if (ch.isUpperCase()) 'Ў' else 'ў')
                i += 2
                continue
            }
            if ((ch == 'g' || ch == 'G') && next != null && next in apostropheChars) {
                sb.append(if (ch.isUpperCase()) 'Ғ' else 'ғ')
                i += 2
                continue
            }

            // Handle digraphs: sh, ch, yo, yu, ya, ye, ts
            if (next != null) {
                val lowerPair = "${ch.lowercaseChar()}${next.lowercaseChar()}"
                val isUpper = ch.isUpperCase()
                val mappedDigraph = when (lowerPair) {
                    "sh" -> if (isUpper) "Ш" else "ш"
                    "ch" -> if (isUpper) "Ч" else "ч"
                    "yo" -> if (isUpper) "Ё" else "ё"
                    "yu" -> if (isUpper) "Ю" else "ю"
                    "ya" -> if (isUpper) "Я" else "я"
                    "ye" -> if (isUpper) "Е" else "е"
                    "ts" -> if (isUpper) "Ц" else "ц"
                    else -> null
                }
                if (mappedDigraph != null) {
                    sb.append(mappedDigraph)
                    i += 2
                    continue
                }
            }

            // Handle tutuq belgisi (apostrophe between letters)
            if (ch in apostropheChars) {
                val prevIsLetter = prev?.isLetter() == true
                val nextIsLetter = next?.isLetter() == true
                if (prevIsLetter && nextIsLetter) {
                    sb.append('ъ')
                } else {
                    sb.append(ch)
                }
                i++
                continue
            }

            // Handle word-initial 'e' / post-vowel 'e' -> э, otherwise е
            if (ch == 'e' || ch == 'E') {
                val afterVowel = prev != null && (prev in latinVowels || prev in cyrillicVowels)
                val cyrE = if (isWordStart || afterVowel) {
                    if (ch.isUpperCase()) 'Э' else 'э'
                } else {
                    if (ch.isUpperCase()) 'Е' else 'е'
                }
                sb.append(cyrE)
                i++
                continue
            }

            val mapped = when (ch) {
                'A' -> "А"
                'a' -> "а"
                'B' -> "Б"
                'b' -> "б"
                'D' -> "Д"
                'd' -> "д"
                'F' -> "Ф"
                'f' -> "ф"
                'G' -> "Г"
                'g' -> "г"
                'H' -> "Ҳ"
                'h' -> "ҳ"
                'I' -> "И"
                'i' -> "и"
                'J' -> "Ж"
                'j' -> "ж"
                'K' -> "К"
                'k' -> "к"
                'L' -> "Л"
                'l' -> "л"
                'M' -> "М"
                'm' -> "м"
                'N' -> "Н"
                'n' -> "н"
                'O' -> "О"
                'o' -> "о"
                'P' -> "П"
                'p' -> "п"
                'Q' -> "Қ"
                'q' -> "қ"
                'R' -> "Р"
                'r' -> "р"
                'S' -> "С"
                's' -> "с"
                'T' -> "Т"
                't' -> "т"
                'U' -> "У"
                'u' -> "у"
                'V' -> "В"
                'v' -> "в"
                'X' -> "Х"
                'x' -> "х"
                'Y' -> "Й"
                'y' -> "й"
                'Z' -> "З"
                'z' -> "з"
                else -> ch.toString()
            }
            sb.append(mapped)
            i++
        }
        return sb.toString()
    }

    fun toLatin(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        val n = input.length

        for (i in 0 until n) {
            val ch = input[i]
            val prev = if (i > 0) input[i - 1] else null
            val next = if (i + 1 < n) input[i + 1] else null
            val isWordStart = prev == null || !prev.isLetter()
            val nextIsUpper = next != null && next.isLetter() && next.isUpperCase()

            val mapped = when (ch) {
                'А' -> "A"
                'а' -> "a"
                'Б' -> "B"
                'б' -> "b"
                'В' -> "V"
                'в' -> "v"
                'Г' -> "G"
                'г' -> "g"
                'Д' -> "D"
                'д' -> "d"
                'Е' -> {
                    val useYe = isWordStart || (prev != null && prev in cyrillicVowels) || prev == 'ъ' || prev == 'Ъ' || prev == 'ь' || prev == 'Ь'
                    if (useYe) (if (nextIsUpper) "YE" else "Ye") else "E"
                }
                'е' -> {
                    val useYe = isWordStart || (prev != null && prev in cyrillicVowels) || prev == 'ъ' || prev == 'Ъ' || prev == 'ь' || prev == 'Ь'
                    if (useYe) "ye" else "e"
                }
                'Ё' -> if (nextIsUpper) "YO" else "Yo"
                'ё' -> "yo"
                'Ж' -> "J"
                'ж' -> "j"
                'З' -> "Z"
                'з' -> "z"
                'И' -> "I"
                'и' -> "i"
                'Й' -> "Y"
                'й' -> "y"
                'К' -> "K"
                'к' -> "k"
                'Л' -> "L"
                'л' -> "l"
                'М' -> "M"
                'м' -> "m"
                'Н' -> "N"
                'н' -> "n"
                'О' -> "O"
                'о' -> "o"
                'П' -> "P"
                'п' -> "p"
                'Р' -> "R"
                'р' -> "r"
                'С' -> "S"
                'с' -> "s"
                'Т' -> "T"
                'т' -> "t"
                'У' -> "U"
                'у' -> "u"
                'Ф' -> "F"
                'ф' -> "f"
                'Х' -> "X"
                'х' -> "x"
                'Ц' -> {
                    val afterVowel = prev != null && prev in cyrillicVowels
                    if (afterVowel) (if (nextIsUpper) "TS" else "Ts") else "S"
                }
                'ц' -> {
                    val afterVowel = prev != null && prev in cyrillicVowels
                    if (afterVowel) "ts" else "s"
                }
                'Ч' -> if (nextIsUpper) "CH" else "Ch"
                'ч' -> "ch"
                'Ш' -> if (nextIsUpper) "SH" else "Sh"
                'ш' -> "sh"
                'Щ' -> if (nextIsUpper) "SH" else "Sh"
                'щ' -> "sh"
                'Ъ', 'ъ' -> "’"
                'Ы' -> "I"
                'ы' -> "i"
                'Ь', 'ь' -> ""
                'Э' -> "E"
                'э' -> "e"
                'Ю' -> if (nextIsUpper) "YU" else "Yu"
                'ю' -> "yu"
                'Я' -> if (nextIsUpper) "YA" else "Ya"
                'я' -> "ya"
                'Ў' -> "O‘"
                'ў' -> "o‘"
                'Қ' -> "Q"
                'қ' -> "q"
                'Ғ' -> "G‘"
                'ғ' -> "g‘"
                'Ҳ' -> "H"
                'ҳ' -> "h"
                else -> ch.toString()
            }
            sb.append(mapped)
        }
        return sb.toString()
    }
}

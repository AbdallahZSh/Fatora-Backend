package com.abdellahshabat.fatora.voice.util

/**
 * Arabic text normalization helper tailored for Palestinian/Levantine voice transcripts
 * and customer name matching.
 */
object ArabicTextNormalizer {

    private val DIACRITICS_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
    private val TATWEEL_REGEX = Regex("\\u0640")
    private val PUNCTUATION_REGEX = Regex("[.,،؛:!?؟\"'()\\[\\]{}\\\\-_/]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private val ARABIC_INDIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    private val EXTENDED_ARABIC_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    /**
     * Converts Arabic-Indic (٠-٩) and Persian (۰-۹) digits to ASCII (0-9).
     */
    fun normalizeDigits(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val arabicIndex = ARABIC_INDIC_DIGITS.indexOf(ch)
            if (arabicIndex >= 0) {
                sb.append('0' + arabicIndex)
                continue
            }
            val extendedIndex = EXTENDED_ARABIC_DIGITS.indexOf(ch)
            if (extendedIndex >= 0) {
                sb.append('0' + extendedIndex)
                continue
            }
            sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Normalizes Arabic spelling variations for reliable comparison & matching:
     * - Strips tashkeel/diacritics & tatweel
     * - أ / إ / آ / ٱ -> ا
     * - ة -> ه
     * - ى -> ي
     * - ؤ -> و, ئ -> ي
     * - Converts Eastern Arabic digits to ASCII
     * - Normalizes punctuation and extra whitespace
     */
    fun normalizeForMatching(input: String): String {
        var result = normalizeDigits(input)
        result = DIACRITICS_REGEX.replace(result, "")
        result = TATWEEL_REGEX.replace(result, "")
        result = result
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
        result = PUNCTUATION_REGEX.replace(result, " ")
        result = MULTI_SPACE_REGEX.replace(result, " ").trim().lowercase()
        return result
    }

    /**
     * Lighter cleanup that keeps original Arabic letters & punctuation meaningful for display/parsing.
     */
    fun cleanTranscript(input: String): String {
        var result = normalizeDigits(input)
        result = DIACRITICS_REGEX.replace(result, "")
        result = TATWEEL_REGEX.replace(result, "")
        result = MULTI_SPACE_REGEX.replace(result, " ").trim()
        return result
    }

    /**
     * Removes common Arabic definite article prefix ("ال") from tokens for fuzzy matching.
     */
    fun stripDefiniteArticle(token: String): String {
        return if (token.length > 3 && token.startsWith("ال")) token.substring(2) else token
    }
}

package com.quackboard.ime.layout

import com.quackboard.ime.model.KeySpec
import com.quackboard.ime.model.KeyType
import com.quackboard.ime.model.KeyboardLanguage
import com.quackboard.ime.model.KeyboardMode

/**
 * Provides exact Kurdish Sorani alignment from Advanced Kurdish Keyboard
 * paired with Gboard-style English QWERTY and Symbols layers.
 */
object KeyboardLayouts {

    private val DECORATIVE_DOTS = listOf("·", "˙", "⁘", ".", "⊙", "…", "•")
    private val DECORATIVE_CROSSES = listOf("×", "※", "✕", "✖", "⊗", "⊘", "⊛")

    fun buildRows(
        language: KeyboardLanguage,
        mode: KeyboardMode,
        showNumberRow: Boolean
    ): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()

        if (showNumberRow && (mode == KeyboardMode.ALPHA || mode == KeyboardMode.SHIFT || mode == KeyboardMode.CAPS_LOCK)) {
            rows += if (language == KeyboardLanguage.KURDISH_SORANI) kurdishNumberRow() else englishNumberRow()
        }

        when (mode) {
            KeyboardMode.SYMBOLS_1 -> rows += symbolsRowSet1(language)
            KeyboardMode.SYMBOLS_2 -> rows += symbolsRowSet2(language)
            KeyboardMode.KURDISH_EXTRA -> rows += kurdishExtraRows()
            else -> {
                if (language == KeyboardLanguage.KURDISH_SORANI) {
                    rows += kurdishSoraniRows()
                } else {
                    val upper = mode == KeyboardMode.SHIFT || mode == KeyboardMode.CAPS_LOCK
                    rows += englishQwertyRows(upper)
                }
            }
        }
        return rows
    }

    private fun englishNumberRow(): List<KeySpec> =
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { KeySpec(it) }

    private fun kurdishNumberRow(): List<KeySpec> =
        listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠").map { KeySpec(it) }

    /**
     * Exact Advanced Kurdish Keyboard (Sorani) alignment:
     * Row 1: ق(١)  ڤ(٢)  ف(٣)  غ(٤)  ع(٥)  ھ(٦)  ە(٧)  ت(٨)  ح(٩)  خ(٠)
     * Row 2: ش     س     ی     ێ     ل     ڵ     ا     ن     ج     چ
     * Row 3: ب     ز     ر     ڕ     د     وو    و     ۆ     ک     گ
     * Row 4: ↔     ئ     پ     ژ     م     ؟     ،     .     ⌫
     * Row 5: !?    ½     🌐    [  کوردی  ]   😀    ↵
     */
    private fun kurdishSoraniRows(): List<List<KeySpec>> = listOf(
        listOf(
            KeySpec("ق", "ق", hint = "١", popupChars = listOf("١", "1", "ڨ")),
            KeySpec("ڤ", "ڤ", hint = "٢", popupChars = listOf("٢", "2")),
            KeySpec("ف", "ف", hint = "٣", popupChars = listOf("٣", "3")),
            KeySpec("غ", "غ", hint = "٤", popupChars = listOf("٤", "4")),
            KeySpec("ع", "ع", hint = "٥", popupChars = listOf("٥", "5")),
            KeySpec("ھ", "ھ", hint = "٦", popupChars = listOf("٦", "6", "ه", "ة", "ە")),
            KeySpec("ە", "ە", hint = "٧", popupChars = listOf("٧", "7", "ه", "ة", "ھ")),
            KeySpec("ت", "ت", hint = "٨", popupChars = listOf("٨", "8", "ط", "ث")),
            KeySpec("ح", "ح", hint = "٩", popupChars = listOf("٩", "9")),
            KeySpec("خ", "خ", hint = "٠", popupChars = listOf("٠", "0"))
        ),
        listOf(
            KeySpec("ش", "ش", popupChars = listOf("ص", "ض")),
            KeySpec("س", "س", popupChars = listOf("ص", "ث")),
            KeySpec("ی", "ی", popupChars = listOf("ي", "ئ", "ێ", "ى")),
            KeySpec("ێ", "ێ", popupChars = listOf("ی", "ئ")),
            KeySpec("ل", "ل", popupChars = listOf("ڵ", "لا")),
            KeySpec("ڵ", "ڵ", popupChars = listOf("ل")),
            KeySpec("ا", "ا", popupChars = listOf("آ", "أ", "إ", "ى")),
            KeySpec("ن", "ن", popupChars = listOf("ں")),
            KeySpec("ج", "ج", popupChars = listOf("چ")),
            KeySpec("چ", "چ", popupChars = listOf("ج"))
        ),
        listOf(
            KeySpec("ب", "ب", popupChars = listOf("پ")),
            KeySpec("ز", "ز", popupChars = listOf("ذ", "ظ", "ض", "ژ")),
            KeySpec("ر", "ر", popupChars = listOf("ڕ")),
            KeySpec("ڕ", "ڕ", popupChars = listOf("ر")),
            KeySpec("د", "د", popupChars = listOf("ذ", "ض")),
            KeySpec("وو", "وو", popupChars = listOf("و", "ۆ", "ؤ", "ۊ")),
            KeySpec("و", "و", popupChars = listOf("وو", "ۆ", "ؤ")),
            KeySpec("ۆ", "ۆ", popupChars = listOf("و", "وو")),
            KeySpec("ک", "ک", popupChars = listOf("ك", "گ")),
            KeySpec("گ", "گ", popupChars = listOf("ک"))
        ),
        listOf(
            KeySpec("↔", "", weight = 1.25f, type = KeyType.KURDISH_ALT, isActionStyle = true),
            KeySpec("ئ", "ئ", popupChars = listOf("ء", "أ", "إ", "ؤ")),
            KeySpec("پ", "پ", popupChars = listOf("ب")),
            KeySpec("ژ", "ژ", popupChars = listOf("ز")),
            KeySpec("م", "م", popupChars = listOf("ـ")),
            KeySpec("؟", "؟", popupChars = listOf("?", "!", "¡")),
            KeySpec("،", "،", popupChars = listOf(",", "؛", ";")),
            KeySpec(".", ".", popupChars = DECORATIVE_DOTS),
            KeySpec("⌫", "", weight = 1.35f, type = KeyType.BACKSPACE, isActionStyle = true)
        ),
        listOf(
            KeySpec("!?#", "", weight = 1.45f, type = KeyType.SYMBOLS, isActionStyle = true),
            KeySpec("½", "\u200C", hint = "‌", weight = 1.05f, type = KeyType.ZWNJ, isActionStyle = true),
            KeySpec("🌐", "", weight = 1.05f, type = KeyType.GLOBE, isActionStyle = true),
            KeySpec("کوردی", " ", weight = 4.2f, type = KeyType.SPACE),
            KeySpec("☺", "", weight = 1.05f, type = KeyType.EMOJI, isActionStyle = true),
            KeySpec("↵", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
        )
    )

    /**
     * Secondary Kurdish/Arabic extra characters layer triggered by the `↔` key.
     */
    private fun kurdishExtraRows(): List<List<KeySpec>> = listOf(
        listOf(
            KeySpec("١"), KeySpec("٢"), KeySpec("٣"), KeySpec("٤"), KeySpec("٥"),
            KeySpec("٦"), KeySpec("٧"), KeySpec("٨"), KeySpec("٩"), KeySpec("٠")
        ),
        listOf(
            KeySpec("ض"), KeySpec("ص"), KeySpec("ث"), KeySpec("ظ"), KeySpec("ط"),
            KeySpec("ذ"), KeySpec("ة"), KeySpec("أ"), KeySpec("إ"), KeySpec("آ")
        ),
        listOf(
            KeySpec("ؤ"), KeySpec("ء"), KeySpec("ي"), KeySpec("ك"), KeySpec("ه"),
            KeySpec("ى"), KeySpec("ـ"), KeySpec("«"), KeySpec("»"), KeySpec("؛")
        ),
        listOf(
            KeySpec("↔", "", weight = 1.25f, type = KeyType.KURDISH_ALT, isActionStyle = true),
            KeySpec("ً"), KeySpec("ٌ"), KeySpec("ٍ"), KeySpec("َ"), KeySpec("ُ"),
            KeySpec("ِ"), KeySpec("ّ"),
            KeySpec("⌫", "", weight = 1.35f, type = KeyType.BACKSPACE, isActionStyle = true)
        ),
        listOf(
            KeySpec("!?#", "", weight = 1.45f, type = KeyType.SYMBOLS, isActionStyle = true),
            KeySpec("½", "\u200C", weight = 1.05f, type = KeyType.ZWNJ, isActionStyle = true),
            KeySpec("🌐", "", weight = 1.05f, type = KeyType.GLOBE, isActionStyle = true),
            KeySpec("کوردی", " ", weight = 4.2f, type = KeyType.SPACE),
            KeySpec("☺", "", weight = 1.05f, type = KeyType.EMOJI, isActionStyle = true),
            KeySpec("↵", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
        )
    )

    /**
     * Gboard-style English QWERTY with top-right superscript numbers 1..0
     */
    private fun englishQwertyRows(upper: Boolean): List<List<KeySpec>> {
        fun ch(lower: String, hint: String? = null, popups: List<String> = emptyList()): KeySpec {
            val c = if (upper) lower.uppercase() else lower
            val merged = if (hint != null) listOf(hint) + popups else popups
            return KeySpec(c, c, hint = hint, secondaryOutput = hint, popupChars = merged)
        }
        return listOf(
            listOf(
                ch("q", "1"), ch("w", "2"), ch("e", "3", listOf("é", "è", "ê", "ë")),
                ch("r", "4"), ch("t", "5"), ch("y", "6"),
                ch("u", "7", listOf("ú", "ù", "û", "ü")), ch("i", "8", listOf("í", "ì", "î", "ï")),
                ch("o", "9", listOf("ó", "ò", "ô", "ö")), ch("p", "0")
            ),
            listOf(
                ch("a", null, listOf("á", "à", "â", "ä", "æ")),
                ch("s", null, listOf("ß", "$")),
                ch("d"), ch("f"), ch("g"), ch("h"), ch("j"), ch("k"), ch("l")
            ),
            listOf(
                KeySpec(if (upper) "⬆" else "⇧", "", weight = 1.45f, type = KeyType.SHIFT, isActionStyle = true),
                ch("z"), ch("x", null, DECORATIVE_CROSSES), ch("c", null, listOf("ç", "©")),
                ch("v"), ch("b"), ch("n", null, listOf("ñ")), ch("m"),
                KeySpec("⌫", "", weight = 1.45f, type = KeyType.BACKSPACE, isActionStyle = true)
            ),
            listOf(
                KeySpec("?123", "", weight = 1.45f, type = KeyType.SYMBOLS, isActionStyle = true),
                KeySpec("☺", ",", hint = ",", secondaryOutput = ",", popupChars = listOf(",", "!", "?", "'", "\""), weight = 1.05f, type = KeyType.EMOJI, isActionStyle = true),
                KeySpec("🌐", "", weight = 1.05f, type = KeyType.GLOBE, isActionStyle = true),
                KeySpec("English", " ", weight = 4.2f, type = KeyType.SPACE),
                KeySpec(".", ".", popupChars = DECORATIVE_DOTS, weight = 1.05f, isActionStyle = true),
                KeySpec("↵", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
            )
        )
    }

    /**
     * Symbols layout matching Advanced Kurdish Keyboard Screenshots 3, 10, 11
     */
    private fun symbolsRowSet1(language: KeyboardLanguage): List<List<KeySpec>> {
        val abcLabel = if (language == KeyboardLanguage.KURDISH_SORANI) "کوردی" else "ABC"
        return listOf(
            listOf(
                KeySpec("©", "©", popupChars = listOf("®", "™", "℗")),
                KeySpec("£"), KeySpec("€"), KeySpec("^"),
                KeySpec("×", "×", popupChars = DECORATIVE_CROSSES),
                KeySpec("÷"), KeySpec("-", "-", popupChars = listOf("–", "—", "_")),
                KeySpec("+", "+", popupChars = listOf("±")),
                KeySpec("["), KeySpec("]")
            ),
            listOf(
                KeySpec("/"), KeySpec("<", "<", popupChars = listOf("«", "≤")),
                KeySpec(">", ">", popupChars = listOf("»", "≥")),
                KeySpec("°"), KeySpec("|"), KeySpec("\\"),
                KeySpec("_"), KeySpec("=", "=", popupChars = listOf("≠", "≈")),
                KeySpec("("), KeySpec(")")
            ),
            listOf(
                KeySpec("@"), KeySpec("#"), KeySpec("$", "$", popupChars = listOf("€", "£", "¥", "¢")),
                KeySpec("%", "%", popupChars = listOf("‰")),
                KeySpec("&"), KeySpec("*", "*", popupChars = listOf("★", "☆", "✦")),
                KeySpec("`"), KeySpec("´"), KeySpec("{"), KeySpec("}")
            ),
            listOf(
                KeySpec("!", "!", popupChars = listOf("¡")),
                KeySpec("\""), KeySpec("'"), KeySpec(":"), KeySpec(";"),
                KeySpec("?", "?", popupChars = listOf("؟", "¿")),
                KeySpec(",", ",", popupChars = listOf("،")),
                KeySpec(".", ".", popupChars = DECORATIVE_DOTS),
                KeySpec("⌫", "", weight = 1.45f, type = KeyType.BACKSPACE, isActionStyle = true)
            ),
            listOf(
                KeySpec(abcLabel, "", weight = 1.5f, type = KeyType.SYMBOLS, isActionStyle = true),
                KeySpec("123", "", weight = 1.15f, type = KeyType.SHIFT, isActionStyle = true),
                KeySpec("🌐", "", weight = 1.0f, type = KeyType.GLOBE, isActionStyle = true),
                KeySpec(language.spacebarLabel, " ", weight = 4.0f, type = KeyType.SPACE),
                KeySpec("☺", "", weight = 1.0f, type = KeyType.EMOJI, isActionStyle = true),
                KeySpec("↵", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
            )
        )
    }

    /**
     * Numeric keypad + extra symbols page (toggled from Symbols 1)
     */
    private fun symbolsRowSet2(language: KeyboardLanguage): List<List<KeySpec>> {
        val abcLabel = if (language == KeyboardLanguage.KURDISH_SORANI) "کوردی" else "ABC"
        return listOf(
            listOf(
                KeySpec("1"), KeySpec("2"), KeySpec("3"), KeySpec("4"), KeySpec("5"),
                KeySpec("6"), KeySpec("7"), KeySpec("8"), KeySpec("9"), KeySpec("0")
            ),
            listOf(
                KeySpec("١"), KeySpec("٢"), KeySpec("٣"), KeySpec("٤"), KeySpec("٥"),
                KeySpec("٦"), KeySpec("٧"), KeySpec("٨"), KeySpec("٩"), KeySpec("٠")
            ),
            listOf(
                KeySpec("~"), KeySpec("•"), KeySpec("√"), KeySpec("π"), KeySpec("∞"),
                KeySpec("™"), KeySpec("®"), KeySpec("§"), KeySpec("¶"), KeySpec("€")
            ),
            listOf(
                KeySpec("!?#", "", weight = 1.3f, type = KeyType.SHIFT, isActionStyle = true),
                KeySpec("←"), KeySpec("↑"), KeySpec("↓"), KeySpec("→"),
                KeySpec("★"), KeySpec("♥"), KeySpec("✓"),
                KeySpec("⌫", "", weight = 1.45f, type = KeyType.BACKSPACE, isActionStyle = true)
            ),
            listOf(
                KeySpec(abcLabel, "", weight = 1.5f, type = KeyType.SYMBOLS, isActionStyle = true),
                KeySpec("🌐", "", weight = 1.05f, type = KeyType.GLOBE, isActionStyle = true),
                KeySpec(language.spacebarLabel, " ", weight = 4.5f, type = KeyType.SPACE),
                KeySpec(".", ".", popupChars = DECORATIVE_DOTS, weight = 1.05f, isActionStyle = true),
                KeySpec("↵", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
            )
        )
    }
}

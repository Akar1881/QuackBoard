package com.quackboard.ime.layout

import com.quackboard.ime.model.KeySpec
import com.quackboard.ime.model.KeyType
import com.quackboard.ime.model.KeyboardLanguage
import com.quackboard.ime.model.KeyboardMode

/**
 * Provides exact Kurdish Sorani alignment from Advanced Kurdish Keyboard
 * paired with Gboard-style English QWERTY and Symbols layers.
 * Every key has its own hold-and-slide popup characters.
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
                    rows += kurdishSoraniRows(showNumberRow)
                } else {
                    val upper = mode == KeyboardMode.SHIFT || mode == KeyboardMode.CAPS_LOCK
                    rows += englishQwertyRows(upper, showNumberRow)
                }
            }
        }
        return rows
    }

    private fun englishNumberRow(): List<KeySpec> = listOf(
        KeySpec("1", popupChars = listOf("1", "١", "¹", "½")),
        KeySpec("2", popupChars = listOf("2", "٢", "²")),
        KeySpec("3", popupChars = listOf("3", "٣", "³")),
        KeySpec("4", popupChars = listOf("4", "٤", "¼")),
        KeySpec("5", popupChars = listOf("5", "٥")),
        KeySpec("6", popupChars = listOf("6", "٦")),
        KeySpec("7", popupChars = listOf("7", "٧")),
        KeySpec("8", popupChars = listOf("8", "٨")),
        KeySpec("9", popupChars = listOf("9", "٩")),
        KeySpec("0", popupChars = listOf("0", "٠", "°"))
    )

    private fun kurdishNumberRow(): List<KeySpec> = listOf(
        KeySpec("١", popupChars = listOf("١", "1")),
        KeySpec("٢", popupChars = listOf("٢", "2")),
        KeySpec("٣", popupChars = listOf("٣", "3")),
        KeySpec("٤", popupChars = listOf("٤", "4")),
        KeySpec("٥", popupChars = listOf("٥", "5")),
        KeySpec("٦", popupChars = listOf("٦", "6")),
        KeySpec("٧", popupChars = listOf("٧", "7")),
        KeySpec("٨", popupChars = listOf("٨", "8")),
        KeySpec("٩", popupChars = listOf("٩", "9")),
        KeySpec("٠", popupChars = listOf("٠", "0"))
    )

    /**
     * Exact Advanced Kurdish Keyboard (Sorani) alignment:
     * Row 1: ق(١)  ڤ(٢)  ف(٣)  غ(٤)  ع(٥)  ھ(٦)  ە(٧)  ت(٨)  ح(٩)  خ(٠)
     * Row 2: ش     س     ی     ێ     ل     ڵ     ا     ن     ج     چ
     * Row 3: ب     ز     ر     ڕ     د     وو    و     ۆ     ک     گ
     * Row 4: ↔     ئ     پ     ژ     م     ؟     ،     .     ⌫
     * Row 5: !?    ½     [Globe] [  کوردی  ] [Emoji] [Enter]
     */
    private fun kurdishSoraniRows(showNumberRow: Boolean): List<List<KeySpec>> {
        fun topKey(label: String, ckbNum: String, enNum: String, extraPopups: List<String>): KeySpec {
            return if (showNumberRow) {
                KeySpec(label, label, hint = null, secondaryOutput = extraPopups.firstOrNull(), popupChars = extraPopups)
            } else {
                KeySpec(label, label, hint = ckbNum, secondaryOutput = ckbNum, popupChars = listOf(ckbNum, enNum) + extraPopups)
            }
        }
        return listOf(
            listOf(
                topKey("ق", "١", "1", listOf("ڨ", "ق", "%")),
                topKey("ڤ", "٢", "2", listOf("ف", "ڤ", "~")),
                topKey("ف", "٣", "3", listOf("ڤ", "ف", "؟")),
                topKey("غ", "٤", "4", listOf("ع", "غ", "«")),
                topKey("ع", "٥", "5", listOf("غ", "ع", "»")),
                topKey("ھ", "٦", "6", listOf("ه", "ة", "ە")),
                topKey("ە", "٧", "7", listOf("ه", "ة", "ھ")),
                topKey("ت", "٨", "8", listOf("ط", "ث", "ة")),
                topKey("ح", "٩", "9", listOf("خ", "ح", "؛")),
                topKey("خ", "٠", "0", listOf("ح", "خ", "ـ"))
            ),
        listOf(
            KeySpec("ش", "ش", popupChars = listOf("ص", "ض", "ش", "@")),
            KeySpec("س", "س", popupChars = listOf("ص", "ث", "س", "#")),
            KeySpec("ی", "ی", popupChars = listOf("ي", "ئ", "ێ", "ى")),
            KeySpec("ێ", "ێ", popupChars = listOf("ی", "ئ", "ي", "ێ")),
            KeySpec("ل", "ل", popupChars = listOf("ڵ", "لا", "ل")),
            KeySpec("ڵ", "ڵ", popupChars = listOf("ل", "لا", "ڵ")),
            KeySpec("ا", "ا", popupChars = listOf("آ", "أ", "إ", "ى", "ء")),
            KeySpec("ن", "ن", popupChars = listOf("ں", "ن", "-")),
            KeySpec("ج", "ج", popupChars = listOf("چ", "ج", "(")),
            KeySpec("چ", "چ", popupChars = listOf("ج", "چ", ")"))
        ),
        listOf(
            KeySpec("ب", "ب", popupChars = listOf("پ", "ب", "!")),
            KeySpec("ز", "ز", popupChars = listOf("ذ", "ظ", "ض", "ژ")),
            KeySpec("ر", "ر", popupChars = listOf("ڕ", "ر", "\"")),
            KeySpec("ڕ", "ڕ", popupChars = listOf("ر", "ڕ", "'")),
            KeySpec("د", "د", popupChars = listOf("ذ", "ض", "د", ":")),
            KeySpec("وو", "وو", popupChars = listOf("و", "ۆ", "ؤ", "ۊ")),
            KeySpec("و", "و", popupChars = listOf("وو", "ۆ", "ؤ", "ۊ")),
            KeySpec("ۆ", "ۆ", popupChars = listOf("و", "وو", "ؤ")),
            KeySpec("ک", "ک", popupChars = listOf("ك", "گ", "ک")),
            KeySpec("گ", "گ", popupChars = listOf("ک", "ك", "گ"))
        ),
        listOf(
            KeySpec("↔", "", weight = 1.25f, type = KeyType.KURDISH_ALT, isActionStyle = true),
            KeySpec("ئ", "ئ", popupChars = listOf("ء", "أ", "إ", "ؤ", "آ")),
            KeySpec("پ", "پ", popupChars = listOf("ب", "پ")),
            KeySpec("ژ", "ژ", popupChars = listOf("ز", "ذ", "ژ")),
            KeySpec("م", "م", popupChars = listOf("ـ", "م")),
            KeySpec("؟", "؟", popupChars = listOf("?", "!", "¡", "؟")),
            KeySpec("،", "،", popupChars = listOf(",", "؛", ";", "،")),
            KeySpec(".", ".", popupChars = DECORATIVE_DOTS),
            KeySpec("", "", weight = 1.35f, type = KeyType.BACKSPACE, isActionStyle = true)
        ),
        listOf(
            KeySpec("!?#", "", weight = 1.45f, type = KeyType.SYMBOLS, isActionStyle = true),
            KeySpec("½", "\u200C", weight = 1.05f, type = KeyType.ZWNJ, isActionStyle = true),
            KeySpec("", "", weight = 1.05f, type = KeyType.GLOBE, isActionStyle = true),
            KeySpec("کوردی", " ", weight = 4.2f, type = KeyType.SPACE),
            KeySpec("", "", weight = 1.05f, type = KeyType.EMOJI, isActionStyle = true),
            KeySpec("", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
        )
    )
    }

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
            KeySpec("", "", weight = 1.35f, type = KeyType.BACKSPACE, isActionStyle = true)
        ),
        listOf(
            KeySpec("!?#", "", weight = 1.45f, type = KeyType.SYMBOLS, isActionStyle = true),
            KeySpec("½", "\u200C", weight = 1.05f, type = KeyType.ZWNJ, isActionStyle = true),
            KeySpec("", "", weight = 1.05f, type = KeyType.GLOBE, isActionStyle = true),
            KeySpec("کوردی", " ", weight = 4.2f, type = KeyType.SPACE),
            KeySpec("", "", weight = 1.05f, type = KeyType.EMOJI, isActionStyle = true),
            KeySpec("", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
        )
    )

    /**
     * Gboard-style English QWERTY where EVERY key has its own hold-and-slide popup!
     */
    private fun englishQwertyRows(upper: Boolean, showNumberRow: Boolean): List<List<KeySpec>> {
        fun ch(lower: String, numHint: String? = null, popups: List<String> = emptyList()): KeySpec {
            val c = if (upper) lower.uppercase() else lower
            val effectiveHint = if (showNumberRow) null else numHint
            val merged = buildList {
                if (effectiveHint != null) add(effectiveHint)
                addAll(popups)
            }.distinct()
            return KeySpec(c, c, hint = effectiveHint, secondaryOutput = effectiveHint ?: popups.firstOrNull(), popupChars = merged)
        }
        return listOf(
            listOf(
                ch("q", "1", listOf("%", "~")),
                ch("w", "2", listOf("~", "^")),
                ch("e", "3", listOf("é", "è", "ê", "ë")),
                ch("r", "4", listOf("®", "€")),
                ch("t", "5", listOf("™", "£")),
                ch("y", "6", listOf("¥", "ý")),
                ch("u", "7", listOf("ú", "ù", "û", "ü")),
                ch("i", "8", listOf("í", "ì", "î", "ï")),
                ch("o", "9", listOf("ó", "ò", "ô", "ö", "ø")),
                ch("p", "0", listOf("π", "¶"))
            ),
            listOf(
                ch("a", null, listOf("@", "á", "à", "â", "ä", "æ")),
                ch("s", null, listOf("#", "$", "ß")),
                ch("d", null, listOf("$", "€", "£")),
                ch("f", null, listOf("%", "_")),
                ch("g", null, listOf("&", "°")),
                ch("h", null, listOf("-", "–", "—")),
                ch("j", null, listOf("+", "±")),
                ch("k", null, listOf("(", "[", "{")),
                ch("l", null, listOf(")", "]", "}"))
            ),
            listOf(
                KeySpec("", "", weight = 1.45f, type = KeyType.SHIFT, isActionStyle = true),
                ch("z", null, listOf("*", "★")),
                ch("x", null, listOf("\"", "×", "※", "✕", "✖")),
                ch("c", null, listOf("'", "ç", "©")),
                ch("v", null, listOf(":", "✓")),
                ch("b", null, listOf(";", "•")),
                ch("n", null, listOf("!", "ñ", "¡")),
                ch("m", null, listOf("?", "¿")),
                KeySpec("", "", weight = 1.45f, type = KeyType.BACKSPACE, isActionStyle = true)
            ),
            listOf(
                KeySpec("?123", "", weight = 1.45f, type = KeyType.SYMBOLS, isActionStyle = true),
                KeySpec("", ",", hint = ",", secondaryOutput = ",", popupChars = listOf(",", "!", "?", "'", "\""), weight = 1.05f, type = KeyType.EMOJI, isActionStyle = true),
                KeySpec("", "", weight = 1.05f, type = KeyType.GLOBE, isActionStyle = true),
                KeySpec("English", " ", weight = 4.2f, type = KeyType.SPACE),
                KeySpec(".", ".", popupChars = DECORATIVE_DOTS, weight = 1.05f, isActionStyle = true),
                KeySpec("", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
            )
        )
    }

    private fun symbolsRowSet1(language: KeyboardLanguage): List<List<KeySpec>> {
        val abcLabel = if (language == KeyboardLanguage.KURDISH_SORANI) "کوردی" else "ABC"
        return listOf(
            listOf(
                KeySpec("©", "©", popupChars = listOf("©", "®", "™", "℗")),
                KeySpec("£", "£", popupChars = listOf("£", "€", "$", "¥")),
                KeySpec("€", "€", popupChars = listOf("€", "£", "$", "¢")),
                KeySpec("^", "^", popupChars = listOf("^", "↑", "↓")),
                KeySpec("×", "×", popupChars = DECORATIVE_CROSSES),
                KeySpec("÷", "÷", popupChars = listOf("÷", "/", "½", "¼")),
                KeySpec("-", "-", popupChars = listOf("-", "–", "—", "_")),
                KeySpec("+", "+", popupChars = listOf("+", "±", "∞")),
                KeySpec("[", "[", popupChars = listOf("[", "{", "<", "«")),
                KeySpec("]", "]", popupChars = listOf("]", "}", ">", "»"))
            ),
            listOf(
                KeySpec("/", "/", popupChars = listOf("/", "\\", "|")),
                KeySpec("<", "<", popupChars = listOf("<", "«", "≤")),
                KeySpec(">", ">", popupChars = listOf(">", "»", "≥")),
                KeySpec("°", "°", popupChars = listOf("°", "•", "○")),
                KeySpec("|", "|", popupChars = listOf("|", "¦", "/")),
                KeySpec("\\", "\\", popupChars = listOf("\\", "/")),
                KeySpec("_", "_", popupChars = listOf("_", "-", "—")),
                KeySpec("=", "=", popupChars = listOf("=", "≠", "≈", "≡")),
                KeySpec("(", "(", popupChars = listOf("(", "[", "{")),
                KeySpec(")", ")", popupChars = listOf(")", "]", "}"))
            ),
            listOf(
                KeySpec("@", "@", popupChars = listOf("@", "#")),
                KeySpec("#", "#", popupChars = listOf("#", "№")),
                KeySpec("$", "$", popupChars = listOf("$", "€", "£", "¥", "¢")),
                KeySpec("%", "%", popupChars = listOf("%", "‰")),
                KeySpec("&", "&", popupChars = listOf("&", "§")),
                KeySpec("*", "*", popupChars = listOf("*", "★", "☆", "✦")),
                KeySpec("`", "`", popupChars = listOf("`", "´", "~")),
                KeySpec("´", "´", popupChars = listOf("´", "'", "\"")),
                KeySpec("{", "{", popupChars = listOf("{", "[", "(")),
                KeySpec("}", "}", popupChars = listOf("}", "]", ")"))
            ),
            listOf(
                KeySpec("!", "!", popupChars = listOf("!", "¡", "‼")),
                KeySpec("\"", "\"", popupChars = listOf("\"", "“", "”", "«", "»")),
                KeySpec("'", "'", popupChars = listOf("'", "‘", "’")),
                KeySpec(":", ":", popupChars = listOf(":", ";")),
                KeySpec(";", ";", popupChars = listOf(";", "؛", ":")),
                KeySpec("?", "?", popupChars = listOf("?", "؟", "¿")),
                KeySpec(",", ",", popupChars = listOf(",", "،")),
                KeySpec(".", ".", popupChars = DECORATIVE_DOTS),
                KeySpec("", "", weight = 1.45f, type = KeyType.BACKSPACE, isActionStyle = true)
            ),
            listOf(
                KeySpec(abcLabel, "", weight = 1.5f, type = KeyType.SYMBOLS, isActionStyle = true),
                KeySpec("123", "", weight = 1.15f, type = KeyType.SHIFT, isActionStyle = true),
                KeySpec("", "", weight = 1.0f, type = KeyType.GLOBE, isActionStyle = true),
                KeySpec(language.spacebarLabel, " ", weight = 4.0f, type = KeyType.SPACE),
                KeySpec("", "", weight = 1.0f, type = KeyType.EMOJI, isActionStyle = true),
                KeySpec("", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
            )
        )
    }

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
                KeySpec("", "", weight = 1.45f, type = KeyType.BACKSPACE, isActionStyle = true)
            ),
            listOf(
                KeySpec(abcLabel, "", weight = 1.5f, type = KeyType.SYMBOLS, isActionStyle = true),
                KeySpec("", "", weight = 1.05f, type = KeyType.GLOBE, isActionStyle = true),
                KeySpec(language.spacebarLabel, " ", weight = 4.5f, type = KeyType.SPACE),
                KeySpec(".", ".", popupChars = DECORATIVE_DOTS, weight = 1.05f, isActionStyle = true),
                KeySpec("", "\n", weight = 1.55f, type = KeyType.ENTER, isActionStyle = true)
            )
        )
    }
}

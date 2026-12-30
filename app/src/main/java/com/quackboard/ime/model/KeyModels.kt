package com.quackboard.ime.model

enum class KeyboardLanguage(val code: String, val spacebarLabel: String, val isRtl: Boolean) {
    KURDISH_SORANI("ckb", "کوردی", true),
    ENGLISH("en", "English", false);

    fun toggle(): KeyboardLanguage = if (this == KURDISH_SORANI) ENGLISH else KURDISH_SORANI
}

enum class KeyboardMode {
    ALPHA,
    SHIFT,
    CAPS_LOCK,
    KURDISH_EXTRA,
    SYMBOLS_1,
    SYMBOLS_2
}

enum class KeyType {
    CHAR,
    SHIFT,
    KURDISH_ALT,
    BACKSPACE,
    ENTER,
    SPACE,
    SYMBOLS,
    GLOBE,
    EMOJI,
    ZWNJ
}

data class KeySpec(
    val label: String,
    val output: String = label,
    val hint: String? = null,
    val secondaryOutput: String? = hint,
    val popupChars: List<String> = emptyList(),
    val weight: Float = 1f,
    val type: KeyType = KeyType.CHAR,
    val isActionStyle: Boolean = false
)

enum class ClipboardResetPolicy(val id: Int, val label: String) {
    NEVER(0, "Manual reset only"),
    ON_REBOOT(1, "On reboot"),
    DAILY(2, "Every day"),
    MONTHLY(3, "Every month"),
    YEARLY(4, "Every year");

    companion object {
        fun fromId(id: Int): ClipboardResetPolicy = entries.firstOrNull { it.id == id } ?: NEVER
    }
}

enum class SpacebarGestureMode(val id: Int, val label: String) {
    CURSOR_GLIDE(0, "Move cursor (Gboard)"),
    SWITCH_LANGUAGE(1, "Switch language (Kurdish KB)");

    companion object {
        fun fromId(id: Int): SpacebarGestureMode = entries.firstOrNull { it.id == id } ?: CURSOR_GLIDE
    }
}

data class KeyboardTheme(
    val id: String,
    val name: String,
    val keyboardBg: Int,
    val toolbarBg: Int,
    val keyBg: Int,
    val keyPressedBg: Int,
    val specialKeyBg: Int,
    val actionKeyBg: Int,
    val actionKeyText: Int,
    val keyText: Int,
    val hintText: Int,
    val dividerColor: Int,
    val pillBg: Int,
    val accentColor: Int,
    val capsLockDot: Int = 0xFF81C995.toInt()
) {
    companion object {
        val GBOARD_DARK = KeyboardTheme(
            id = "gboard_dark",
            name = "Gboard Dark",
            keyboardBg = 0xFF1B1C1E.toInt(),
            toolbarBg = 0xFF1B1C1E.toInt(),
            keyBg = 0xFF333538.toInt(),
            keyPressedBg = 0xFF4A4D52.toInt(),
            specialKeyBg = 0xFF282A2D.toInt(),
            actionKeyBg = 0xFF3C4C66.toInt(),
            actionKeyText = 0xFFD2E3FC.toInt(),
            keyText = 0xFFE8EAED.toInt(),
            hintText = 0xFF9AA0A6.toInt(),
            dividerColor = 0xFF3C4043.toInt(),
            pillBg = 0xFF2C2E31.toInt(),
            accentColor = 0xFF8AB4F8.toInt()
        )

        val GBOARD_LIGHT = KeyboardTheme(
            id = "gboard_light",
            name = "Gboard Light",
            keyboardBg = 0xFFECEFF4.toInt(),
            toolbarBg = 0xFFECEFF4.toInt(),
            keyBg = 0xFFFFFFFF.toInt(),
            keyPressedBg = 0xFFD8DEE9.toInt(),
            specialKeyBg = 0xFFDDE3EC.toInt(),
            actionKeyBg = 0xFF1A73E8.toInt(),
            actionKeyText = 0xFFFFFFFF.toInt(),
            keyText = 0xFF1F1F1F.toInt(),
            hintText = 0xFF5F6368.toInt(),
            dividerColor = 0xFFCBD2DC.toInt(),
            pillBg = 0xFFE2E7F0.toInt(),
            accentColor = 0xFF1A73E8.toInt()
        )

        val AMOLED_BLACK = KeyboardTheme(
            id = "amoled_black",
            name = "AMOLED Black",
            keyboardBg = 0xFF000000.toInt(),
            toolbarBg = 0xFF000000.toInt(),
            keyBg = 0xFF1C1D20.toInt(),
            keyPressedBg = 0xFF33363C.toInt(),
            specialKeyBg = 0xFF121316.toInt(),
            actionKeyBg = 0xFF2B4C7E.toInt(),
            actionKeyText = 0xFFE8F0FE.toInt(),
            keyText = 0xFFF1F3F4.toInt(),
            hintText = 0xFF80868B.toInt(),
            dividerColor = 0xFF26282C.toInt(),
            pillBg = 0xFF17181B.toInt(),
            accentColor = 0xFF8AB4F8.toInt()
        )

        val MATERIAL_BLUE = KeyboardTheme(
            id = "material_blue",
            name = "Material Blue",
            keyboardBg = 0xFF131B26.toInt(),
            toolbarBg = 0xFF131B26.toInt(),
            keyBg = 0xFF233044.toInt(),
            keyPressedBg = 0xFF344763.toInt(),
            specialKeyBg = 0xFF1B2636.toInt(),
            actionKeyBg = 0xFF8AB4F8.toInt(),
            actionKeyText = 0xFF0B1F3A.toInt(),
            keyText = 0xFFE8F0FE.toInt(),
            hintText = 0xFF93B4E8.toInt(),
            dividerColor = 0xFF2E3F57.toInt(),
            pillBg = 0xFF1E2A3B.toInt(),
            accentColor = 0xFF8AB4F8.toInt()
        )

        val ALL = listOf(GBOARD_DARK, GBOARD_LIGHT, AMOLED_BLACK, MATERIAL_BLUE)

        fun byId(id: String): KeyboardTheme = ALL.firstOrNull { it.id == id } ?: GBOARD_DARK
    }
}

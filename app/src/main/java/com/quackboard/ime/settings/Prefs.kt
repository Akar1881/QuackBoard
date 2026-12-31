package com.quackboard.ime.settings

import android.content.Context
import android.content.SharedPreferences
import com.quackboard.ime.model.ClipboardResetPolicy
import com.quackboard.ime.model.KeyboardLanguage
import com.quackboard.ime.model.KeyboardTheme
import com.quackboard.ime.model.SpacebarGestureMode

class Prefs(context: Context) {
    private val appContext = context.applicationContext
    private val sp: SharedPreferences =
        appContext.getSharedPreferences("quackboard_prefs", Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.unregisterOnSharedPreferenceChangeListener(listener)
    }

    var activeLanguage: KeyboardLanguage
        get() = if (sp.getString("active_lang", "ckb") == "en") KeyboardLanguage.ENGLISH else KeyboardLanguage.KURDISH_SORANI
        set(value) = sp.edit().putString("active_lang", value.code).apply()

    var autofillEnabled: Boolean
        get() = sp.getBoolean("autofill_enabled", true)
        set(value) = sp.edit().putBoolean("autofill_enabled", value).apply()

    var suggestionsEnabled: Boolean
        get() = sp.getBoolean("suggestions_enabled", true)
        set(value) = sp.edit().putBoolean("suggestions_enabled", value).apply()

    var emojiOpenRecentsFirst: Boolean
        get() = sp.getBoolean("emoji_open_recents_first", false)
        set(value) = sp.edit().putBoolean("emoji_open_recents_first", value).apply()

    var emojiInAutoCorrect: Boolean
        get() = sp.getBoolean("emoji_in_autocorrect", false)
        set(value) = sp.edit().putBoolean("emoji_in_autocorrect", value).apply()

    var autoCapitalize: Boolean
        get() = sp.getBoolean("auto_capitalize", true)
        set(value) = sp.edit().putBoolean("auto_capitalize", value).apply()

    var showNumberRow: Boolean
        get() = sp.getBoolean("show_number_row", false)
        set(value) = sp.edit().putBoolean("show_number_row", value).apply()

    var hapticFeedback: Boolean
        get() = sp.getBoolean("haptic_feedback", true)
        set(value) = sp.edit().putBoolean("haptic_feedback", value).apply()

    var oneHandedMode: Boolean
        get() = sp.getBoolean("one_handed_mode", false)
        set(value) = sp.edit().putBoolean("one_handed_mode", value).apply()

    var oneHandedRight: Boolean
        get() = sp.getBoolean("one_handed_right", true)
        set(value) = sp.edit().putBoolean("one_handed_right", value).apply()

    var keyboardHeightPercent: Int
        get() = sp.getInt("keyboard_height_pct", 100).coerceIn(80, 125)
        set(value) = sp.edit().putInt("keyboard_height_pct", value.coerceIn(80, 125)).apply()

    var themeId: String
        get() = sp.getString("theme_id", KeyboardTheme.GBOARD_DARK.id) ?: KeyboardTheme.GBOARD_DARK.id
        set(value) = sp.edit().putString("theme_id", value).apply()

    fun currentTheme(): KeyboardTheme = KeyboardTheme.byId(themeId)

    var clipboardEnabled: Boolean
        get() = sp.getBoolean("clipboard_enabled", true)
        set(value) = sp.edit().putBoolean("clipboard_enabled", value).apply()

    var clipboardResetPolicy: ClipboardResetPolicy
        get() = ClipboardResetPolicy.fromId(sp.getInt("clipboard_reset_policy", ClipboardResetPolicy.NEVER.id))
        set(value) = sp.edit().putInt("clipboard_reset_policy", value.id).apply()

    var spacebarGestureMode: SpacebarGestureMode
        get() = SpacebarGestureMode.fromId(sp.getInt("spacebar_gesture_mode", SpacebarGestureMode.CURSOR_GLIDE.id))
        set(value) = sp.edit().putInt("spacebar_gesture_mode", value.id).apply()

    var swipeUpSecondary: Boolean
        get() = sp.getBoolean("swipe_up_secondary", true)
        set(value) = sp.edit().putBoolean("swipe_up_secondary", value).apply()

    var swipeDownHide: Boolean
        get() = sp.getBoolean("swipe_down_hide", true)
        set(value) = sp.edit().putBoolean("swipe_down_hide", value).apply()

    var backspaceSwipeDeleteWord: Boolean
        get() = sp.getBoolean("backspace_swipe_delete_word", true)
        set(value) = sp.edit().putBoolean("backspace_swipe_delete_word", value).apply()

    var capsEnterNewLine: Boolean
        get() = sp.getBoolean("caps_enter_new_line", true)
        set(value) = sp.edit().putBoolean("caps_enter_new_line", value).apply()

    var updateChannelBeta: Boolean
        get() = sp.getBoolean("update_channel_beta", appContext.packageName.endsWith(".beta"))
        set(value) = sp.edit().putBoolean("update_channel_beta", value).apply()

    var autoCheckUpdates: Boolean
        get() = sp.getBoolean("auto_check_updates", true)
        set(value) = sp.edit().putBoolean("auto_check_updates", value).apply()

    var autoDownloadUpdates: Boolean
        get() = sp.getBoolean("auto_download_updates", false)
        set(value) = sp.edit().putBoolean("auto_download_updates", value).apply()
}

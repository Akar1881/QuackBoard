package com.quackboard.ime

/**
 * JNI bridge to the Rust native core (`libquackboard_core.so`).
 * Provides ultra-low-latency Kurdish Sorani / English suggestions, auto-correction,
 * next-word prediction, gesture classification, undo stack, and clipboard retention logic.
 */
object NativeEngine {

    const val ZONE_ALPHA = 0
    const val ZONE_SPACEBAR = 1
    const val ZONE_BACKSPACE = 2
    const val ZONE_GLOBE = 3

    const val ACTION_NONE = 0
    const val ACTION_SPACE_SWIPE_LEFT = 1
    const val ACTION_SPACE_SWIPE_RIGHT = 2
    const val ACTION_SPACE_SWIPE_UP_EDIT_MENU = 3
    const val ACTION_BACKSPACE_DELETE_WORD = 4
    const val ACTION_KEY_SWIPE_UP_SECONDARY = 5
    const val ACTION_KEYBOARD_SWIPE_DOWN_HIDE = 6
    const val ACTION_GLOBE_SWIPE_UP_MENU = 7

    @Volatile
    private var loaded: Boolean = false

    init {
        loaded = try {
            System.loadLibrary("quackboard_core")
            nativeInit()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun isRustLoaded(): Boolean = loaded

    fun suggest(prefix: String, prevWord: String, lang: String, maxResults: Int = 3): List<String> {
        if (!loaded || prefix.isBlank()) return emptyList()
        val raw = nativeSuggest(prefix, prevWord, lang, maxResults)
        if (raw.isEmpty()) return emptyList()
        return raw.split('\n').filter { it.isNotEmpty() }
    }

    fun autoCorrect(word: String, lang: String): String? {
        if (!loaded || word.isBlank()) return null
        val res = nativeAutoCorrect(word, lang)
        return res.ifEmpty { null }
    }

    fun toneEmoji(word: String, lang: String): String? {
        if (!loaded || word.isBlank()) return null
        val res = nativeToneEmoji(word, lang)
        return res.ifEmpty { null }
    }

    fun nextWord(prevWord: String, lang: String, maxResults: Int = 3): List<String> {
        if (!loaded || prevWord.isBlank()) return emptyList()
        val raw = nativeNextWord(prevWord, lang, maxResults)
        if (raw.isEmpty()) return emptyList()
        return raw.split('\n').filter { it.isNotEmpty() }
    }

    fun learnWord(word: String, lang: String) {
        if (!loaded || word.length < 2) return
        nativeLearnWord(word, lang)
    }

    fun pushUndo(text: String) {
        if (!loaded || text.isEmpty()) return
        nativePushUndo(text)
    }

    fun popUndo(): String {
        if (!loaded) return ""
        return nativePopUndo()
    }

    fun clearUndo() {
        if (!loaded) return
        nativeClearUndo()
    }

    fun classifyGesture(dxDp: Float, dyDp: Float, durationMs: Long, startZone: Int): Int {
        if (!loaded) return ACTION_NONE
        return nativeClassifyGesture(dxDp, dyDp, durationMs, startZone)
    }

    fun shouldResetClipboard(
        policy: Int,
        lastResetEpochSec: Long,
        nowEpochSec: Long,
        tzOffsetSec: Long,
        lastBootEpochSec: Long,
        currentBootEpochSec: Long
    ): Boolean {
        if (!loaded) return false
        return nativeShouldResetClipboard(
            policy,
            lastResetEpochSec,
            nowEpochSec,
            tzOffsetSec,
            lastBootEpochSec,
            currentBootEpochSec
        )
    }

    @JvmStatic
    private external fun nativeInit()

    @JvmStatic
    private external fun nativeSuggest(prefix: String, prevWord: String, lang: String, maxResults: Int): String

    @JvmStatic
    private external fun nativeAutoCorrect(word: String, lang: String): String

    @JvmStatic
    private external fun nativeToneEmoji(word: String, lang: String): String

    @JvmStatic
    private external fun nativeNextWord(prevWord: String, lang: String, maxResults: Int): String

    @JvmStatic
    private external fun nativeLearnWord(word: String, lang: String)

    @JvmStatic
    private external fun nativePushUndo(text: String)

    @JvmStatic
    private external fun nativePopUndo(): String

    @JvmStatic
    private external fun nativeClearUndo()

    @JvmStatic
    private external fun nativeClassifyGesture(
        dxDp: Float,
        dyDp: Float,
        durationMs: Long,
        startZone: Int
    ): Int

    @JvmStatic
    private external fun nativeShouldResetClipboard(
        policy: Int,
        lastResetEpochSec: Long,
        nowEpochSec: Long,
        tzOffsetSec: Long,
        lastBootEpochSec: Long,
        currentBootEpochSec: Long
    ): Boolean
}

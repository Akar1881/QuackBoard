package com.quackboard.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import com.quackboard.ime.clipboard.ClipboardRepository
import com.quackboard.ime.layout.KeyboardLayouts
import com.quackboard.ime.model.KeyboardLanguage
import com.quackboard.ime.model.KeyboardMode
import com.quackboard.ime.model.KeyboardTheme
import com.quackboard.ime.settings.Prefs
import com.quackboard.ime.settings.SettingsActivity
import com.quackboard.ime.ui.ClipboardPanelView
import com.quackboard.ime.ui.EmojiPanelView
import com.quackboard.ime.ui.KeyboardCanvasView
import com.quackboard.ime.ui.TextEditingPanelView
import com.quackboard.ime.ui.ToolbarAndSuggestionsView

class QuackBoardImeService : InputMethodService() {

    private lateinit var prefs: Prefs
    private lateinit var clipboardRepo: ClipboardRepository
    private lateinit var clipboardManager: ClipboardManager

    private lateinit var rootContainer: LinearLayout
    private lateinit var oneHandedWrapper: FrameLayout
    private lateinit var toolbarView: ToolbarAndSuggestionsView
    private lateinit var keyboardView: KeyboardCanvasView
    private lateinit var emojiPanel: EmojiPanelView
    private lateinit var clipboardPanel: ClipboardPanelView
    private lateinit var textEditPanel: TextEditingPanelView

    private var currentLanguage: KeyboardLanguage = KeyboardLanguage.KURDISH_SORANI
    private var currentMode: KeyboardMode = KeyboardMode.ALPHA
    private var activePanel: Panel = Panel.KEYBOARD
    private val composingWord = StringBuilder()

    private enum class Panel {
        KEYBOARD, EMOJI, CLIPBOARD, TEXT_EDIT
    }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (!prefs.clipboardEnabled) return@OnPrimaryClipChangedListener
        val clip = clipboardManager.primaryClip ?: return@OnPrimaryClipChangedListener
        if (clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            if (text.isNotBlank()) {
                clipboardRepo.addClip(text)
                if (this::clipboardPanel.isInitialized && activePanel == Panel.CLIPBOARD) {
                    clipboardPanel.refresh()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        clipboardRepo = ClipboardRepository(this)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboardManager.addPrimaryClipChangedListener(clipListener)
        currentLanguage = prefs.activeLanguage
    }

    override fun onDestroy() {
        clipboardManager.removePrimaryClipChangedListener(clipListener)
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        toolbarView = ToolbarAndSuggestionsView(this).apply {
            listener = object : ToolbarAndSuggestionsView.Listener {
                override fun onToggleFeatureMenu() {
                    val willOpen = !isFeatureMenuOpen()
                    if (willOpen) showPanel(Panel.KEYBOARD)
                    setFeatureMenuOpen(willOpen)
                    keyboardView.visibility = if (willOpen) View.GONE else View.VISIBLE
                }

                override fun onOpenSettings() {
                    val intent = Intent(this@QuackBoardImeService, SettingsActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                }

                override fun onOpenClipboard() {
                    setFeatureMenuOpen(false)
                    clipboardPanel.refresh()
                    showPanel(if (activePanel == Panel.CLIPBOARD) Panel.KEYBOARD else Panel.CLIPBOARD)
                }

                override fun onOpenEmoji() {
                    setFeatureMenuOpen(false)
                    showPanel(if (activePanel == Panel.EMOJI) Panel.KEYBOARD else Panel.EMOJI)
                }

                override fun onOpenTextEdit() {
                    setFeatureMenuOpen(false)
                    showPanel(if (activePanel == Panel.TEXT_EDIT) Panel.KEYBOARD else Panel.TEXT_EDIT)
                }

                override fun onToggleOneHanded() {
                    prefs.oneHandedMode = !prefs.oneHandedMode
                    applyOneHandedLayout()
                    syncToolbarToggles()
                }

                override fun onCycleTheme() {
                    val all = KeyboardTheme.ALL
                    val idx = all.indexOfFirst { it.id == prefs.themeId }.coerceAtLeast(0)
                    prefs.themeId = all[(idx + 1) % all.size].id
                    applyThemeEverywhere()
                }

                override fun onCycleResize() {
                    val steps = listOf(85, 100, 112, 122)
                    val cur = prefs.keyboardHeightPercent
                    val next = steps.firstOrNull { it > cur } ?: steps.first()
                    prefs.keyboardHeightPercent = next
                    keyboardView.heightPercent = next
                }

                override fun onUndo() {
                    performUndo()
                }

                override fun onToggleAutofill() {
                    prefs.autofillEnabled = !prefs.autofillEnabled
                    syncToolbarToggles()
                    if (!prefs.autofillEnabled) {
                        toolbarView.showQuickToolbar()
                    }
                    Toast.makeText(
                        this@QuackBoardImeService,
                        if (prefs.autofillEnabled) "Autofill & Suggestions ON" else "Autofill & Suggestions OFF",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                override fun onToggleNumberRow() {
                    prefs.showNumberRow = !prefs.showNumberRow
                    syncToolbarToggles()
                    refreshKeyboardLayout()
                }

                override fun onSuggestionClicked(word: String) {
                    acceptSuggestion(word)
                }

                override fun onResetClipboardNow() {
                    clipboardRepo.resetAllManual()
                    clipboardPanel.refresh()
                    Toast.makeText(this@QuackBoardImeService, "Clipboard cleared", Toast.LENGTH_SHORT).show()
                }
            }
        }

        keyboardView = KeyboardCanvasView(this).apply {
            listener = object : KeyboardCanvasView.Listener {
                override fun onKeyOutput(text: String) = handleKeyOutput(text)
                override fun onBackspace() = handleBackspace()
                override fun onDeleteWord() = handleDeleteWord()
                override fun onEnter() = handleEnter()
                override fun onShiftTap() = handleShiftTap()
                override fun onShiftDoubleTap() = handleShiftDoubleTap()
                override fun onKurdishAltTap() = handleKurdishAltTap()
                override fun onSymbolsToggle() = handleSymbolsToggle()
                override fun onGlobeTap() = switchLanguage(currentLanguage.toggle())
                override fun onGlobeLongPress() = showPanel(Panel.TEXT_EDIT)
                override fun onEmojiTap() = showPanel(Panel.EMOJI)
                override fun onCursorMove(delta: Int) = moveCursorHorizontal(delta)
                override fun onQuickEditMenu() = showPanel(Panel.TEXT_EDIT)
                override fun onHideKeyboard() = requestHideSelf(0)
                override fun onLanguageSwitch() = switchLanguage(currentLanguage.toggle())
            }
        }

        emojiPanel = EmojiPanelView(this).apply {
            visibility = View.GONE
            listener = object : EmojiPanelView.Listener {
                override fun onEmojiSelected(emoji: String) {
                    commitTextWithUndo(emoji)
                }

                override fun onBackspace() = handleBackspace()
                override fun onCloseEmoji() = showPanel(Panel.KEYBOARD)
            }
        }

        clipboardPanel = ClipboardPanelView(this, clipboardRepo, prefs).apply {
            visibility = View.GONE
            listener = object : ClipboardPanelView.Listener {
                override fun onPasteClip(text: String) {
                    commitTextWithUndo(text)
                    showPanel(Panel.KEYBOARD)
                }

                override fun onCloseClipboard() = showPanel(Panel.KEYBOARD)
            }
        }

        textEditPanel = TextEditingPanelView(this).apply {
            visibility = View.GONE
            listener = object : TextEditingPanelView.Listener {
                override fun onCut() {
                    currentInputConnection?.performContextMenuAction(android.R.id.cut)
                }

                override fun onCopy() {
                    currentInputConnection?.performContextMenuAction(android.R.id.copy)
                }

                override fun onPaste() {
                    currentInputConnection?.performContextMenuAction(android.R.id.paste)
                }

                override fun onSelectAll() {
                    currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
                }

                override fun onMoveCursor(dx: Int, dy: Int) {
                    if (dx != 0) moveCursorHorizontal(dx)
                    if (dy < 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
                    if (dy > 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
                }

                override fun onSwitchLanguage(lang: KeyboardLanguage) {
                    switchLanguage(lang)
                }

                override fun onClose() = showPanel(Panel.KEYBOARD)
            }
        }

        oneHandedWrapper = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addView(keyboardView)
            addView(emojiPanel)
            addView(clipboardPanel)
            addView(textEditPanel)
        }

        rootContainer.addView(toolbarView)
        rootContainer.addView(oneHandedWrapper)

        syncSettingsToViews()
        return rootContainer
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        composingWord.setLength(0)
        clipboardRepo.checkAndApplyPolicy()
        currentLanguage = prefs.activeLanguage
        currentMode = if (currentLanguage == KeyboardLanguage.ENGLISH && prefs.autoCapitalize) {
            KeyboardMode.SHIFT
        } else {
            KeyboardMode.ALPHA
        }
        syncSettingsToViews()
        showPanel(Panel.KEYBOARD)
        toolbarView.setFeatureMenuOpen(false)
        toolbarView.showQuickToolbar()
    }

    private fun syncSettingsToViews() {
        if (!this::keyboardView.isInitialized) return
        keyboardView.hapticEnabled = prefs.hapticFeedback
        keyboardView.spacebarGestureMode = prefs.spacebarGestureMode
        keyboardView.swipeUpSecondary = prefs.swipeUpSecondary
        keyboardView.swipeDownHide = prefs.swipeDownHide
        keyboardView.backspaceSwipeDeleteWord = prefs.backspaceSwipeDeleteWord
        keyboardView.heightPercent = prefs.keyboardHeightPercent
        applyThemeEverywhere()
        applyOneHandedLayout()
        syncToolbarToggles()
        refreshKeyboardLayout()
    }

    private fun syncToolbarToggles() {
        toolbarView.syncToggles(
            autofill = prefs.autofillEnabled,
            oneHanded = prefs.oneHandedMode,
            numberRow = prefs.showNumberRow
        )
    }

    private fun applyThemeEverywhere() {
        val t = prefs.currentTheme()
        rootContainer.setBackgroundColor(t.keyboardBg)
        oneHandedWrapper.setBackgroundColor(t.keyboardBg)
        toolbarView.applyTheme(t)
        keyboardView.theme = t
        emojiPanel.applyTheme(t)
        clipboardPanel.applyTheme(t)
        textEditPanel.applyTheme(t)
    }

    private fun applyOneHandedLayout() {
        val screenW = resources.displayMetrics.widthPixels
        val targetW = if (prefs.oneHandedMode) (screenW * 0.84f).toInt() else FrameLayout.LayoutParams.MATCH_PARENT
        val gravity = if (prefs.oneHandedRight) Gravity.END else Gravity.START
        val lp = FrameLayout.LayoutParams(targetW, FrameLayout.LayoutParams.WRAP_CONTENT, gravity)
        keyboardView.layoutParams = lp
    }

    private fun showPanel(panel: Panel) {
        activePanel = panel
        toolbarView.setFeatureMenuOpen(false)
        keyboardView.visibility = if (panel == Panel.KEYBOARD) View.VISIBLE else View.GONE
        emojiPanel.visibility = if (panel == Panel.EMOJI) View.VISIBLE else View.GONE
        clipboardPanel.visibility = if (panel == Panel.CLIPBOARD) View.VISIBLE else View.GONE
        textEditPanel.visibility = if (panel == Panel.TEXT_EDIT) View.VISIBLE else View.GONE
    }

    private fun refreshKeyboardLayout() {
        val rows = KeyboardLayouts.buildRows(
            language = currentLanguage,
            mode = currentMode,
            showNumberRow = prefs.showNumberRow
        )
        keyboardView.setKeyboardRows(rows, currentLanguage, currentMode)
    }

    private fun switchLanguage(lang: KeyboardLanguage) {
        currentLanguage = lang
        prefs.activeLanguage = lang
        composingWord.setLength(0)
        currentMode = KeyboardMode.ALPHA
        toolbarView.showQuickToolbar()
        refreshKeyboardLayout()
    }

    private fun handleKeyOutput(text: String) {
        val ic = currentInputConnection ?: return

        if (text == " " || text == "." || text == "," || text == "،" || text == "؟" || text == "!" || text == "?") {
            if (composingWord.isNotEmpty()) {
                NativeEngine.learnWord(composingWord.toString(), currentLanguage.code)
                composingWord.setLength(0)
            }
            commitTextWithUndo(text)
            toolbarView.showQuickToolbar()

            // Auto-capitalize next English sentence after sentence-ending punctuation
            if (currentLanguage == KeyboardLanguage.ENGLISH && prefs.autoCapitalize &&
                (text == "." || text == "!" || text == "?") && currentMode == KeyboardMode.ALPHA
            ) {
                currentMode = KeyboardMode.SHIFT
                refreshKeyboardLayout()
            }
            return
        }

        commitTextWithUndo(text)

        if (currentMode == KeyboardMode.SHIFT && currentLanguage == KeyboardLanguage.ENGLISH) {
            currentMode = KeyboardMode.ALPHA
            refreshKeyboardLayout()
        }

        if (text != "\u200C") {
            composingWord.append(text)
            updateSuggestions()
        }
    }

    private fun commitTextWithUndo(text: String) {
        currentInputConnection?.commitText(text, 1)
        NativeEngine.pushUndo(text)
    }

    private fun performUndo() {
        val ic = currentInputConnection ?: return
        val last = NativeEngine.popUndo()
        if (last.isEmpty()) return
        val before = ic.getTextBeforeCursor(last.length, 0)?.toString().orEmpty()
        if (before == last) {
            ic.deleteSurroundingText(last.length, 0)
            if (composingWord.length >= last.length) {
                composingWord.setLength(composingWord.length - last.length)
            } else {
                composingWord.setLength(0)
            }
            updateSuggestions()
        }
    }

    private fun updateSuggestions() {
        if (!prefs.suggestionsEnabled || !prefs.autofillEnabled || composingWord.isEmpty()) {
            toolbarView.showQuickToolbar()
            return
        }
        val list = NativeEngine.suggest(composingWord.toString(), currentLanguage.code, 3)
        if (list.isEmpty()) {
            toolbarView.showQuickToolbar()
        } else {
            toolbarView.showSuggestions(list)
        }
    }

    private fun acceptSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val deleteLen = composingWord.length
        if (deleteLen > 0) {
            ic.deleteSurroundingText(deleteLen, 0)
        }
        val toInsert = "$word "
        commitTextWithUndo(toInsert)
        NativeEngine.learnWord(word, currentLanguage.code)
        composingWord.setLength(0)
        toolbarView.showQuickToolbar()
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        if (composingWord.isNotEmpty()) {
            composingWord.deleteCharAt(composingWord.length - 1)
            updateSuggestions()
        } else {
            toolbarView.showQuickToolbar()
        }
    }

    private fun handleDeleteWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        var i = before.length - 1
        while (i >= 0 && before[i].isWhitespace()) i--
        while (i >= 0 && !before[i].isWhitespace()) i--
        val deleteCount = before.length - (i + 1)
        if (deleteCount > 0) {
            ic.deleteSurroundingText(deleteCount, 0)
        }
        composingWord.setLength(0)
        toolbarView.showQuickToolbar()
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        if (composingWord.isNotEmpty()) {
            NativeEngine.learnWord(composingWord.toString(), currentLanguage.code)
            composingWord.setLength(0)
        }
        toolbarView.showQuickToolbar()
        val actionId = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        if (actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(actionId)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    private fun handleShiftTap() {
        currentMode = when (currentMode) {
            KeyboardMode.SYMBOLS_1 -> KeyboardMode.SYMBOLS_2
            KeyboardMode.SYMBOLS_2 -> KeyboardMode.SYMBOLS_1
            KeyboardMode.ALPHA -> KeyboardMode.SHIFT
            KeyboardMode.SHIFT, KeyboardMode.CAPS_LOCK -> KeyboardMode.ALPHA
            KeyboardMode.KURDISH_EXTRA -> KeyboardMode.ALPHA
        }
        refreshKeyboardLayout()
    }

    private fun handleShiftDoubleTap() {
        if (currentLanguage == KeyboardLanguage.ENGLISH &&
            (currentMode == KeyboardMode.ALPHA || currentMode == KeyboardMode.SHIFT)
        ) {
            currentMode = KeyboardMode.CAPS_LOCK
            refreshKeyboardLayout()
        }
    }

    private fun handleKurdishAltTap() {
        currentMode = if (currentMode == KeyboardMode.KURDISH_EXTRA) {
            KeyboardMode.ALPHA
        } else {
            KeyboardMode.KURDISH_EXTRA
        }
        refreshKeyboardLayout()
    }

    private fun handleSymbolsToggle() {
        currentMode = if (currentMode == KeyboardMode.SYMBOLS_1 || currentMode == KeyboardMode.SYMBOLS_2) {
            KeyboardMode.ALPHA
        } else {
            KeyboardMode.SYMBOLS_1
        }
        refreshKeyboardLayout()
    }

    private fun moveCursorHorizontal(delta: Int) {
        val keyCode = if (delta > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(delta).coerceAtMost(8)) {
            sendDownUpKeyEvents(keyCode)
        }
    }
}

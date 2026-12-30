package com.quackboard.ime.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.quackboard.ime.model.KeyboardTheme

/**
 * Gboard-style top strip (44dp) with:
 * - Quick toolbar mode (4-squares menu, Settings, Clipboard, Text Edit, Emoji, Autofill status)
 * - Suggestion mode (3 tap-to-accept suggestion tabs separated by subtle vertical dividers)
 * - Expandable 2-page Gboard Feature Menu (Screenshots 1 & 2) with pill buttons & pagination dots.
 */
class ToolbarAndSuggestionsView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onToggleFeatureMenu()
        fun onOpenSettings()
        fun onOpenClipboard()
        fun onOpenEmoji()
        fun onOpenTextEdit()
        fun onToggleOneHanded()
        fun onCycleTheme()
        fun onCycleResize()
        fun onUndo()
        fun onToggleAutofill()
        fun onToggleNumberRow()
        fun onSuggestionClicked(word: String)
        fun onResetClipboardNow()
    }

    var listener: Listener? = null
    private var theme: KeyboardTheme = KeyboardTheme.GBOARD_DARK
    private var menuOpen = false
    private var menuPage = 0
    private var autofillOn = true
    private var oneHandedOn = false
    private var numberRowOn = false

    private val density = resources.displayMetrics.density
    private val topBar: LinearLayout
    private val menuButton: TextView
    private val centerContainer: LinearLayout
    private val rightActionButton: TextView
    private val featureMenuContainer: LinearLayout
    private val featureGrid: LinearLayout
    private val dotsRow: LinearLayout

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)

        topBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(44))
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }

        menuButton = makeIconButton("⊞", dp(36)) {
            listener?.onToggleFeatureMenu()
        }

        centerContainer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            setPadding(dp(4), 0, dp(4), 0)
        }

        rightActionButton = makeIconButton("📋", dp(36)) {
            listener?.onOpenClipboard()
        }

        topBar.addView(menuButton)
        topBar.addView(centerContainer)
        topBar.addView(rightActionButton)
        addView(topBar)

        featureMenuContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            visibility = View.GONE
            setPadding(dp(14), dp(10), dp(14), dp(12))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        featureGrid = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        dotsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(2))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        featureMenuContainer.addView(featureGrid)
        featureMenuContainer.addView(dotsRow)
        addView(featureMenuContainer)

        applyTheme(theme)
        showQuickToolbar()
    }

    fun applyTheme(newTheme: KeyboardTheme) {
        theme = newTheme
        setBackgroundColor(theme.toolbarBg)
        topBar.setBackgroundColor(theme.toolbarBg)
        featureMenuContainer.setBackgroundColor(theme.keyboardBg)
        styleCircleButton(menuButton, menuOpen)
        styleCircleButton(rightActionButton, false)
        if (menuOpen) rebuildFeatureMenu() else showQuickToolbar()
    }

    fun syncToggles(autofill: Boolean, oneHanded: Boolean, numberRow: Boolean) {
        autofillOn = autofill
        oneHandedOn = oneHanded
        numberRowOn = numberRow
        if (menuOpen) rebuildFeatureMenu()
    }

    fun setFeatureMenuOpen(open: Boolean) {
        menuOpen = open
        menuButton.text = if (open) "✕" else "⊞"
        styleCircleButton(menuButton, open)
        featureMenuContainer.visibility = if (open) View.VISIBLE else View.GONE
        if (open) {
            rebuildFeatureMenu()
        }
    }

    fun isFeatureMenuOpen(): Boolean = menuOpen

    fun showQuickToolbar() {
        centerContainer.removeAllViews()
        val items = listOf(
            "⚙" to { listener?.onOpenSettings() },
            "☺" to { listener?.onOpenEmoji() },
            "✂" to { listener?.onOpenTextEdit() },
            "↶" to { listener?.onUndo() }
        )
        for ((icon, action) in items) {
            val btn = TextView(context).apply {
                text = icon
                gravity = Gravity.CENTER
                setTextColor(theme.keyText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { action() }
            }
            centerContainer.addView(btn)
        }
    }

    fun showSuggestions(suggestions: List<String>) {
        if (suggestions.isEmpty()) {
            showQuickToolbar()
            return
        }
        centerContainer.removeAllViews()
        suggestions.take(3).forEachIndexed { index, word ->
            if (index > 0) {
                val divider = View(context).apply {
                    setBackgroundColor(theme.dividerColor)
                    layoutParams = LayoutParams(dp(1), dp(18)).apply {
                        gravity = Gravity.CENTER_VERTICAL
                    }
                }
                centerContainer.addView(divider)
            }
            val chip = TextView(context).apply {
                text = word
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(if (index == 0) theme.accentColor else theme.keyText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                setPadding(dp(6), 0, dp(6), 0)
                setOnClickListener { listener?.onSuggestionClicked(word) }
            }
            centerContainer.addView(chip)
        }
    }

    private fun rebuildFeatureMenu() {
        featureGrid.removeAllViews()

        val page0: List<Triple<String, Boolean, () -> Unit>> = listOf(
            Triple("☺  Emoji", false, { listener?.onOpenEmoji() }),
            Triple("📱  One-handed", oneHandedOn, { listener?.onToggleOneHanded() }),
            Triple("✂  Text editing", false, { listener?.onOpenTextEdit() }),
            Triple("📋  Clipboard", false, { listener?.onOpenClipboard() }),
            Triple("⤢  Resize", false, { listener?.onCycleResize() }),
            Triple("🎨  Theme", false, { listener?.onCycleTheme() })
        )

        val page1: List<Triple<String, Boolean, () -> Unit>> = listOf(
            Triple("↶  Undo", false, { listener?.onUndo() }),
            Triple(if (autofillOn) "✦  Autofill: ON" else "✦  Autofill: OFF", autofillOn, { listener?.onToggleAutofill() }),
            Triple(if (numberRowOn) "123  Numbers: ON" else "123  Numbers: OFF", numberRowOn, { listener?.onToggleNumberRow() }),
            Triple("🗑  Reset Clipboard", false, { listener?.onResetClipboardNow() }),
            Triple("⚙  Settings", false, { listener?.onOpenSettings() })
        )

        val pills = if (menuPage == 0) page0 else page1
        var i = 0
        while (i < pills.size) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                }
            }
            row.addView(makeFeaturePill(pills[i].first, pills[i].second, pills[i].third))
            val spacer = View(context).apply { layoutParams = LayoutParams(dp(10), 1) }
            row.addView(spacer)
            if (i + 1 < pills.size) {
                row.addView(makeFeaturePill(pills[i + 1].first, pills[i + 1].second, pills[i + 1].third))
            } else {
                row.addView(View(context).apply { layoutParams = LayoutParams(0, dp(46), 1f) })
            }
            featureGrid.addView(row)
            i += 2
        }

        // Pagination dots + page toggle (matching Screenshots 1 & 2)
        dotsRow.removeAllViews()
        for (p in 0..1) {
            val dot = View(context).apply {
                val size = dp(8)
                layoutParams = LayoutParams(size, size).apply {
                    marginStart = dp(5)
                    marginEnd = dp(5)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (p == menuPage) theme.accentColor else theme.dividerColor)
                }
                setOnClickListener {
                    menuPage = p
                    rebuildFeatureMenu()
                }
            }
            dotsRow.addView(dot)
        }
        val switchPageText = TextView(context).apply {
            text = if (menuPage == 0) "  More ▸" else "  ◂ Back"
            setTextColor(theme.accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener {
                menuPage = 1 - menuPage
                rebuildFeatureMenu()
            }
        }
        dotsRow.addView(switchPageText)
    }

    private fun makeFeaturePill(label: String, highlighted: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(16), 0, dp(14), 0)
            setTextColor(if (highlighted) theme.actionKeyText else theme.keyText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LayoutParams(0, dp(46), 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(23).toFloat()
                setColor(if (highlighted) theme.actionKeyBg else theme.pillBg)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeIconButton(icon: String, sizePx: Int, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = icon
            gravity = Gravity.CENTER
            setTextColor(theme.keyText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            layoutParams = LayoutParams(sizePx, sizePx)
            setOnClickListener { onClick() }
        }
    }

    private fun styleCircleButton(tv: TextView, active: Boolean) {
        tv.setTextColor(if (active) theme.actionKeyText else theme.keyText)
        tv.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (active) theme.actionKeyBg else theme.pillBg)
        }
    }

    private fun dp(v: Int): Int = (v * density).toInt()
}

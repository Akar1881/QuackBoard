package com.quackboard.ime.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.quackboard.ime.R
import com.quackboard.ime.model.KeyboardTheme

/**
 * Gboard-style top strip (44dp) with crisp monochrome Material vector icons (zero emoji icons):
 * - Quick toolbar mode (4-squares menu, Settings, Emoji, Text Edit, Undo, Clipboard)
 * - Gboard-style 3-slot Suggestion Tab strip (with primary auto-fill candidate highlighted)
 * - Expandable 2-page Gboard Feature Menu (Screenshots 1 & 2) with monochrome vector icons & pagination dots.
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
        fun onToggleSuggestions()
        fun onToggleNumberRow()
        fun onSuggestionClicked(word: String)
        fun onResetClipboardNow()
    }

    var listener: Listener? = null
    private var theme: KeyboardTheme = KeyboardTheme.GBOARD_DARK
    private var menuOpen = false
    private var menuPage = 0
    private var autofillOn = true
    private var suggestionsOn = true
    private var oneHandedOn = false
    private var numberRowOn = false

    private val density = resources.displayMetrics.density
    private val topBar: LinearLayout
    private val menuButton: ImageView
    private val centerContainer: LinearLayout
    private val rightActionButton: ImageView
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

        menuButton = makeCircleIconButton(R.drawable.ic_menu_grid, dp(36)) {
            listener?.onToggleFeatureMenu()
        }

        centerContainer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            setPadding(dp(4), 0, dp(4), 0)
        }

        rightActionButton = makeCircleIconButton(R.drawable.ic_clipboard, dp(36)) {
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
        styleCircleIconButton(menuButton, if (menuOpen) R.drawable.ic_close else R.drawable.ic_menu_grid, menuOpen)
        styleCircleIconButton(rightActionButton, R.drawable.ic_clipboard, false)
        if (menuOpen) rebuildFeatureMenu() else showQuickToolbar()
    }

    fun syncToggles(autofill: Boolean, suggestions: Boolean, oneHanded: Boolean, numberRow: Boolean) {
        autofillOn = autofill
        suggestionsOn = suggestions
        oneHandedOn = oneHanded
        numberRowOn = numberRow
        if (menuOpen) rebuildFeatureMenu()
    }

    fun setFeatureMenuOpen(open: Boolean) {
        menuOpen = open
        styleCircleIconButton(menuButton, if (open) R.drawable.ic_close else R.drawable.ic_menu_grid, open)
        featureMenuContainer.visibility = if (open) View.VISIBLE else View.GONE
        if (open) {
            rebuildFeatureMenu()
        }
    }

    fun isFeatureMenuOpen(): Boolean = menuOpen

    fun showQuickToolbar() {
        centerContainer.removeAllViews()
        val items: List<Pair<Int, () -> Unit>> = listOf(
            R.drawable.ic_settings to { listener?.onOpenSettings() },
            R.drawable.ic_emoji to { listener?.onOpenEmoji() },
            R.drawable.ic_text_edit to { listener?.onOpenTextEdit() },
            R.drawable.ic_undo to { listener?.onUndo() }
        )
        for ((iconRes, action) in items) {
            val btn = ImageView(context).apply {
                setImageDrawable(tintedDrawable(iconRes, theme.keyText))
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(8), dp(7), dp(8), dp(7))
                layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { action() }
            }
            centerContainer.addView(btn)
        }
    }

    /**
     * Gboard-style 3-tab suggestion bar:
     * Places the top auto-fill candidate in the center (highlighted pill) when >= 2 items exist,
     * just like Gboard!
     */
    fun showSuggestions(suggestions: List<String>, highlightPrimary: Boolean = true) {
        if (suggestions.isEmpty()) {
            showQuickToolbar()
            return
        }
        centerContainer.removeAllViews()
        val top3 = suggestions.take(3)
        // Gboard ordering: [2nd, 1st (primary center), 3rd] when 3 items exist
        val ordered = when (top3.size) {
            3 -> listOf(top3[1] to false, top3[0] to highlightPrimary, top3[2] to false)
            2 -> listOf(top3[0] to highlightPrimary, top3[1] to false)
            else -> listOf(top3[0] to highlightPrimary)
        }

        ordered.forEachIndexed { index, (word, isPrimary) ->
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
                typeface = if (isPrimary) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (isPrimary) theme.accentColor else theme.keyText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                layoutParams = LayoutParams(0, dp(34), 1f).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    marginStart = dp(3)
                    marginEnd = dp(3)
                }
                if (isPrimary) {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(17).toFloat()
                        setColor(theme.pillBg)
                    }
                }
                setPadding(dp(8), 0, dp(8), 0)
                setOnClickListener { listener?.onSuggestionClicked(word) }
            }
            centerContainer.addView(chip)
        }
    }

    private data class MenuPillSpec(
        @DrawableRes val iconRes: Int,
        val label: String,
        val highlighted: Boolean,
        val onClick: () -> Unit
    )

    private fun rebuildFeatureMenu() {
        featureGrid.removeAllViews()

        val page0 = listOf(
            MenuPillSpec(R.drawable.ic_emoji, "Emoji", false) { listener?.onOpenEmoji() },
            MenuPillSpec(R.drawable.ic_one_handed, "One-handed", oneHandedOn) { listener?.onToggleOneHanded() },
            MenuPillSpec(R.drawable.ic_text_edit, "Text editing", false) { listener?.onOpenTextEdit() },
            MenuPillSpec(R.drawable.ic_clipboard, "Clipboard", false) { listener?.onOpenClipboard() },
            MenuPillSpec(R.drawable.ic_resize, "Resize", false) { listener?.onCycleResize() },
            MenuPillSpec(R.drawable.ic_theme, "Theme", false) { listener?.onCycleTheme() }
        )

        val page1 = listOf(
            MenuPillSpec(R.drawable.ic_undo, "Undo", false) { listener?.onUndo() },
            MenuPillSpec(
                R.drawable.ic_autofill,
                if (autofillOn) "Auto-correct: ON" else "Auto-correct: OFF",
                autofillOn
            ) { listener?.onToggleAutofill() },
            MenuPillSpec(
                R.drawable.ic_text_edit,
                if (suggestionsOn) "Suggestions: ON" else "Suggestions: OFF",
                suggestionsOn
            ) { listener?.onToggleSuggestions() },
            MenuPillSpec(
                R.drawable.ic_numbers,
                if (numberRowOn) "Numbers: ON" else "Numbers: OFF",
                numberRowOn
            ) { listener?.onToggleNumberRow() },
            MenuPillSpec(R.drawable.ic_delete, "Reset Clipboard", false) { listener?.onResetClipboardNow() },
            MenuPillSpec(R.drawable.ic_settings, "Settings", false) { listener?.onOpenSettings() }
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
            row.addView(makeFeaturePill(pills[i]))
            row.addView(View(context).apply { layoutParams = LayoutParams(dp(10), 1) })
            if (i + 1 < pills.size) {
                row.addView(makeFeaturePill(pills[i + 1]))
            } else {
                row.addView(View(context).apply { layoutParams = LayoutParams(0, dp(46), 1f) })
            }
            featureGrid.addView(row)
            i += 2
        }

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
            text = if (menuPage == 0) "  More" else "  Back"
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

    private fun makeFeaturePill(spec: MenuPillSpec): LinearLayout {
        val fg = if (spec.highlighted) theme.actionKeyText else theme.keyText
        return LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(12), 0)
            layoutParams = LayoutParams(0, dp(46), 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(23).toFloat()
                setColor(if (spec.highlighted) theme.actionKeyBg else theme.pillBg)
            }
            addView(ImageView(context).apply {
                setImageDrawable(tintedDrawable(spec.iconRes, fg))
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                layoutParams = LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(10) }
            })
            addView(TextView(context).apply {
                text = spec.label
                setTextColor(fg)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
            })
            setOnClickListener { spec.onClick() }
        }
    }

    private fun makeCircleIconButton(@DrawableRes iconRes: Int, sizePx: Int, onClick: () -> Unit): ImageView {
        return ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LayoutParams(sizePx, sizePx)
            setImageDrawable(tintedDrawable(iconRes, theme.keyText))
            setOnClickListener { onClick() }
        }
    }

    private fun styleCircleIconButton(iv: ImageView, @DrawableRes iconRes: Int, active: Boolean) {
        val fg = if (active) theme.actionKeyText else theme.keyText
        iv.setImageDrawable(tintedDrawable(iconRes, fg))
        iv.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (active) theme.actionKeyBg else theme.pillBg)
        }
    }

    private fun tintedDrawable(@DrawableRes resId: Int, color: Int) =
        ContextCompat.getDrawable(context, resId)?.mutate()?.apply { setTint(color) }

    private fun dp(v: Int): Int = (v * density).toInt()
}

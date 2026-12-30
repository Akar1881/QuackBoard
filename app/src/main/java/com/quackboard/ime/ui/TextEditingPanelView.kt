package com.quackboard.ime.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.quackboard.ime.model.KeyboardLanguage
import com.quackboard.ime.model.KeyboardTheme

/**
 * Combined Gboard Text Editing panel + Advanced Kurdish Keyboard Cut/Copy/Paste/Select popup
 * (matching Screenshot 5) plus quick Kurdish/English switcher.
 */
class TextEditingPanelView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onCut()
        fun onCopy()
        fun onPaste()
        fun onSelectAll()
        fun onMoveCursor(dx: Int, dy: Int)
        fun onSwitchLanguage(lang: KeyboardLanguage)
        fun onClose()
    }

    var listener: Listener? = null
    private var theme: KeyboardTheme = KeyboardTheme.GBOARD_DARK
    private val density = resources.displayMetrics.density

    init {
        orientation = VERTICAL
        setPadding(dp(12), dp(10), dp(12), dp(12))
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(246))
        rebuild()
    }

    fun applyTheme(newTheme: KeyboardTheme) {
        theme = newTheme
        rebuild()
    }

    private fun rebuild() {
        removeAllViews()
        setBackgroundColor(theme.keyboardBg)

        // Header
        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(8)
            }
        }
        val back = makeBtn("← Back", theme.specialKeyBg, theme.keyText, dp(76)) {
            listener?.onClose()
        }
        val title = TextView(context).apply {
            text = "Text Editing"
            gravity = Gravity.CENTER
            setTextColor(theme.keyText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        val ckbQuick = makeBtn("کوردی", theme.pillBg, theme.accentColor, dp(66)) {
            listener?.onSwitchLanguage(KeyboardLanguage.KURDISH_SORANI)
            listener?.onClose()
        }
        val enQuick = makeBtn("ENG", theme.pillBg, theme.accentColor, dp(58)) {
            listener?.onSwitchLanguage(KeyboardLanguage.ENGLISH)
            listener?.onClose()
        }
        header.addView(back)
        header.addView(title)
        header.addView(ckbQuick)
        header.addView(android.view.View(context).apply { layoutParams = LayoutParams(dp(6), 1) })
        header.addView(enQuick)
        addView(header)

        // Row 1: Cut / Select All (matching Screenshot 5)
        addView(makeRow(
            "✂  Cut" to { listener?.onCut() },
            "⛶  Select All" to { listener?.onSelectAll() }
        ))

        // Row 2: Paste / Copy (matching Screenshot 5)
        addView(makeRow(
            "📋  Paste" to { listener?.onPaste() },
            "❐  Copy" to { listener?.onCopy() }
        ))

        // Row 3: Directional cursor controls
        val navRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(4)
            }
        }
        val arrows = listOf(
            "◀" to { listener?.onMoveCursor(-1, 0) },
            "▲" to { listener?.onMoveCursor(0, -1) },
            "▼" to { listener?.onMoveCursor(0, 1) },
            "▶" to { listener?.onMoveCursor(1, 0) }
        )
        arrows.forEachIndexed { idx, (lbl, act) ->
            if (idx > 0) navRow.addView(android.view.View(context).apply { layoutParams = LayoutParams(dp(8), 1) })
            navRow.addView(TextView(context).apply {
                text = lbl
                gravity = Gravity.CENTER
                setTextColor(theme.keyText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(theme.specialKeyBg)
                }
                setOnClickListener { act() }
            })
        }
        addView(navRow)
    }

    private fun makeRow(left: Pair<String, () -> Unit>, right: Pair<String, () -> Unit>): LinearLayout {
        return LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(52)).apply {
                bottomMargin = dp(8)
            }
            addView(makeActionCard(left.first, left.second))
            addView(android.view.View(context).apply { layoutParams = LayoutParams(dp(10), 1) })
            addView(makeActionCard(right.first, right.second))
        }
    }

    private fun makeActionCard(label: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(theme.keyText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(theme.keyBg)
                setStroke(dp(1), theme.dividerColor)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeBtn(label: String, bg: Int, fg: Int, widthPx: Int, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            layoutParams = LayoutParams(widthPx, dp(30))
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat()
                setColor(bg)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun dp(v: Int): Int = (v * density).toInt()
}

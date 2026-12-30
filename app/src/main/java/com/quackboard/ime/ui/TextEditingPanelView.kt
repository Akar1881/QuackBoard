package com.quackboard.ime.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.quackboard.ime.R
import com.quackboard.ime.model.KeyboardLanguage
import com.quackboard.ime.model.KeyboardTheme

/**
 * Gboard-style Text Editing panel with crisp monochrome Material vector icons (zero emojis).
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

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(8)
            }
        }
        val back = ImageView(context).apply {
            setImageDrawable(tintedDrawable(R.drawable.ic_back, theme.keyText))
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LayoutParams(dp(34), dp(34))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(theme.specialKeyBg)
            }
            setOnClickListener { listener?.onClose() }
        }
        val title = TextView(context).apply {
            text = "Text Editing"
            gravity = Gravity.CENTER
            setTextColor(theme.keyText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        val ckbQuick = makePillText("کوردی", dp(64)) {
            listener?.onSwitchLanguage(KeyboardLanguage.KURDISH_SORANI)
            listener?.onClose()
        }
        val enQuick = makePillText("ENG", dp(56)) {
            listener?.onSwitchLanguage(KeyboardLanguage.ENGLISH)
            listener?.onClose()
        }
        header.addView(back)
        header.addView(title)
        header.addView(ckbQuick)
        header.addView(View(context).apply { layoutParams = LayoutParams(dp(6), 1) })
        header.addView(enQuick)
        addView(header)

        addView(makeActionRow(
            Triple(R.drawable.ic_cut, "Cut") { listener?.onCut(); Unit },
            Triple(R.drawable.ic_select_all, "Select All") { listener?.onSelectAll(); Unit }
        ))

        addView(makeActionRow(
            Triple(R.drawable.ic_paste, "Paste") { listener?.onPaste(); Unit },
            Triple(R.drawable.ic_copy, "Copy") { listener?.onCopy(); Unit }
        ))

        val navRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(4)
            }
        }
        val arrows: List<Pair<Int, () -> Unit>> = listOf(
            R.drawable.ic_arrow_left to { listener?.onMoveCursor(-1, 0) },
            R.drawable.ic_arrow_up to { listener?.onMoveCursor(0, -1) },
            R.drawable.ic_arrow_down to { listener?.onMoveCursor(0, 1) },
            R.drawable.ic_arrow_right to { listener?.onMoveCursor(1, 0) }
        )
        arrows.forEachIndexed { idx, (iconRes, act) ->
            if (idx > 0) navRow.addView(View(context).apply { layoutParams = LayoutParams(dp(8), 1) })
            navRow.addView(ImageView(context).apply {
                setImageDrawable(tintedDrawable(iconRes, theme.keyText))
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(12), dp(12), dp(12), dp(12))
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

    private fun makeActionRow(
        left: Triple<Int, String, () -> Unit>,
        right: Triple<Int, String, () -> Unit>
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(52)).apply {
                bottomMargin = dp(8)
            }
            addView(makeActionCard(left.first, left.second, left.third))
            addView(View(context).apply { layoutParams = LayoutParams(dp(10), 1) })
            addView(makeActionCard(right.first, right.second, right.third))
        }
    }

    private fun makeActionCard(@DrawableRes iconRes: Int, label: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(theme.keyBg)
                setStroke(dp(1), theme.dividerColor)
            }
            addView(ImageView(context).apply {
                setImageDrawable(tintedDrawable(iconRes, theme.keyText))
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                layoutParams = LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(8) }
            })
            addView(TextView(context).apply {
                text = label
                setTextColor(theme.keyText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            })
            setOnClickListener { onClick() }
        }
    }

    private fun makePillText(label: String, widthPx: Int, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(theme.accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            layoutParams = LayoutParams(widthPx, dp(30))
            background = GradientDrawable().apply {
                cornerRadius = dp(15).toFloat()
                setColor(theme.pillBg)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun tintedDrawable(@DrawableRes resId: Int, color: Int) =
        ContextCompat.getDrawable(context, resId)?.mutate()?.apply { setTint(color) }

    private fun dp(v: Int): Int = (v * density).toInt()
}

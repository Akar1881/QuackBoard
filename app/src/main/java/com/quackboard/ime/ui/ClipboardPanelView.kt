package com.quackboard.ime.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.quackboard.ime.R
import com.quackboard.ime.clipboard.ClipItem
import com.quackboard.ime.clipboard.ClipboardRepository
import com.quackboard.ime.model.ClipboardResetPolicy
import com.quackboard.ime.model.KeyboardTheme
import com.quackboard.ime.settings.Prefs

/**
 * Gboard-style 2-column Clipboard panel with monochrome Material vector icons
 * and configurable retention schedule (Manual / On Reboot / Daily / Monthly / Yearly).
 */
class ClipboardPanelView(
    context: Context,
    private val repository: ClipboardRepository,
    private val prefs: Prefs
) : LinearLayout(context) {

    interface Listener {
        fun onPasteClip(text: String)
        fun onCloseClipboard()
    }

    var listener: Listener? = null
    private var theme: KeyboardTheme = KeyboardTheme.GBOARD_DARK
    private val density = resources.displayMetrics.density

    private val header: LinearLayout
    private val policyChip: TextView
    private val clearBtn: TextView
    private val closeBtn: ImageView
    private val emptyLabel: TextView
    private val recyclerView: RecyclerView
    private val adapter = ClipAdapter()

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(264))

        header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(42))
        }

        closeBtn = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LayoutParams(dp(34), dp(34))
            setOnClickListener { listener?.onCloseClipboard() }
        }

        policyChip = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LayoutParams(0, dp(30), 1f).apply {
                marginStart = dp(8)
                marginEnd = dp(8)
            }
            setOnClickListener { cycleResetPolicy() }
        }

        clearBtn = TextView(context).apply {
            text = "Reset"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, dp(30))
            setOnClickListener {
                repository.resetAllManual()
                refresh()
            }
        }

        header.addView(closeBtn)
        header.addView(policyChip)
        header.addView(clearBtn)
        addView(header)

        emptyLabel = TextView(context).apply {
            text = "Clipboard is empty.\nCopied text appears here and stays according to your reset rule."
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(24), dp(32), dp(24), dp(32))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            visibility = GONE
        }
        addView(emptyLabel)

        recyclerView = RecyclerView(context).apply {
            layoutManager = GridLayoutManager(context, 2)
            adapter = this@ClipboardPanelView.adapter
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            setPadding(dp(8), dp(4), dp(8), dp(8))
            clipToPadding = false
        }
        addView(recyclerView)

        applyTheme(theme)
        refresh()
    }

    fun applyTheme(newTheme: KeyboardTheme) {
        theme = newTheme
        setBackgroundColor(theme.keyboardBg)
        closeBtn.setImageDrawable(tintedDrawable(R.drawable.ic_back, theme.keyText))
        emptyLabel.setTextColor(theme.hintText)

        policyChip.setTextColor(theme.accentColor)
        policyChip.background = GradientDrawable().apply {
            cornerRadius = dp(15).toFloat()
            setColor(theme.pillBg)
        }

        clearBtn.setTextColor(theme.keyText)
        clearBtn.background = GradientDrawable().apply {
            cornerRadius = dp(15).toFloat()
            setColor(theme.specialKeyBg)
        }
        refresh()
    }

    fun refresh() {
        policyChip.text = "Reset: ${prefs.clipboardResetPolicy.label}"
        val items = repository.getItems()
        if (items.isEmpty()) {
            emptyLabel.visibility = VISIBLE
            recyclerView.visibility = GONE
        } else {
            emptyLabel.visibility = GONE
            recyclerView.visibility = VISIBLE
            adapter.submit(items)
        }
    }

    private fun cycleResetPolicy() {
        val all = ClipboardResetPolicy.entries
        val next = all[(all.indexOf(prefs.clipboardResetPolicy) + 1) % all.size]
        prefs.clipboardResetPolicy = next
        refresh()
    }

    private fun tintedDrawable(@DrawableRes resId: Int, color: Int) =
        ContextCompat.getDrawable(context, resId)?.mutate()?.apply { setTint(color) }

    private inner class ClipAdapter : RecyclerView.Adapter<ClipAdapter.VH>() {
        private var items: List<ClipItem> = emptyList()

        fun submit(newItems: List<ClipItem>) {
            items = newItems
            notifyDataSetChanged()
        }

        inner class VH(
            val container: LinearLayout,
            val textView: TextView,
            val pinBtn: ImageView,
            val delBtn: ImageView
        ) : RecyclerView.ViewHolder(container)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val card = LinearLayout(parent.context).apply {
                orientation = VERTICAL
                setPadding(dp(10), dp(8), dp(8), dp(6))
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(84)
                ).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
            }
            val tv = TextView(parent.context).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            }
            val actions = LinearLayout(parent.context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(26))
            }
            val pin = ImageView(parent.context).apply {
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(4), dp(4), dp(4), dp(4))
                layoutParams = LayoutParams(dp(26), dp(26)).apply { marginEnd = dp(4) }
            }
            val del = ImageView(parent.context).apply {
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(4), dp(4), dp(4), dp(4))
                layoutParams = LayoutParams(dp(26), dp(26))
            }
            actions.addView(pin)
            actions.addView(del)
            card.addView(tv)
            card.addView(actions)
            return VH(card, tv, pin, del)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.container.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(theme.keyBg)
                if (item.pinned) setStroke(dp(1), theme.accentColor)
            }
            holder.textView.text = item.text
            holder.textView.setTextColor(theme.keyText)
            holder.pinBtn.setImageDrawable(
                tintedDrawable(
                    if (item.pinned) R.drawable.ic_pin else R.drawable.ic_pin_outline,
                    if (item.pinned) theme.accentColor else theme.hintText
                )
            )
            holder.delBtn.setImageDrawable(tintedDrawable(R.drawable.ic_close, theme.hintText))

            holder.container.setOnClickListener { listener?.onPasteClip(item.text) }
            holder.pinBtn.setOnClickListener {
                repository.togglePin(item.id)
                refresh()
            }
            holder.delBtn.setOnClickListener {
                repository.deleteItem(item.id)
                refresh()
            }
        }

        override fun getItemCount(): Int = items.size
    }

    private fun dp(v: Int): Int = (v * density).toInt()
}

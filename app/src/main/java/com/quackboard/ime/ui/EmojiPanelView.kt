package com.quackboard.ime.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.quackboard.ime.R
import com.quackboard.ime.model.KeyboardTheme

/**
 * Gboard-style Emoji Picker with categorized tabs, recents, live keyword search,
 * smooth RecyclerView grid, ABC return button, and Backspace.
 */
class EmojiPanelView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onEmojiSelected(emoji: String)
        fun onBackspace()
        fun onCloseEmoji()
    }

    var listener: Listener? = null
    private var theme: KeyboardTheme = KeyboardTheme.GBOARD_DARK
    private val density = resources.displayMetrics.density
    private val sp = context.applicationContext.getSharedPreferences("quackboard_emoji", Context.MODE_PRIVATE)

    private val searchInput: EditText
    private val recyclerView: RecyclerView
    private val categoryBar: LinearLayout
    private val bottomBar: LinearLayout
    private val adapter = EmojiAdapter()

    private data class EmojiCategory(val icon: String, val name: String, val emojis: List<String>)

    private val categories: List<EmojiCategory> = listOf(
        EmojiCategory("🕒", "Recents", emptyList()),
        EmojiCategory("😀", "Smileys", listOf(
            "😀","😃","😄","😁","😆","😅","🤣","😂","🙂","🙃","😉","😊","😇","🥰","😍","🤩","😘","😗","😚","😙",
            "🥲","😋","😛","😜","🤪","😝","🤑","🤗","🤭","🤫","🤔","🫡","🤐","🤨","😐","😑","😶","😏","😒","🙄",
            "😬","😮‍💨","🤥","😌","😔","😪","🤤","😴","😷","🤒","🤕","🤢","🤮","🤧","🥵","🥶","🥴","😵","🤯","🤠",
            "🥳","🥸","😎","🤓","🧐","😕","🫤","😟","🙁","☹️","😮","😯","😲","😳","🥺","🥹","😦","😧","😨","😰",
            "😥","😢","😭","😱","😖","😣","😞","😓","😩","😫","🥱","😤","😡","😠","🤬","😈","👿","💀","☠️","💩",
            "🤡","👹","👺","👻","👽","👾","🤖"
        )),
        EmojiCategory("👋", "People", listOf(
            "👋","🤚","🖐️","✋","🖖","🫱","🫲","👌","🤌","🤏","✌️","🤞","🫰","🤟","🤘","🤙","👈","👉","👆","👇",
            "☝️","👍","👎","✊","👊","🤛","🤜","👏","🙌","🫶","👐","🤲","🤝","🙏","✍️","💅","💪","🦾","👀","👁️",
            "🧠","🫀","👤","👥","👶","🧒","👦","👧","🧑","👨","👩","🧓","👴","👵","👮","🕵️","👷","🤴","👸","👳",
            "🧕","🤵","👰","🤰","👼","🎅","🦸","🦹","🧙","🧚","🧛","🧜","🧝","🏃","💃","🕺","🧘","🫂"
        )),
        EmojiCategory("🦆", "Animals", listOf(
            "🦆","🐶","🐱","🐭","🐹","🐰","🦊","🐻","🐼","🐻‍❄️","🐨","🐯","🦁","🐮","🐷","🐸","🐵","🙈","🙉","🙊",
            "🐔","🐧","🐦","🐤","🐣","🦅","🦉","🦇","🐺","🐗","🐴","🦄","🐝","🪱","🐛","🦋","🐌","🐞","🐜","🐢",
            "🐍","🦎","🦖","🦕","🐙","🦑","🦐","🦞","🦀","🐠","🐟","🐬","🐳","🐋","🦈","🐊","🐘","🦒","🦓","🐪",
            "🌸","💐","🌷","🌹","🌺","🌻","🌼","🌱","🌿","☘️","🍀","🍁","🍂","🍃","🌍","🌙","⭐","🌟","✨","🔥","💧","🌈"
        )),
        EmojiCategory("🍕", "Food", listOf(
            "🍏","🍎","🍐","🍊","🍋","🍌","🍉","🍇","🍓","🫐","🍈","🍒","🍑","🥭","🍍","🥥","🥝","🍅","🥑","🥦",
            "🌶️","🌽","🥕","🧄","🧅","🥔","🍠","🥐","🥖","🍞","🧀","🥚","🍳","🥞","🧇","🥓","🥩","🍗","🍖","🌭",
            "🍔","🍟","🍕","🫓","🥪","🥙","🧆","🌮","🌯","🥗","🍝","🍜","🍲","🍛","🍣","🍱","🥟","🍤","🍙","🍚",
            "🍨","🍧","🍦","🥧","🧁","🍰","🎂","🍮","🍭","🍬","🍫","🍿","🍩","🍪","☕","🍵","🧃","🥤","🧋","🍺","🍷","🥂"
        )),
        EmojiCategory("✈️", "Travel", listOf(
            "🚗","🚕","🚙","🚌","🚎","🏎️","🚓","🚑","🚒","🚐","🛻","🚚","🚛","🚜","🛵","🏍️","🚲","🛴","🚨","🚔",
            "🚆","🚇","🚈","🚉","✈️","🛫","🛬","🛩️","🚀","🛸","🚁","⛵","🚤","🛳️","⛴️","🚢","⚓","🗺️","🧭","🏔️",
            "⛰️","🌋","🗻","🏕️","🏖️","🏜️","🏝️","🏟️","🏛️","🏗️","🏘️","🏠","🏡","🏢","🏥","🏦","🏨","🏪","🏫","🕌",
            "🌅","🌄","🌠","🎇","🎆","🌇","🌆","🏙️","🌃","🌌","🌉","🌁"
        )),
        EmojiCategory("⚽", "Activities", listOf(
            "⚽","🏀","🏈","⚾","🥎","🎾","🏐","🏉","🎱","🏓","🏸","🏒","🥊","🥋","🥅","⛳","⛸️","🎿","🛹","🛼",
            "🏆","🥇","🥈","🥉","🏅","🎖️","🎫","🎟️","🎪","🎭","🎨","🎬","🎤","🎧","🎼","🎹","🥁","🎷","🎺","🎸",
            "🎻","🎲","♟️","🎯","🎳","🎮","🕹️","🎰","🧩","🎉","🎊","🎈","🎁","🎀","🕯️","🪔"
        )),
        EmojiCategory("💡", "Objects", listOf(
            "⌚","📱","📲","💻","⌨️","🖥️","🖨️","🖱️","💾","💿","📀","📷","📸","📹","🎥","📞","☎️","📺","📻","🎙️",
            "⏰","⏱️","⏲️","🕰️","🔋","🔌","💡","🔦","🕯️","💸","💵","💴","💶","💷","💰","💳","💎","⚖️","🔧","🔨",
            "⚒️","🛠️","⛏️","🔩","⚙️","🧲","🔫","💣","🧨","🔪","⚔️","🛡️","🔑","🗝️","🔒","🔓","📌","📍","📎","✂️",
            "📝","✏️","✒️","🖊️","🖌️","📚","📖","🔖","🏷️","📦","📫","📮","✉️","📧","📨","📩","📤","📥","🗑️"
        )),
        EmojiCategory("❤️", "Symbols", listOf(
            "❤️","🧡","💛","💚","💙","💜","🖤","🤍","🤎","💔","❤️‍🔥","💕","💞","💓","💗","💖","💘","💝","💟","☮️",
            "✝️","☪️","🕉️","☸️","✡️","🔯","🕎","☯️","☦️","🛐","⛎","♈","♉","♊","♋","♌","♍","♎","♏","♐",
            "♑","♒","♓","🆔","⚛️","☢️","☣️","📴","📳","✅","☑️","✔️","❌","❎","➕","➖","➗","✖️","♾️","‼️",
            "⁉️","❓","❔","❕","❗","〰️","💯","🔴","🟠","🟡","🟢","🔵","🟣","⚫","⚪","🟤","🔺","🔻","🔸","🔹"
        )),
        EmojiCategory("🏁", "Flags", listOf(
            "🏁","🚩","🎌","🏴","🏳️","🏳️‍🌈","🏳️‍⚧️","🏴‍☠️","🇮🇶","🇬🇧","🇺🇸","🇨🇦","🇩🇪","🇫🇷","🇮🇹","🇪🇸","🇳🇱","🇸🇪","🇳🇴","🇫🇮",
            "🇨🇭","🇦🇹","🇧🇪","🇵🇱","🇹🇷","🇮🇷","🇸🇾","🇯🇴","🇱🇧","🇪🇬","🇸🇦","🇦🇪","🇶🇦","🇰🇼","🇯🇵","🇰🇷","🇨🇳","🇮🇳","🇧🇷","🇦🇺"
        ))
    )

    private var activeCategoryIndex = 1

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(276))

        // Search bar
        searchInput = EditText(context).apply {
            hint = "Search emojis (smile, duck, heart, food...)"
            isSingleLine = true
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(36)).apply {
                setMargins(dp(10), dp(6), dp(10), dp(6))
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    filterEmojis(s?.toString().orEmpty())
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        addView(searchInput)

        // Category tab strip
        categoryBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(34))
            setPadding(dp(4), 0, dp(4), 0)
        }
        addView(categoryBar)

        // Emoji grid
        recyclerView = RecyclerView(context).apply {
            layoutManager = GridLayoutManager(context, 8)
            adapter = this@EmojiPanelView.adapter
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            setPadding(dp(6), dp(2), dp(6), dp(2))
            clipToPadding = false
        }
        addView(recyclerView)

        // Bottom bar: ABC return + Backspace
        bottomBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(40))
            setPadding(dp(10), dp(4), dp(10), dp(6))
        }
        val abcBtn = TextView(context).apply {
            text = "ABC"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            layoutParams = LayoutParams(dp(64), dp(32))
            setOnClickListener { listener?.onCloseEmoji() }
        }
        val spacer = View(context).apply { layoutParams = LayoutParams(0, 1, 1f) }
        val bsBtn = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(12), dp(6), dp(12), dp(6))
            layoutParams = LayoutParams(dp(56), dp(32))
            setOnClickListener { listener?.onBackspace() }
        }
        bottomBar.addView(abcBtn)
        bottomBar.addView(spacer)
        bottomBar.addView(bsBtn)
        addView(bottomBar)

        applyTheme(theme)
        selectCategory(if (getRecents().isNotEmpty()) 0 else 1)
    }

    fun applyTheme(newTheme: KeyboardTheme) {
        theme = newTheme
        setBackgroundColor(theme.keyboardBg)
        searchInput.setTextColor(theme.keyText)
        searchInput.setHintTextColor(theme.hintText)
        searchInput.background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(theme.pillBg)
        }
        bottomBar.setBackgroundColor(theme.keyboardBg)
        for (i in 0 until bottomBar.childCount) {
            val child = bottomBar.getChildAt(i)
            if (child is TextView) {
                child.setTextColor(theme.keyText)
                child.background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(theme.specialKeyBg)
                }
            } else if (child is ImageView) {
                child.setImageDrawable(
                    ContextCompat.getDrawable(context, R.drawable.ic_backspace)?.mutate()?.apply {
                        setTint(theme.keyText)
                    }
                )
                child.background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(theme.specialKeyBg)
                }
            }
        }
        rebuildCategoryBar()
    }

    private fun rebuildCategoryBar() {
        categoryBar.removeAllViews()
        categories.forEachIndexed { idx, cat ->
            val tab = TextView(context).apply {
                text = cat.icon
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                alpha = if (idx == activeCategoryIndex) 1.0f else 0.55f
                setOnClickListener {
                    searchInput.setText("")
                    selectCategory(idx)
                }
            }
            categoryBar.addView(tab)
        }
    }

    private fun selectCategory(index: Int) {
        activeCategoryIndex = index
        rebuildCategoryBar()
        val list = if (index == 0) getRecents() else categories[index].emojis
        adapter.submit(list)
        recyclerView.scrollToPosition(0)
    }

    private fun filterEmojis(query: String) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            selectCategory(activeCategoryIndex)
            return
        }
        val matched = categories.drop(1)
            .filter { it.name.lowercase().contains(q) }
            .flatMap { it.emojis }
            .ifEmpty {
                // Simple keyword mapping for common searches
                when {
                    q.contains("heart") || q.contains("love") -> listOf("❤️","🧡","💛","💚","💙","💜","🖤","🤍","💕","💖","😍","🥰","😘")
                    q.contains("duck") || q.contains("bird") -> listOf("🦆","🐤","🐣","🦅","🦉","🐦","🐧")
                    q.contains("laugh") || q.contains("lol") -> listOf("😂","🤣","😆","😁","😄","😅")
                    q.contains("cry") || q.contains("sad") -> listOf("😢","😭","😔","😞","🥺","💔")
                    q.contains("fire") || q.contains("hot") -> listOf("🔥","❤️‍🔥","🥵","☀️","💥")
                    q.contains("ok") || q.contains("good") || q.contains("yes") -> listOf("👍","👌","✅","✔️","💯","👏","🙌")
                    else -> categories.drop(1).flatMap { it.emojis }.take(40)
                }
            }
        adapter.submit(matched)
    }

    private fun getRecents(): List<String> {
        val raw = sp.getString("recents", "") ?: ""
        return if (raw.isEmpty()) emptyList() else raw.split(",").filter { it.isNotEmpty() }
    }

    private fun recordRecent(emoji: String) {
        val list = getRecents().toMutableList()
        list.remove(emoji)
        list.add(0, emoji)
        sp.edit().putString("recents", list.take(32).joinToString(",")).apply()
    }

    private inner class EmojiAdapter : RecyclerView.Adapter<EmojiAdapter.VH>() {
        private var items: List<String> = emptyList()

        fun submit(newItems: List<String>) {
            items = newItems
            notifyDataSetChanged()
        }

        inner class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val tv = TextView(parent.context).apply {
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
            }
            return VH(tv)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val emoji = items[position]
            holder.tv.text = emoji
            holder.tv.setOnClickListener {
                recordRecent(emoji)
                listener?.onEmojiSelected(emoji)
            }
        }

        override fun getItemCount(): Int = items.size
    }

    private fun dp(v: Int): Int = (v * density).toInt()
}

package com.quackboard.ime.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import kotlin.math.abs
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
 * Tall, dense Gboard-style Emoji Picker with newer Unicode 14/15/15.1 emojis,
 * 9-column crowded grid, generous scrollable emoji viewport, monochrome Recents & Backspace icons,
 * and configurable startup tab (Smileys first by default; Recents optional in Settings).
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
        EmojiCategory("", "Recents", emptyList()),
        EmojiCategory("😀", "Smileys", listOf(
            "😀","😃","😄","😁","😆","😅","🤣","😂","🙂","🙃","🫠","😉","😊","😇","🥰","😍","🤩","😘","😗","☺️",
            "😚","😙","🥲","😋","😛","😜","🤪","😝","🤑","🤗","🤭","🫢","🫣","🤫","🤔","🫡","🤐","🤨","😐","😑",
            "😶","🫥","😶‍🌫️","😏","😒","🙄","😬","😮‍💨","🤥","🫨","🙂‍↔️","🙂‍↕️","😌","😔","😪","🤤","😴","😷","🤒","🤕",
            "🤢","🤮","🤧","🥵","🥶","🥴","😵","😵‍💫","🤯","🤠","🥳","🥸","😎","🤓","🧐","😕","🫤","😟","🙁","☹️",
            "😮","😯","😲","😳","🥺","🥹","😦","😧","😨","😰","😥","😢","😭","😱","😖","😣","😞","😓","😩","😫",
            "🥱","😤","😡","😠","🤬","😈","👿","💀","☠️","💩","🤡","👹","👺","👻","👽","👾","🤖","😺","😸","😹",
            "😻","😼","😽","🙀","😿","😾","💋","💌","💘","💝","💖","💗","💓","💞","💕","💟","❣️","💔","❤️‍🔥","❤️‍🩹",
            "❤️","🩷","🧡","💛","💚","💙","🩵","💜","🤎","🖤","🩶","🤍","💯","💢","💥","💫","💦","💨","🕳️","🫧"
        )),
        EmojiCategory("👋", "People", listOf(
            "👋","🤚","🖐️","✋","🖖","🫱","🫲","🫳","🫴","🫷","🫸","👌","🤌","🤏","✌️","🤞","🫰","🤟","🤘","🤙",
            "👈","👉","👆","🖕","👇","☝️","🫵","👍","👎","✊","👊","🤛","🤜","👏","🙌","🫶","👐","🤲","🤝","🙏",
            "✍️","💅","🤳","💪","🦾","🦿","🦵","🦶","👂","🦻","👃","🧠","🫀","🫁","🦷","🦴","👀","👁️","👅","👄",
            "🫦","👶","🧒","👦","👧","🧑","👱","👨","🧔","👩","🧓","👴","👵","🙍","🙎","🙅","🙆","💁","🙋","🧏",
            "🙇","🤦","🤷","👮","🕵️","💂","🥷","👷","🫅","🤴","👸","👳","👲","🧕","🤵","👰","🤰","🫃","🫄","🤱",
            "👼","🎅","🤶","🦸","🦹","🧙","🧚","🧛","🧜","🧝","🧞","🧟","🧌","💆","💇","🚶","🧍","🧎","🏃","💃",
            "🕺","🕴️","👯","🧖","🧗","🤺","🏇","⛷️","🏂","🏌️","🏄","🚣","🏊","⛹️","🏋️","🚴","🚵","🤸","🤼","🤽",
            "🤾","🤹","🧘","🛀","🛌","🧑‍🤝‍🧑","👭","👫","👬","💏","💑","🫂","👪","🗣️","👤","👥","👣"
        )),
        EmojiCategory("🦆", "Animals", listOf(
            "🦆","🪿","🐶","🐱","🐭","🐹","🐰","🦊","🐻","🐼","🐻‍❄️","🐨","🐯","🦁","🐮","🐷","🐽","🐸","🐵","🙈",
            "🙉","🙊","🐒","🐔","🐧","🐦","🐦‍⬛","🐦‍🔥","🐤","🐣","🐥","🦅","🦉","🦇","🐺","🐗","🐴","🦄","🐝","🪱",
            "🐛","🦋","🐌","🐞","🐜","🪰","🪲","🪳","🦟","🦗","🕷️","🕸️","🦂","🐢","🐍","🦎","🦖","🦕","🐙","🦑",
            "🦐","🦞","🦀","🪼","🪸","🐡","🐠","🐟","🐬","🐳","🐋","🦈","🐊","🐅","🐆","🦓","🦍","🦧","🦣","🐘",
            "🦛","🦏","🐪","🐫","🦒","🦘","🦬","🐃","🐂","🐄","🐎","🐖","🐏","🐑","🦙","🐐","🦌","🫎","🐕","🐩",
            "🐈","🐓","🦃","🦤","🦚","🦜","🪽","🦢","🦩","🕊️","🐇","🦝","🦨","🦡","🦫","🦦","🦥","🐁","🐀","🐿️",
            "🦔","🐾","🐉","🐲","🌵","🎄","🌲","🌳","🌴","🪵","🌱","🌿","☘️","🍀","🎍","🪴","🎋","🍃","🍂","🍁",
            "🪺","🪹","🍄","🍄‍🟫","🐚","🪨","🌾","💐","🌷","🌹","🥀","🪷","🌺","🌸","🌼","🌻","🪻","🌞","🌝","🌛",
            "🌜","🌚","🌕","🌖","🌗","🌘","🌑","🌒","🌓","🌔","🌙","🌎","🌍","🌏","🪐","💫","⭐","🌟","✨","⚡",
            "☄️","💥","🔥","🌪️","🌈","☀️","🌤️","⛅","🌥️","☁️","🌦️","🌧️","⛈️","🌩️","🌨️","❄️","☃️","⛄","🌬️","💧"
        )),
        EmojiCategory("🍕", "Food", listOf(
            "🍏","🍎","🍐","🍊","🍋","🍋‍🟩","🍌","🍉","🍇","🍓","🫐","🍈","🍒","🍑","🥭","🍍","🥥","🥝","🍅","🍆",
            "🥑","🥦","🥬","🥒","🌶️","🫑","🌽","🥕","🫒","🧄","🧅","🥔","🍠","🫚","🫛","🥐","🥯","🍞","🥖","🥨",
            "🧀","🥚","🍳","🧈","🥞","🧇","🥓","🥩","🍗","🍖","🦴","🌭","🍔","🍟","🍕","🫓","🥪","🥙","🧆","🌮",
            "🌯","🫔","🥗","🥘","🫕","🥫","🍝","🍜","🍲","🍛","🍣","🍱","🥟","🦪","🍤","🍙","🍚","🍘","🍥","🥠",
            "🥮","🍢","🍡","🍧","🍨","🍦","🥧","🧁","🍰","🎂","🍮","🍭","🍬","🍫","🍿","🍩","🍪","🌰","🥜","🫘",
            "🍯","🥛","🍼","🫖","☕","🍵","🧃","🥤","🧋","🫙","🍶","🍺","🍻","🥂","🍷","🫗","🥃","🍸","🍹","🧉",
            "🍾","🧊","🥄","🍴","🍽️","🥣","🥡","🥢","🧂"
        )),
        EmojiCategory("✈️", "Travel", listOf(
            "🚗","🚕","🚙","🚌","🚎","🏎️","🚓","🚑","🚒","🚐","🛻","🚚","🚛","🚜","🦯","🦽","🦼","🛴","🚲","🛵",
            "🏍️","🛺","🚨","🚔","🚍","🚘","🚖","🛞","🚡","🚠","🚟","🚃","🚋","🚞","🚝","🚄","🚅","🚈","🚂","🚆",
            "🚇","🚊","🚉","✈️","🛫","🛬","🛩️","💺","🛰️","🚀","🛸","🚁","🛶","⛵","🚤","🛥️","🛳️","⛴️","🚢","⚓",
            "🪝","⛽","🚧","🚦","🚥","🚏","🗺️","🗿","🗽","🗼","🏰","🏯","🏟️","🎡","🎢","🎠","⛲","⛱️","🏖️","🏝️",
            "🏜️","🌋","⛰️","🏔️","🗻","🏕️","⛺","🛖","🏠","🏡","🏘️","🏚️","🏗️","🏭","🏢","🏬","🏣","🏤","🏥","🏦",
            "🏨","🏪","🏫","🏩","💒","🏛️","⛪","🕌","🕍","🛕","🕋","⛩️","🛤️","🛣️","🗾","🎑","🏞️","🌅","🌄","🌠",
            "🎇","🎆","🌇","🌆","🏙️","🌃","🌌","🌉","🌁"
        )),
        EmojiCategory("⚽", "Activities", listOf(
            "⚽","🏀","🏈","⚾","🥎","🎾","🏐","🏉","🥏","🎱","🪀","🏓","🏸","🏒","🏑","🥍","🏏","🪃","🥅","⛳",
            "🪁","🏹","🎣","🤿","🥊","🥋","🎽","🛹","🛼","🛷","⛸️","🥌","🎿","⛷️","🏂","🪂","🏆","🥇","🥈","🥉",
            "🏅","🎖️","🏵️","🎗️","🎫","🎟️","🎪","🤹","🎭","🩰","🎨","🎬","🎤","🎧","🎼","🎹","🥁","🪘","🎷","🎺",
            "🪗","🎸","🪕","🎻","🪈","🪇","🎲","♟️","🎯","🎳","🎮","🕹️","🎰","🧩","🎉","🎊","🎈","🎁","🎀","🪅",
            "🪩","🕯️","🪔","🧧","🎆","🎇","🧨","✨","🎃","🎄","🎋","🎍","🎎","🎏","🎐","🎑"
        )),
        EmojiCategory("💡", "Objects", listOf(
            "⌚","📱","📲","💻","⌨️","🖥️","🖨️","🖱️","🖲️","🕹️","🗜️","💽","💾","💿","📀","📼","📷","📸","📹","🎥",
            "📽️","🎞️","📞","☎️","📟","📠","📺","📻","🎙️","🎚️","🎛️","🧭","⏱️","⏲️","⏰","🕰️","⌛","⏳","📡","🔋",
            "🪫","🔌","💡","🔦","🕯️","🧯","🛢️","💸","💵","💴","💶","💷","🪙","💰","💳","💎","⚖️","🪜","🧰","🪛",
            "🔧","🔨","⚒️","🛠️","⛏️"," carpentry","🔩","⚙️","🪤","🧱","⛓️","⛓️‍💥","🧲","🔫","💣","🧨","🪓","🔪","🗡️","⚔️",
            "🛡️","🚬","⚰️","🪦","⚱️","🏺","🔮","📿","🧿","🪬","💈","⚗️","🔭","🔬","🕳️","🩹","🩺","🩻","💊","💉",
            "🩸","🧬","🦠","🧫","🧪","🌡️","🧹","🪠","🧺","🧻","🚽","🚰","🚿","🛁","🧼","🪥","🪒","🧽","🪣","🧴",
            "🛎️","🔑","🗝️","🚪","🪑","🛋️","🛏️","🛌","🧸","🪆","🖼️","🪞","🪟","🛍️","🛒","🎁","🎈","🎏","🎀","🪄",
            "📌","📍","📎","🖇️","📏","📐","✂️","🗃️","🗄️","🗑️","🔒","🔓","🔏","🔐","📝","✏️","✒️","🖊️","🖌️","🖍️",
            "📚","📖","🔖","🏷️","📦","📫","📮","✉️","📧","📨","📩","📤","📥","📄","📃","📑","📊","📈","📉","📆"
        ).filter { !it.contains(" ") }),
        EmojiCategory("❤️", "Symbols", listOf(
            "❤️","🩷","🧡","💛","💚","💙","🩵","💜","🖤","🩶","🤍","🤎","💔","❤️‍🔥","❤️‍🩹","❣️","💕","💞","💓","💗",
            "💖","💘","💝","💟","☮️","✝️","☪️","🕉️","☸️","✡️","🔯","🕎","☯️","☦️","🛐","⛎","♈","♉","♊","♋",
            "♌","♍","♎","♏","♐","♑","♒","♓","🆔","⚛️","☢️","☣️","📴","📳","🈶","🈚","🈸","🈺","🈷️","✴️",
            "🆚","💮","🉐","㊙️","㊗️","🈴","🈵","🈹","🈲","🅰️","🅱️","🆎","🆑","🅾️","🆘","❌","⭕","🛑","⛔","📛",
            "🚫","💯","💢","♨️","🚷","🚯","🚳","🚱","🔞","📵","🚭","❗","❕","❓","❔","‼️","⁉️","🔅","🔆","〽️",
            "⚠️","🚸","🔱","⚜️","🔰","♻️","✅","🈯","💹","❇️","✳️","❎","🌐","💠","Ⓜ️","🌀","💤","🏧","🚾","♿",
            "🅿️","🛗","🈳","🈂️","🛂","🛃","🛄","🛅","🛜","🚹","🚺","🚼","⚧️","🚻","🚮","🎦","📶","🈁","🔣","ℹ️",
            "🔤","🔡","🔠","🆖","🆗","🆙","🆒","🆕","🆓","0️⃣","1️⃣","2️⃣","3️⃣","4️⃣","5️⃣","6️⃣","7️⃣","8️⃣","9️⃣","🔟",
            "🔴","🟠","🟡","🟢","🔵","🟣","🟤","⚫","⚪","🟥","🟧","🟨","🟩","🟦","🟪","🟫","⬛","⬜","🔺","🔻"
        )),
        EmojiCategory("🏁", "Flags", listOf(
            "🏁","🚩","🎌","🏴","🏳️","🏳️‍🌈","🏳️‍⚧️","🏴‍☠️","🇮🇶","🇬🇧","🇺🇸","🇨🇦","🇩🇪","🇫🇷","🇮🇹","🇪🇸","🇳🇱","🇸🇪","🇳🇴","🇫🇮",
            "🇩🇰","🇨🇭","🇦🇹","🇧🇪","🇵🇱","🇵🇹","🇬🇷","🇨🇿","🇭🇺","🇷🇴","🇺🇦","🇹🇷","🇮🇷","🇸🇾","🇯🇴","🇱🇧","🇵🇸","🇪🇬","🇸🇦","🇦🇪",
            "🇶🇦","🇰🇼","🇧🇭","🇴🇲","🇾🇪","🇲🇦","🇩🇿","🇹🇳","🇱🇾","🇯🇵","🇰🇷","🇨🇳","🇮🇳","🇵🇰","🇧🇩","🇮🇩","🇲🇾","🇹🇭","🇻🇳","🇵🇭",
            "🇦🇺","🇳🇿","🇧🇷","🇦🇷","🇲🇽","🇨🇴","🇨🇱","🇵🇪","🇿🇦","🇳🇬","🇰🇪","🇪🇹"
        ))
    )

    private var activeCategoryIndex = 1

    init {
        orientation = VERTICAL
        // Taller emoji panel so the scrollable emoji grid has generous viewing room
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(348))

        // Compact Search bar
        searchInput = EditText(context).apply {
            hint = "Search emojis..."
            isSingleLine = true
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(34)).apply {
                setMargins(dp(10), dp(4), dp(10), dp(4))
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
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(32))
            setPadding(dp(4), 0, dp(4), 0)
        }
        addView(categoryBar)

        // Dense 9-column scrollable emoji grid (~242dp of scrolling space!)
        recyclerView = RecyclerView(context).apply {
            layoutManager = GridLayoutManager(context, 9)
            adapter = this@EmojiPanelView.adapter
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            setPadding(dp(4), dp(2), dp(4), dp(2))
            clipToPadding = false
            addOnItemTouchListener(HorizontalTabSwipeListener())
        }
        addView(recyclerView)

        // Bottom bar: ABC return + Backspace
        bottomBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(38))
            setPadding(dp(10), dp(3), dp(10), dp(5))
        }
        val abcBtn = TextView(context).apply {
            text = "ABC"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            layoutParams = LayoutParams(dp(64), dp(30))
            setOnClickListener { listener?.onCloseEmoji() }
        }
        val spacer = View(context).apply { layoutParams = LayoutParams(0, 1, 1f) }
        val bsBtn = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(12), dp(5), dp(12), dp(5))
            layoutParams = LayoutParams(dp(56), dp(30))
            setOnClickListener { listener?.onBackspace() }
        }
        bottomBar.addView(abcBtn)
        bottomBar.addView(spacer)
        bottomBar.addView(bsBtn)
        addView(bottomBar)

        applyTheme(theme)
        selectCategory(1) // Default to Smileys (first emoji tab)
    }

    /**
     * Called each time the Emoji panel is opened so it respects the user's
     * "Open Recents First" setting (false by default -> always opens Smileys first).
     */
    fun onPanelOpened(openRecentsFirst: Boolean) {
        searchInput.setText("")
        val target = if (openRecentsFirst && getRecents().isNotEmpty()) 0 else 1
        selectCategory(target)
    }

    fun applyTheme(newTheme: KeyboardTheme) {
        theme = newTheme
        setBackgroundColor(theme.keyboardBg)
        searchInput.setTextColor(theme.keyText)
        searchInput.setHintTextColor(theme.hintText)
        searchInput.background = GradientDrawable().apply {
            cornerRadius = dp(17).toFloat()
            setColor(theme.pillBg)
        }
        bottomBar.setBackgroundColor(theme.keyboardBg)
        for (i in 0 until bottomBar.childCount) {
            val child = bottomBar.getChildAt(i)
            if (child is TextView) {
                child.setTextColor(theme.keyText)
                child.background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(theme.specialKeyBg)
                }
            } else if (child is ImageView) {
                child.setImageDrawable(
                    ContextCompat.getDrawable(context, R.drawable.ic_backspace)?.mutate()?.apply {
                        setTint(theme.keyText)
                    }
                )
                child.background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(theme.specialKeyBg)
                }
            }
        }
        rebuildCategoryBar()
    }

    private fun rebuildCategoryBar() {
        categoryBar.removeAllViews()
        categories.forEachIndexed { idx, cat ->
            val isActive = idx == activeCategoryIndex
            if (idx == 0) {
                // Monochrome history icon for Recents tab (no clock emoji!)
                val tab = ImageView(context).apply {
                    setImageDrawable(
                        ContextCompat.getDrawable(context, R.drawable.ic_history)?.mutate()?.apply {
                            setTint(if (isActive) theme.accentColor else theme.hintText)
                        }
                    )
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                    setOnClickListener {
                        searchInput.setText("")
                        selectCategory(0)
                    }
                }
                categoryBar.addView(tab)
            } else {
                val tab = TextView(context).apply {
                    text = cat.icon
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                    alpha = if (isActive) 1.0f else 0.5f
                    setOnClickListener {
                        searchInput.setText("")
                        selectCategory(idx)
                    }
                }
                categoryBar.addView(tab)
            }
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
                when {
                    q.contains("heart") || q.contains("love") -> listOf("❤️","🩷","🧡","💛","💚","💙","🩵","💜","🖤","🩶","🤍","💕","💖","😍","🥰","😘","🫶")
                    q.contains("duck") || q.contains("bird") -> listOf("🦆","🪿","🐤","🐣","🦅","🦉","🐦","🐦‍⬛","🐦‍🔥","🐧","🪽")
                    q.contains("laugh") || q.contains("lol") -> listOf("😂","🤣","😆","😁","😄","😅")
                    q.contains("cry") || q.contains("sad") -> listOf("😢","😭","😔","😞","🥺","🥹","💔")
                    q.contains("fire") || q.contains("hot") -> listOf("🔥","❤️‍🔥","🥵","☀️","💥")
                    q.contains("ok") || q.contains("good") || q.contains("yes") -> listOf("👍","👌","✅","✔️","💯","👏","🙌","🫡")
                    q.contains("melt") || q.contains("new") -> listOf("🫠","🫡","🫢","🫣","🫤","🫥","🫨","🥹","🫶","🩷","🩵","🩶","🫧","🪿","🪼","🐦‍🔥")
                    else -> categories.drop(1).flatMap { it.emojis }.take(54)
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
        sp.edit().putString("recents", list.take(45).joinToString(",")).apply()
    }

    private inner class HorizontalTabSwipeListener : RecyclerView.OnItemTouchListener {
        private var startX = 0f
        private var startY = 0f
        private var swipingHorizontal = false
        private val swipeThresholdPx = 56f * density
        private val lockSlopePx = 18f * density

        override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = e.x
                    startY = e.y
                    swipingHorizontal = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.x - startX
                    val dy = e.y - startY
                    if (!swipingHorizontal && abs(dx) > lockSlopePx && abs(dx) > abs(dy) * 1.45f) {
                        swipingHorizontal = true
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    swipingHorizontal = false
                }
            }
            return false
        }

        override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
            if (e.actionMasked == MotionEvent.ACTION_UP && swipingHorizontal) {
                val dx = e.x - startX
                val dy = e.y - startY
                swipingHorizontal = false
                if (abs(dx) > swipeThresholdPx && abs(dx) > abs(dy) * 1.2f) {
                    val target = if (dx < 0f) {
                        (activeCategoryIndex + 1).coerceAtMost(categories.size - 1)
                    } else {
                        (activeCategoryIndex - 1).coerceAtLeast(0)
                    }
                    if (target != activeCategoryIndex) {
                        searchInput.setText("")
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        selectCategory(target)
                    }
                }
            } else if (e.actionMasked == MotionEvent.ACTION_CANCEL) {
                swipingHorizontal = false
            }
        }

        override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {}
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
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36))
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

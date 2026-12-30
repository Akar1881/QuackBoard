package com.quackboard.ime.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.quackboard.ime.NativeEngine
import com.quackboard.ime.R
import com.quackboard.ime.model.KeySpec
import com.quackboard.ime.model.KeyType
import com.quackboard.ime.model.KeyboardLanguage
import com.quackboard.ime.model.KeyboardMode
import com.quackboard.ime.model.KeyboardTheme
import com.quackboard.ime.model.SpacebarGestureMode
import kotlin.math.abs

/**
 * Ultra-smooth, zero-allocation custom Canvas keyboard view styled after Gboard Material You
 * with crisp monochrome Material vector icons and Advanced Kurdish Keyboard hold-and-slide popups:
 * - Hold ANY character/symbol key -> floating popup strip that follows your finger; release to insert.
 * - Hold ENTER -> floating 2x2 Cut / Select / Paste / Copy grid that follows your finger; release to run.
 * - Hold GLOBE -> floating 2x3 SYM / Theme / Emoji / کوردی / ENG / Clipboard grid that follows your finger; release to run.
 */
class KeyboardCanvasView(context: Context) : View(context) {

    interface Listener {
        fun onKeyOutput(text: String)
        fun onBackspace()
        fun onDeleteWord()
        fun onEnter()
        fun onShiftTap()
        fun onShiftDoubleTap()
        fun onKurdishAltTap()
        fun onSymbolsToggle()
        fun onGlobeTap()
        fun onEmojiTap()
        fun onCursorMove(delta: Int)
        fun onCut()
        fun onCopy()
        fun onPaste()
        fun onSelectAll()
        fun onSwitchLanguage(lang: KeyboardLanguage)
        fun onOpenClipboard()
        fun onCycleTheme()
        fun onHideKeyboard()
        fun onLanguageSwitch()
    }

    var listener: Listener? = null
    var theme: KeyboardTheme = KeyboardTheme.GBOARD_DARK
        set(value) {
            field = value
            applyThemePaints()
            invalidate()
        }

    var language: KeyboardLanguage = KeyboardLanguage.KURDISH_SORANI
    var mode: KeyboardMode = KeyboardMode.ALPHA
    var hapticEnabled: Boolean = true
    var spacebarGestureMode: SpacebarGestureMode = SpacebarGestureMode.CURSOR_GLIDE
    var swipeUpSecondary: Boolean = true
    var swipeDownHide: Boolean = true
    var backspaceSwipeDeleteWord: Boolean = true
    var heightPercent: Int = 100
        set(value) {
            field = value.coerceIn(80, 125)
            requestLayout()
        }

    private data class KeyRect(val key: KeySpec, val rect: RectF)

    private data class PopupCell(
        val label: String,
        val icon: Drawable? = null,
        val rect: RectF = RectF(),
        val action: () -> Unit
    )

    private var rows: List<List<KeySpec>> = emptyList()
    private val laidOutKeys = ArrayList<KeyRect>(56)

    // Pre-loaded monochrome vector icons
    private val iconGlobe: Drawable? = loadDrawable(R.drawable.ic_globe)
    private val iconEmoji: Drawable? = loadDrawable(R.drawable.ic_emoji)
    private val iconBackspace: Drawable? = loadDrawable(R.drawable.ic_backspace)
    private val iconEnter: Drawable? = loadDrawable(R.drawable.ic_enter)
    private val iconShift: Drawable? = loadDrawable(R.drawable.ic_shift)
    private val iconShiftFilled: Drawable? = loadDrawable(R.drawable.ic_shift_filled)
    private val iconCut: Drawable? = loadDrawable(R.drawable.ic_cut)
    private val iconCopy: Drawable? = loadDrawable(R.drawable.ic_copy)
    private val iconPaste: Drawable? = loadDrawable(R.drawable.ic_paste)
    private val iconSelectAll: Drawable? = loadDrawable(R.drawable.ic_select_all)
    private val iconTheme: Drawable? = loadDrawable(R.drawable.ic_theme)
    private val iconClipboard: Drawable? = loadDrawable(R.drawable.ic_clipboard)

    // Pre-allocated paints
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val specialKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val actionKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pressedKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val actionTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
    }
    private val popupBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupCellBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupSelectedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupSelectedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val popupBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val capsDotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val tempRect = RectF()
    private val density = resources.displayMetrics.density

    // Touch & gesture state
    private var activeKey: KeyRect? = null
    private var downX = 0f
    private var downY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTime = 0L
    private var lastShiftTapTime = 0L
    private var spaceGlideAccumulatorPx = 0f
    private var isSpaceGliding = false

    // Unified hold-and-slide popup state (1D character strip OR 2D action grid)
    private val popupCells = ArrayList<PopupCell>(12)
    private var popupSelectedIndex: Int = -1
    private val popupContainerRect = RectF()
    private var showingPopup = false
    private var isActionGridPopup = false

    private val handler = Handler(Looper.getMainLooper())
    private val longPressRunnable = Runnable {
        val k = activeKey ?: return@Runnable
        when (k.key.type) {
            KeyType.ENTER -> {
                performHaptic()
                showEnterEditGridPopup(k)
            }
            KeyType.GLOBE -> {
                performHaptic()
                showGlobeMenuGridPopup(k)
            }
            KeyType.BACKSPACE -> {
                startBackspaceRepeat()
            }
            else -> {
                if (k.key.popupChars.isNotEmpty()) {
                    performHaptic()
                    showCharStripPopup(k)
                }
            }
        }
    }

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            if (activeKey?.key?.type == KeyType.BACKSPACE && !showingPopup) {
                listener?.onBackspace()
                handler.postDelayed(this, 55L)
            }
        }
    }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        applyThemePaints()
    }

    private fun loadDrawable(resId: Int): Drawable? =
        ContextCompat.getDrawable(context, resId)?.mutate()

    fun setKeyboardRows(newRows: List<List<KeySpec>>, lang: KeyboardLanguage, newMode: KeyboardMode) {
        rows = newRows
        language = lang
        mode = newMode
        dismissPopup()
        activeKey = null
        layoutKeys(width, height)
        requestLayout()
        invalidate()
    }

    private fun applyThemePaints() {
        bgPaint.color = theme.keyboardBg
        keyPaint.color = theme.keyBg
        specialKeyPaint.color = theme.specialKeyBg
        actionKeyPaint.color = theme.actionKeyBg
        pressedKeyPaint.color = theme.keyPressedBg
        shadowPaint.color = 0x26000000
        textPaint.color = theme.keyText
        actionTextPaint.color = theme.actionKeyText
        hintPaint.color = theme.hintText
        popupBgPaint.color = 0xF2202226.toInt()
        popupCellBgPaint.color = theme.keyBg
        popupSelectedBgPaint.color = theme.actionKeyBg
        popupSelectedBorderPaint.color = 0xFFFFFFFF.toInt()
        popupSelectedBorderPaint.strokeWidth = 2f * density
        popupBorderPaint.color = 0xFFDADCE0.toInt()
        popupBorderPaint.strokeWidth = 1.8f * density
        capsDotPaint.color = theme.capsLockDot

        // Tint monochrome vector drawables
        listOf(
            iconGlobe, iconEmoji, iconBackspace, iconShift, iconShiftFilled,
            iconCut, iconCopy, iconPaste, iconSelectAll, iconTheme, iconClipboard
        ).forEach { it?.setTint(theme.keyText) }
        iconEnter?.setTint(theme.actionKeyText)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val rowCount = rows.size.coerceAtLeast(4)
        val baseRowHeightDp = if (rowCount >= 5) 48f else 54f
        val scaledRowDp = baseRowHeightDp * (heightPercent / 100f)
        val totalHeightPx = ((scaledRowDp * rowCount + 14f) * density).toInt()
        setMeasuredDimension(w, totalHeightPx)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys(w, h)
    }

    private fun layoutKeys(totalW: Int, totalH: Int) {
        laidOutKeys.clear()
        if (totalW <= 0 || totalH <= 0 || rows.isEmpty()) return

        val padH = 4f * density
        val padTop = 6f * density
        val padBottom = 8f * density
        val gapX = 5f * density
        val gapY = 8f * density

        val availH = totalH - padTop - padBottom
        val rowCount = rows.size
        val rowH = (availH - gapY * (rowCount - 1)) / rowCount

        for (rIndex in rows.indices) {
            val row = rows[rIndex]
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
            val isIndentedRow = row.size == 9 && language == KeyboardLanguage.ENGLISH &&
                mode != KeyboardMode.SYMBOLS_1 && mode != KeyboardMode.SYMBOLS_2
            val sideInset = if (isIndentedRow) totalW * 0.045f else padH
            val rowWidth = totalW - sideInset * 2f - gapX * (row.size - 1)
            val top = padTop + rIndex * (rowH + gapY)
            var x = sideInset

            for (key in row) {
                val kw = rowWidth * (key.weight / totalWeight)
                laidOutKeys.add(KeyRect(key, RectF(x, top, x + kw, top + rowH)))
                x += kw + gapX
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val cornerR = 8f * density
        val pillR = 22f * density
        val keyTextSp = 20f * density
        val smallTextSp = 14f * density
        val hintTextSp = 10.5f * density
        val iconSize = (21f * density).toInt()

        for (i in 0 until laidOutKeys.size) {
            val kr = laidOutKeys[i]
            val key = kr.key
            val r = kr.rect
            val isPressed = activeKey === kr && !showingPopup

            val radius = when (key.type) {
                KeyType.ENTER, KeyType.SYMBOLS, KeyType.SHIFT, KeyType.BACKSPACE, KeyType.KURDISH_ALT ->
                    pillR.coerceAtMost(r.height() * 0.45f)
                else -> cornerR
            }

            // Subtle Gboard key drop shadow
            tempRect.set(r.left, r.top + 1.2f * density, r.right, r.bottom + 1.4f * density)
            canvas.drawRoundRect(tempRect, radius, radius, shadowPaint)

            val fillPaint = when {
                isPressed -> pressedKeyPaint
                key.type == KeyType.ENTER -> actionKeyPaint
                key.isActionStyle -> specialKeyPaint
                else -> keyPaint
            }
            canvas.drawRoundRect(r, radius, radius, fillPaint)

            // Draw crisp monochrome vector icon for icon keys, otherwise label text
            val icon = when (key.type) {
                KeyType.GLOBE -> iconGlobe
                KeyType.EMOJI -> iconEmoji
                KeyType.BACKSPACE -> iconBackspace
                KeyType.ENTER -> iconEnter
                KeyType.SHIFT -> if (mode == KeyboardMode.SHIFT || mode == KeyboardMode.CAPS_LOCK) iconShiftFilled else iconShift
                else -> null
            }

            if (icon != null && key.label.isEmpty()) {
                val half = iconSize / 2
                val cx = r.centerX().toInt()
                val cy = r.centerY().toInt()
                icon.setBounds(cx - half, cy - half, cx + half, cy + half)
                icon.draw(canvas)
            } else if (key.label.isNotEmpty()) {
                val useActionPaint = key.type == KeyType.ENTER
                val tp = if (useActionPaint) actionTextPaint else textPaint
                tp.textSize = when {
                    key.type == KeyType.SPACE -> smallTextSp
                    key.label.length >= 3 -> smallTextSp
                    key.label == "وو" -> 17.5f * density
                    else -> keyTextSp
                }
                val cx = r.centerX()
                val cy = r.centerY() - (tp.descent() + tp.ascent()) / 2f
                canvas.drawText(key.label, cx, cy, tp)
            }

            // Caps Lock green indicator dot (matching Screenshot 9)
            if (key.type == KeyType.SHIFT && mode == KeyboardMode.CAPS_LOCK) {
                canvas.drawCircle(r.right - 9f * density, r.top + 9f * density, 3.5f * density, capsDotPaint)
            }

            // Top-right superscript hint (1..0 or ١..٠)
            val hint = key.hint
            if (!hint.isNullOrEmpty() && key.type != KeyType.ZWNJ) {
                hintPaint.textSize = hintTextSp
                canvas.drawText(hint, r.right - 5f * density, r.top + 12f * density, hintPaint)
            }
        }

        // Draw floating key preview bubble when tapping a regular character key
        val pressed = activeKey
        if (pressed != null && !showingPopup && pressed.key.type == KeyType.CHAR) {
            val r = pressed.rect
            val bubbleW = (r.width() * 1.35f).coerceAtLeast(42f * density)
            val bubbleH = 52f * density
            val left = (r.centerX() - bubbleW / 2f).coerceIn(4f * density, width - bubbleW - 4f * density)
            val top = (r.top - bubbleH - 6f * density).coerceAtLeast(2f * density)
            tempRect.set(left, top, left + bubbleW, top + bubbleH)
            canvas.drawRoundRect(tempRect, 12f * density, 12f * density, popupBgPaint)
            canvas.drawRoundRect(tempRect, 12f * density, 12f * density, popupBorderPaint)
            textPaint.textSize = 26f * density
            val cy = tempRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(pressed.key.label, tempRect.centerX(), cy, textPaint)
        }

        // Draw hold-and-slide floating popup (1D char strip OR 2D Enter/Globe action grid)
        if (showingPopup && popupCells.isNotEmpty()) {
            canvas.drawRoundRect(popupContainerRect, 12f * density, 12f * density, popupBgPaint)
            canvas.drawRoundRect(popupContainerRect, 12f * density, 12f * density, popupBorderPaint)

            val smallIcon = (18f * density).toInt()
            for (i in popupCells.indices) {
                val cell = popupCells[i]
                val cr = cell.rect
                val selected = i == popupSelectedIndex
                canvas.drawRoundRect(cr, 8f * density, 8f * density, if (selected) popupSelectedBgPaint else popupCellBgPaint)
                if (selected) {
                    canvas.drawRoundRect(cr, 8f * density, 8f * density, popupSelectedBorderPaint)
                }

                if (cell.icon != null && cell.label.isNotEmpty()) {
                    // Icon + text side by side (like Screenshot 5 Cut / Select / Paste / Copy)
                    textPaint.textSize = 14.5f * density
                    val textW = textPaint.measureText(cell.label)
                    val gap = 6f * density
                    val totalW = smallIcon + gap + textW
                    val startX = cr.centerX() - totalW / 2f
                    val iconTop = (cr.centerY() - smallIcon / 2f).toInt()
                    cell.icon.setBounds(
                        startX.toInt(),
                        iconTop,
                        (startX + smallIcon).toInt(),
                        iconTop + smallIcon
                    )
                    cell.icon.draw(canvas)
                    val textCenterX = startX + smallIcon + gap + textW / 2f
                    val cy = cr.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                    canvas.drawText(cell.label, textCenterX, cy, textPaint)
                } else if (cell.icon != null) {
                    val half = (20f * density / 2f).toInt()
                    val cx = cr.centerX().toInt()
                    val cy = cr.centerY().toInt()
                    cell.icon.setBounds(cx - half, cy - half, cx + half, cy + half)
                    cell.icon.draw(canvas)
                } else {
                    textPaint.textSize = if (isActionGridPopup) 15f * density else 20f * density
                    val cy = cr.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                    canvas.drawText(cell.label, cr.centerX(), cy, textPaint)
                }
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        lastTouchX = x
        lastTouchY = y

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                downTime = System.currentTimeMillis()
                spaceGlideAccumulatorPx = 0f
                isSpaceGliding = false
                dismissPopup()

                activeKey = findKeyAt(x, y)
                if (activeKey != null) {
                    performHaptic()
                    handler.removeCallbacks(longPressRunnable)
                    // Snappy 260ms hold-to-popup like Advanced Kurdish Keyboard
                    handler.postDelayed(longPressRunnable, 260L)
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (showingPopup) {
                    val prev = popupSelectedIndex
                    updatePopupSelection(x, y)
                    if (popupSelectedIndex != prev) {
                        performHaptic()
                        invalidate()
                    }
                    return true
                }

                val k = activeKey ?: return true
                val dx = x - downX
                val dy = y - downY

                if (abs(dx) > 16f * density || abs(dy) > 16f * density) {
                    handler.removeCallbacks(longPressRunnable)
                }

                // Smooth Gboard spacebar cursor glide
                if (k.key.type == KeyType.SPACE && spacebarGestureMode == SpacebarGestureMode.CURSOR_GLIDE) {
                    val stepPx = 16f * density
                    if (abs(dx) > 18f * density && abs(dx) > abs(dy) * 1.2f) {
                        isSpaceGliding = true
                        val deltaFromLast = dx - spaceGlideAccumulatorPx
                        val steps = (deltaFromLast / stepPx).toInt()
                        if (steps != 0) {
                            spaceGlideAccumulatorPx += steps * stepPx
                            listener?.onCursorMove(steps)
                        }
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(backspaceRepeatRunnable)

                if (showingPopup) {
                    val chosen = popupCells.getOrNull(popupSelectedIndex)
                    dismissPopup()
                    activeKey = null
                    invalidate()
                    chosen?.action?.invoke()
                    return true
                }

                val k = activeKey
                activeKey = null
                invalidate()
                if (k == null) return true

                if (isSpaceGliding) {
                    isSpaceGliding = false
                    return true
                }

                val dxDp = (x - downX) / density
                val dyDp = (y - downY) / density
                val duration = System.currentTimeMillis() - downTime
                val zone = when (k.key.type) {
                    KeyType.SPACE -> NativeEngine.ZONE_SPACEBAR
                    KeyType.BACKSPACE -> NativeEngine.ZONE_BACKSPACE
                    KeyType.GLOBE -> NativeEngine.ZONE_GLOBE
                    else -> NativeEngine.ZONE_ALPHA
                }

                val action = NativeEngine.classifyGesture(dxDp, dyDp, duration, zone)
                if (handleGestureAction(action, k.key)) {
                    return true
                }

                dispatchKeyTap(k.key)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(backspaceRepeatRunnable)
                dismissPopup()
                activeKey = null
                isSpaceGliding = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleGestureAction(action: Int, key: KeySpec): Boolean {
        return when (action) {
            NativeEngine.ACTION_SPACE_SWIPE_LEFT, NativeEngine.ACTION_SPACE_SWIPE_RIGHT -> {
                if (spacebarGestureMode == SpacebarGestureMode.SWITCH_LANGUAGE) {
                    listener?.onLanguageSwitch()
                    true
                } else {
                    false
                }
            }
            NativeEngine.ACTION_BACKSPACE_DELETE_WORD -> {
                if (backspaceSwipeDeleteWord) {
                    listener?.onDeleteWord()
                    true
                } else {
                    false
                }
            }
            NativeEngine.ACTION_KEY_SWIPE_UP_SECONDARY -> {
                val sec = key.secondaryOutput ?: key.popupChars.firstOrNull()
                if (swipeUpSecondary && !sec.isNullOrEmpty()) {
                    listener?.onKeyOutput(sec)
                    true
                } else {
                    false
                }
            }
            NativeEngine.ACTION_KEYBOARD_SWIPE_DOWN_HIDE -> {
                if (swipeDownHide) {
                    listener?.onHideKeyboard()
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    private fun dispatchKeyTap(key: KeySpec) {
        when (key.type) {
            KeyType.CHAR -> listener?.onKeyOutput(key.output)
            KeyType.SPACE -> listener?.onKeyOutput(" ")
            KeyType.ZWNJ -> listener?.onKeyOutput("\u200C")
            KeyType.BACKSPACE -> listener?.onBackspace()
            KeyType.ENTER -> listener?.onEnter()
            KeyType.SYMBOLS -> listener?.onSymbolsToggle()
            KeyType.GLOBE -> listener?.onGlobeTap()
            KeyType.EMOJI -> listener?.onEmojiTap()
            KeyType.KURDISH_ALT -> listener?.onKurdishAltTap()
            KeyType.SHIFT -> {
                val now = System.currentTimeMillis()
                if (now - lastShiftTapTime < 320L) {
                    lastShiftTapTime = 0L
                    listener?.onShiftDoubleTap()
                } else {
                    lastShiftTapTime = now
                    listener?.onShiftTap()
                }
            }
        }
    }

    private fun startBackspaceRepeat() {
        handler.removeCallbacks(backspaceRepeatRunnable)
        handler.post(backspaceRepeatRunnable)
    }

    /**
     * Hold-and-slide character popup strip for any key (matching Screenshots 3 & 11).
     */
    private fun showCharStripPopup(kr: KeyRect) {
        val chars = kr.key.popupChars
        if (chars.isEmpty()) return
        popupCells.clear()
        isActionGridPopup = false

        val pad = 6f * density
        val gap = 4f * density
        val maxAvailW = (width - 12f * density).coerceAtLeast(120f * density)
        val itemW = (44f * density).coerceAtMost((maxAvailW - pad * 2f - gap * (chars.size - 1)) / chars.size)
        val itemH = 46f * density
        val totalW = itemW * chars.size + gap * (chars.size - 1) + pad * 2f
        val left = (kr.rect.centerX() - totalW / 2f).coerceIn(6f * density, (width - totalW - 6f * density).coerceAtLeast(6f * density))
        val top = (kr.rect.top - itemH - 12f * density).coerceAtLeast(4f * density)

        popupContainerRect.set(left, top, left + totalW, top + itemH + pad * 2f)
        for (i in chars.indices) {
            val ch = chars[i]
            val l = left + pad + i * (itemW + gap)
            popupCells.add(
                PopupCell(
                    label = ch,
                    rect = RectF(l, top + pad, l + itemW, top + pad + itemH),
                    action = { listener?.onKeyOutput(ch) }
                )
            )
        }
        showingPopup = true
        updatePopupSelection(lastTouchX, lastTouchY)
        invalidate()
    }

    /**
     * Hold-and-slide 2x2 Cut / Select / Paste / Copy grid anchored over ENTER (matching Screenshot 5!).
     */
    private fun showEnterEditGridPopup(kr: KeyRect) {
        popupCells.clear()
        isActionGridPopup = true

        val pad = 8f * density
        val gap = 8f * density
        val cellW = ((width * 0.40f).coerceIn(120f * density, 168f * density))
        val cellH = 48f * density
        val totalW = cellW * 2f + gap + pad * 2f
        val totalH = cellH * 2f + gap + pad * 2f

        val right = (width - 8f * density)
        val left = (right - totalW).coerceAtLeast(6f * density)
        val bottom = (kr.rect.top - 8f * density).coerceAtLeast(totalH + 4f * density)
        val top = (bottom - totalH).coerceAtLeast(4f * density)

        popupContainerRect.set(left, top, left + totalW, top + totalH)

        val entries = listOf(
            Triple("Cut", iconCut) { listener?.onCut(); Unit },
            Triple("Select", iconSelectAll) { listener?.onSelectAll(); Unit },
            Triple("Paste", iconPaste) { listener?.onPaste(); Unit },
            Triple("Copy", iconCopy) { listener?.onCopy(); Unit }
        )

        entries.forEachIndexed { idx, (label, icon, act) ->
            val col = idx % 2
            val row = idx / 2
            val l = left + pad + col * (cellW + gap)
            val t = top + pad + row * (cellH + gap)
            popupCells.add(
                PopupCell(
                    label = label,
                    icon = icon,
                    rect = RectF(l, t, l + cellW, t + cellH),
                    action = act
                )
            )
        }

        showingPopup = true
        // Default to Copy (bottom-right, closest to Enter, just like Screenshot 5!)
        popupSelectedIndex = 3
        invalidate()
    }

    /**
     * Hold-and-slide 2x3 Language & Mode grid anchored over GLOBE (matching Screenshot 8!).
     */
    private fun showGlobeMenuGridPopup(kr: KeyRect) {
        popupCells.clear()
        isActionGridPopup = true

        val pad = 8f * density
        val gap = 6f * density
        val cellW = ((width * 0.27f).coerceIn(82f * density, 114f * density))
        val cellH = 44f * density
        val totalW = cellW * 3f + gap * 2f + pad * 2f
        val totalH = cellH * 2f + gap + pad * 2f

        val left = 8f * density
        val bottom = (kr.rect.top - 8f * density).coerceAtLeast(totalH + 4f * density)
        val top = (bottom - totalH).coerceAtLeast(4f * density)

        popupContainerRect.set(left, top, left + totalW, top + totalH)

        val entries = listOf(
            Triple("SYM", null) { listener?.onSymbolsToggle(); Unit },
            Triple("", iconTheme) { listener?.onCycleTheme(); Unit },
            Triple("", iconEmoji) { listener?.onEmojiTap(); Unit },
            Triple("کوردی", null) { listener?.onSwitchLanguage(KeyboardLanguage.KURDISH_SORANI); Unit },
            Triple("ENG", null) { listener?.onSwitchLanguage(KeyboardLanguage.ENGLISH); Unit },
            Triple("", iconClipboard) { listener?.onOpenClipboard(); Unit }
        )

        entries.forEachIndexed { idx, (label, icon, act) ->
            val col = idx % 3
            val row = idx / 3
            val l = left + pad + col * (cellW + gap)
            val t = top + pad + row * (cellH + gap)
            popupCells.add(
                PopupCell(
                    label = label,
                    icon = icon,
                    rect = RectF(l, t, l + cellW, t + cellH),
                    action = act
                )
            )
        }

        showingPopup = true
        // Default to the other language so a quick hold-and-release switches smoothly
        popupSelectedIndex = if (language == KeyboardLanguage.ENGLISH) 3 else 4
        invalidate()
    }

    /**
     * Tracks finger smoothly in 2D across any popup cell (nearest cell wins so it always feels responsive).
     */
    private fun updatePopupSelection(x: Float, y: Float) {
        if (popupCells.isEmpty()) return
        for (i in popupCells.indices) {
            if (popupCells[i].rect.contains(x, y)) {
                popupSelectedIndex = i
                return
            }
        }
        // Find nearest cell center so sliding slightly above/below the popup still tracks your hand smoothly
        var bestIdx = popupSelectedIndex.coerceIn(0, popupCells.size - 1)
        var bestDist = Float.MAX_VALUE
        for (i in popupCells.indices) {
            val r = popupCells[i].rect
            val dx = x - r.centerX()
            val dy = if (isActionGridPopup) (y - r.centerY()) else 0f
            val d = dx * dx + dy * dy
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        popupSelectedIndex = bestIdx
    }

    private fun dismissPopup() {
        showingPopup = false
        isActionGridPopup = false
        popupCells.clear()
        popupSelectedIndex = -1
    }

    private fun findKeyAt(x: Float, y: Float): KeyRect? {
        for (i in 0 until laidOutKeys.size) {
            if (laidOutKeys[i].rect.contains(x, y)) return laidOutKeys[i]
        }
        var nearest: KeyRect? = null
        var bestDist = Float.MAX_VALUE
        for (i in 0 until laidOutKeys.size) {
            val r = laidOutKeys[i].rect
            val dx = x - r.centerX()
            val dy = y - r.centerY()
            val d = dx * dx + dy * dy
            if (d < bestDist) {
                bestDist = d
                nearest = laidOutKeys[i]
            }
        }
        return nearest
    }

    private fun performHaptic() {
        if (hapticEnabled) {
            performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            )
        }
    }
}

package com.quackboard.ime.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.quackboard.ime.NativeEngine
import com.quackboard.ime.model.KeySpec
import com.quackboard.ime.model.KeyType
import com.quackboard.ime.model.KeyboardLanguage
import com.quackboard.ime.model.KeyboardMode
import com.quackboard.ime.model.KeyboardTheme
import com.quackboard.ime.model.SpacebarGestureMode
import kotlin.math.abs

/**
 * Ultra-smooth, zero-allocation custom Canvas keyboard view styled after Gboard Material You
 * with full Advanced Kurdish Keyboard gesture support powered by Rust NativeEngine.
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
        fun onGlobeLongPress()
        fun onEmojiTap()
        fun onCursorMove(delta: Int)
        fun onQuickEditMenu()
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

    private var rows: List<List<KeySpec>> = emptyList()
    private val laidOutKeys = ArrayList<KeyRect>(56)

    // Pre-allocated paints (zero per-frame allocations)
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
    private val popupHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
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
    private var downTime = 0L
    private var lastShiftTapTime = 0L
    private var spaceGlideAccumulatorPx = 0f
    private var isSpaceGliding = false

    // Popup overlay state (long-press alternatives)
    private var popupItems: List<String> = emptyList()
    private var popupSelectedIndex: Int = 0
    private val popupRects = ArrayList<RectF>(10)
    private val popupContainerRect = RectF()
    private var showingPopup = false

    private val handler = Handler(Looper.getMainLooper())
    private val longPressRunnable = Runnable {
        val k = activeKey ?: return@Runnable
        when (k.key.type) {
            KeyType.GLOBE -> {
                performHaptic()
                listener?.onGlobeLongPress()
                activeKey = null
                invalidate()
            }
            KeyType.BACKSPACE -> {
                startBackspaceRepeat()
            }
            else -> {
                if (k.key.popupChars.isNotEmpty()) {
                    performHaptic()
                    showPopupForKey(k)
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
        popupBgPaint.color = theme.specialKeyBg
        popupHighlightPaint.color = theme.accentColor
        popupBorderPaint.color = theme.dividerColor
        popupBorderPaint.strokeWidth = 1.5f * density
        capsDotPaint.color = theme.capsLockDot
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
            // Center 9-key QWERTY middle row slightly like Gboard
            val isIndentedRow = row.size == 9 && language == KeyboardLanguage.ENGLISH && mode != KeyboardMode.SYMBOLS_1 && mode != KeyboardMode.SYMBOLS_2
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

        for (i in 0 until laidOutKeys.size) {
            val kr = laidOutKeys[i]
            val key = kr.key
            val r = kr.rect
            val isPressed = activeKey === kr && !showingPopup

            val radius = when (key.type) {
                KeyType.ENTER, KeyType.SYMBOLS, KeyType.SHIFT, KeyType.BACKSPACE, KeyType.KURDISH_ALT -> pillR.coerceAtMost(r.height() * 0.45f)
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

            // Draw label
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

        // Draw floating key preview bubble when pressing a regular character key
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

        // Draw long-press alternative character popup strip
        if (showingPopup && popupItems.isNotEmpty()) {
            canvas.drawRoundRect(popupContainerRect, 12f * density, 12f * density, popupBgPaint)
            canvas.drawRoundRect(popupContainerRect, 12f * density, 12f * density, popupBorderPaint)

            textPaint.textSize = 20f * density
            for (i in popupItems.indices) {
                val pr = popupRects[i]
                if (i == popupSelectedIndex) {
                    canvas.drawRoundRect(pr, 8f * density, 8f * density, popupHighlightPaint)
                }
                val cy = pr.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(popupItems[i], pr.centerX(), cy, textPaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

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
                    handler.postDelayed(longPressRunnable, 340L)
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (showingPopup) {
                    updatePopupSelection(x)
                    invalidate()
                    return true
                }

                val k = activeKey ?: return true
                val dx = x - downX
                val dy = y - downY

                if (abs(dx) > 14f * density || abs(dy) > 14f * density) {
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
                    val chosen = popupItems.getOrNull(popupSelectedIndex)
                    dismissPopup()
                    activeKey = null
                    invalidate()
                    if (!chosen.isNullOrEmpty()) {
                        listener?.onKeyOutput(chosen)
                    }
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
            NativeEngine.ACTION_SPACE_SWIPE_UP_EDIT_MENU -> {
                listener?.onQuickEditMenu()
                true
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
            NativeEngine.ACTION_GLOBE_SWIPE_UP_MENU -> {
                listener?.onGlobeLongPress()
                true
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

    private fun showPopupForKey(kr: KeyRect) {
        val chars = kr.key.popupChars
        if (chars.isEmpty()) return
        popupItems = chars
        popupRects.clear()
        val itemW = 42f * density
        val itemH = 44f * density
        val pad = 5f * density
        val totalW = itemW * chars.size + pad * 2f
        val left = (kr.rect.centerX() - totalW / 2f).coerceIn(4f * density, (width - totalW - 4f * density).coerceAtLeast(4f * density))
        val top = (kr.rect.top - itemH - 12f * density).coerceAtLeast(4f * density)

        popupContainerRect.set(left, top, left + totalW, top + itemH + pad * 2f)
        for (i in chars.indices) {
            val l = left + pad + i * itemW
            popupRects.add(RectF(l, top + pad, l + itemW, top + pad + itemH))
        }
        popupSelectedIndex = 0
        showingPopup = true
        invalidate()
    }

    private fun updatePopupSelection(x: Float) {
        for (i in popupRects.indices) {
            if (x >= popupRects[i].left && x <= popupRects[i].right) {
                popupSelectedIndex = i
                return
            }
        }
        popupSelectedIndex = if (x < popupContainerRect.left) 0 else (popupItems.size - 1).coerceAtLeast(0)
    }

    private fun dismissPopup() {
        showingPopup = false
        popupItems = emptyList()
        popupRects.clear()
    }

    private fun findKeyAt(x: Float, y: Float): KeyRect? {
        for (i in 0 until laidOutKeys.size) {
            if (laidOutKeys[i].rect.contains(x, y)) return laidOutKeys[i]
        }
        // Fallback: nearest key center for forgiving touch edges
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

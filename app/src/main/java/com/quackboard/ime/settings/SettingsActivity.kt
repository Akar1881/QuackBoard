package com.quackboard.ime.settings

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.quackboard.ime.NativeEngine
import com.quackboard.ime.clipboard.ClipboardRepository
import com.quackboard.ime.model.ClipboardResetPolicy
import com.quackboard.ime.model.KeyboardTheme
import com.quackboard.ime.model.SpacebarGestureMode

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var clipboardRepo: ClipboardRepository
    private val density get() = resources.displayMetrics.density

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        clipboardRepo = ClipboardRepository(this)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#121316"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(36))
        }

        // Title & Rust Engine status
        root.addView(TextView(this).apply {
            text = "🦆 QuackBoard"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        })
        root.addView(TextView(this).apply {
            val rustStatus = if (NativeEngine.isRustLoaded()) "Rust Core: Active ⚡" else "Rust Core: Fallback"
            text = "Gboard Style • Advanced Kurdish Sorani & English • $rustStatus"
            setTextColor(Color.parseColor("#9AA0A6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(4), 0, dp(16))
        })

        // Setup Card
        root.addView(makeSectionCard("Quick Setup") { card ->
            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            btnRow.addView(makeActionButton("1. Enable Keyboard") {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(8) }
            })
            btnRow.addView(makeActionButton("2. Select QuackBoard") {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f)
            })
            card.addView(btnRow)

            card.addView(EditText(this).apply {
                hint = "Tap here to test QuackBoard (کوردی / English)..."
                setTextColor(Color.WHITE)
                setHintTextColor(Color.parseColor("#80868B"))
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#24262B"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
            })
        })

        // Autofill & Suggestions Card
        root.addView(makeSectionCard("Suggestions & Autofill") { card ->
            card.addView(makeToggleRow("Enable Autofill & Auto-suggest", prefs.autofillEnabled) {
                prefs.autofillEnabled = it
            })
            card.addView(makeToggleRow("Show Tab Suggestions Strip", prefs.suggestionsEnabled) {
                prefs.suggestionsEnabled = it
            })
            card.addView(makeToggleRow("Auto-capitalize English sentences", prefs.autoCapitalize) {
                prefs.autoCapitalize = it
            })
        })

        // Clipboard Retention Card
        root.addView(makeSectionCard("Clipboard Auto-Reset Rule") { card ->
            card.addView(makeToggleRow("Save copied text to Clipboard", prefs.clipboardEnabled) {
                prefs.clipboardEnabled = it
            })

            val rg = RadioGroup(this).apply {
                orientation = RadioGroup.VERTICAL
                setPadding(0, dp(6), 0, dp(8))
            }
            val current = prefs.clipboardResetPolicy
            for (policy in ClipboardResetPolicy.entries) {
                val rb = RadioButton(this).apply {
                    id = 1000 + policy.id
                    text = policy.label
                    setTextColor(Color.parseColor("#E8EAED"))
                    isChecked = policy == current
                }
                rg.addView(rb)
            }
            rg.setOnCheckedChangeListener { _, checkedId ->
                val chosen = ClipboardResetPolicy.fromId(checkedId - 1000)
                prefs.clipboardResetPolicy = chosen
            }
            card.addView(rg)

            card.addView(makeActionButton("Reset Clipboard Now") {
                clipboardRepo.resetAllManual()
                Toast.makeText(this, "Clipboard cleared", Toast.LENGTH_SHORT).show()
            })
        })

        // Gestures Card
        root.addView(makeSectionCard("Gestures (Kurdish KB + Gboard)") { card ->
            val spaceGroup = RadioGroup(this).apply {
                orientation = RadioGroup.VERTICAL
                setPadding(0, dp(2), 0, dp(8))
            }
            val curSpace = prefs.spacebarGestureMode
            for (mode in SpacebarGestureMode.entries) {
                spaceGroup.addView(RadioButton(this).apply {
                    id = 2000 + mode.id
                    text = "Spacebar swipe: ${mode.label}"
                    setTextColor(Color.parseColor("#E8EAED"))
                    isChecked = mode == curSpace
                })
            }
            spaceGroup.setOnCheckedChangeListener { _, checkedId ->
                prefs.spacebarGestureMode = SpacebarGestureMode.fromId(checkedId - 2000)
            }
            card.addView(spaceGroup)

            card.addView(makeToggleRow("Swipe up on key for secondary/number", prefs.swipeUpSecondary) {
                prefs.swipeUpSecondary = it
            })
            card.addView(makeToggleRow("Swipe left on Backspace to delete word", prefs.backspaceSwipeDeleteWord) {
                prefs.backspaceSwipeDeleteWord = it
            })
            card.addView(makeToggleRow("Swipe down across keyboard to hide", prefs.swipeDownHide) {
                prefs.swipeDownHide = it
            })
        })

        // Appearance & Layout Card
        root.addView(makeSectionCard("Theme & Layout") { card ->
            val themeGroup = RadioGroup(this).apply {
                orientation = RadioGroup.VERTICAL
                setPadding(0, dp(2), 0, dp(8))
            }
            val curTheme = prefs.themeId
            KeyboardTheme.ALL.forEachIndexed { idx, t ->
                themeGroup.addView(RadioButton(this).apply {
                    id = 3000 + idx
                    text = t.name
                    setTextColor(Color.parseColor("#E8EAED"))
                    isChecked = t.id == curTheme
                })
            }
            themeGroup.setOnCheckedChangeListener { _, checkedId ->
                val idx = checkedId - 3000
                if (idx in KeyboardTheme.ALL.indices) {
                    prefs.themeId = KeyboardTheme.ALL[idx].id
                }
            }
            card.addView(themeGroup)

            card.addView(makeToggleRow("Dedicated Number Row", prefs.showNumberRow) {
                prefs.showNumberRow = it
            })
            card.addView(makeToggleRow("Haptic Vibration on Keypress", prefs.hapticFeedback) {
                prefs.hapticFeedback = it
            })

            val heightLabel = TextView(this).apply {
                text = "Keyboard Height: ${prefs.keyboardHeightPercent}%"
                setTextColor(Color.parseColor("#E8EAED"))
                setPadding(0, dp(8), 0, dp(4))
            }
            val seek = SeekBar(this).apply {
                max = 45 // 80..125
                progress = prefs.keyboardHeightPercent - 80
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        val pct = 80 + p
                        prefs.keyboardHeightPercent = pct
                        heightLabel.text = "Keyboard Height: $pct%"
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            card.addView(heightLabel)
            card.addView(seek)
        })

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun makeSectionCard(title: String, builder: (LinearLayout) -> Unit): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#1B1D22"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        card.addView(TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#8AB4F8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(0, 0, 0, dp(8))
        })
        builder(card)
        return card
    }

    private fun makeToggleRow(label: String, initial: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
            addView(TextView(this@SettingsActivity).apply {
                text = label
                setTextColor(Color.parseColor("#E8EAED"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(Switch(this@SettingsActivity).apply {
                isChecked = initial
                setOnCheckedChangeListener { _, checked -> onChange(checked) }
            })
        }
    }

    private fun makeActionButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor("#0B1F3A"))
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#8AB4F8"))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun dp(v: Int): Int = (v * density).toInt()
}

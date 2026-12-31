package com.quackboard.ime.settings

import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import com.quackboard.ime.NativeEngine
import com.quackboard.ime.R
import com.quackboard.ime.clipboard.ClipboardRepository
import com.quackboard.ime.model.ClipboardResetPolicy
import com.quackboard.ime.model.KeyboardTheme
import com.quackboard.ime.model.SpacebarGestureMode
import com.quackboard.ime.update.GitHubUpdater
import com.quackboard.ime.update.UpdateCheckResult
import com.quackboard.ime.update.UpdateInfo

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var clipboardRepo: ClipboardRepository
    private val density get() = resources.displayMetrics.density

    private var isSyncingUi = false

    // Live-synced UI controls
    private lateinit var setupStatusText: TextView
    private lateinit var setupStatusIcon: ImageView
    private lateinit var swAutofill: SwitchMaterial
    private lateinit var swEmojiAutoCorrect: SwitchMaterial
    private lateinit var swSuggestions: SwitchMaterial
    private lateinit var swEmojiRecents: SwitchMaterial
    private lateinit var swClipboard: SwitchMaterial
    private lateinit var swSwipeUp: SwitchMaterial
    private lateinit var swBackspaceWord: SwitchMaterial
    private lateinit var swSwipeDown: SwitchMaterial
    private lateinit var swCapsEnterNewLine: SwitchMaterial
    private lateinit var swNumberRow: SwitchMaterial
    private lateinit var swOneHanded: SwitchMaterial
    private lateinit var swHaptic: SwitchMaterial
    private lateinit var heightBadge: TextView
    private lateinit var heightSeek: SeekBar
    private lateinit var clipResetBtn: TextView

    // Updates UI
    private lateinit var updateStatusText: TextView
    private lateinit var updateActionBtn: TextView
    private lateinit var updateProgressBar: ProgressBar
    private lateinit var swAutoCheckUpdates: SwitchMaterial
    private lateinit var swAutoDownloadUpdates: SwitchMaterial
    private lateinit var chipChannelStable: TextView
    private lateinit var chipChannelBeta: TextView
    private var pendingUpdate: UpdateInfo? = null
    private var isDownloadingUpdate = false

    private val policyChips = LinkedHashMap<ClipboardResetPolicy, TextView>()
    private val spaceChips = LinkedHashMap<SpacebarGestureMode, TextView>()
    private val themeCards = LinkedHashMap<String, LinearLayout>()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        runOnUiThread { syncUiFromPrefs() }
    }

    // Palette (Material 3 Dark Surface)
    private val bgPage = Color.parseColor("#0F1115")
    private val bgCard = Color.parseColor("#181B22")
    private val bgCardElevated = Color.parseColor("#21252E")
    private val dividerCol = Color.parseColor("#272B35")
    private val textPrimary = Color.parseColor("#F1F3F6")
    private val textSecondary = Color.parseColor("#9AA0AB")
    private val accent = Color.parseColor("#8AB4F8")
    private val accentDark = Color.parseColor("#0B1F3A")
    private val accentSurface = Color.parseColor("#22324A")
    private val green = Color.parseColor("#81C995")
    private val greenSurface = Color.parseColor("#193024")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        clipboardRepo = ClipboardRepository(this)
        prefs.registerListener(prefListener)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bgPage)
            isVerticalScrollBarEnabled = false
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(40))
        }

        // 1. Hero Header
        root.addView(buildHeroHeader())

        // 2. Setup & Live Test Playground
        root.addView(buildSetupAndTestCard())

        // 3. Appearance & Visual Theme Picker
        root.addView(buildAppearanceCard())

        // 4. Suggestions & Autofill
        root.addView(buildSuggestionsCard())

        // 5. Clipboard Retention
        root.addView(buildClipboardCard())

        // 6. Gestures
        root.addView(buildGesturesCard())

        // 7. GitHub Updates & Auto-Update
        root.addView(buildUpdatesCard())

        scroll.addView(root)
        setContentView(scroll)

        // Android 15 edge-to-edge fix: keep Settings header below status bar & content above nav bar
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(dp(16) + bars.left, dp(16) + bars.top, dp(16) + bars.right, dp(36) + bars.bottom)
            insets
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        syncUiFromPrefs()

        if (prefs.autoCheckUpdates) {
            runUpdateCheck(silent = true)
        }
    }

    override fun onResume() {
        super.onResume()
        syncUiFromPrefs()
        updateSetupStatus()
    }

    override fun onDestroy() {
        prefs.unregisterListener(prefListener)
        super.onDestroy()
    }

    private fun buildHeroHeader(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(18))

            // App vector badge
            val iconBox = LinearLayout(this@SettingsActivity).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                    marginEnd = dp(14)
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(accentSurface)
                }
                addView(ImageView(this@SettingsActivity).apply {
                    setImageResource(R.drawable.ic_launcher_foreground)
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                })
            }

            val titles = LinearLayout(this@SettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

                addView(TextView(this@SettingsActivity).apply {
                    text = "QuackBoard"
                    setTextColor(textPrimary)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                })
                addView(TextView(this@SettingsActivity).apply {
                    text = "Kurdish Sorani & English"
                    setTextColor(textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                })
            }

            // Rust core status pill
            val rustActive = NativeEngine.isRustLoaded()
            val badge = LinearLayout(this@SettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(6), dp(12), dp(6))
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(if (rustActive) greenSurface else bgCardElevated)
                }
                addView(ImageView(this@SettingsActivity).apply {
                    setImageDrawable(tintedDrawable(R.drawable.ic_check, if (rustActive) green else textSecondary))
                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(5) }
                })
                addView(TextView(this@SettingsActivity).apply {
                    text = if (rustActive) "Rust Core" else "Fallback"
                    setTextColor(if (rustActive) green else textSecondary)
                    typeface = Typeface.DEFAULT_BOLD
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                })
            }

            addView(iconBox)
            addView(titles)
            addView(badge)
        }
    }

    private fun buildSetupAndTestCard(): LinearLayout {
        return makeCard(R.drawable.ic_settings, "Setup & Live Test") { card ->
            // Status row
            val statusRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(bgCardElevated)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            }
            setupStatusIcon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(10) }
            }
            setupStatusText = TextView(this).apply {
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            statusRow.addView(setupStatusIcon)
            statusRow.addView(setupStatusText)
            card.addView(statusRow)

            // Action buttons
            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            }
            btnRow.addView(makePillButton("1. Enable", filled = true) {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(8) }
            })
            btnRow.addView(makePillButton("2. Select", filled = false) {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f)
            })
            card.addView(btnRow)

            // Test typing field with clear button
            val testBox = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(4), dp(8), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(bgPage)
                    setStroke(dp(1), dividerCol)
                }
            }
            val edit = EditText(this).apply {
                hint = "Test typing here (کوردی / English)..."
                setTextColor(textPrimary)
                setHintTextColor(textSecondary)
                background = null
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                setPadding(0, dp(10), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val clearTest = ImageView(this).apply {
                setImageDrawable(tintedDrawable(R.drawable.ic_close, textSecondary))
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(6), dp(6), dp(6), dp(6))
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                setOnClickListener { edit.setText("") }
            }
            testBox.addView(edit)
            testBox.addView(clearTest)
            card.addView(testBox)
        }
    }

    private fun buildAppearanceCard(): LinearLayout {
        return makeCard(R.drawable.ic_theme, "Theme & Layout") { card ->
            // Visual 4-theme swatch grid (2x2)
            val themes = KeyboardTheme.ALL
            var i = 0
            while (i < themes.size) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) }
                }
                row.addView(makeThemeSwatch(themes[i]))
                row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8), 1) })
                if (i + 1 < themes.size) {
                    row.addView(makeThemeSwatch(themes[i + 1]))
                }
                card.addView(row)
                i += 2
            }

            card.addView(makeDivider())
            swNumberRow = addSwitchRow(card, "Dedicated Number Row", "Shows 1–0 / ١–٠ row above letters and removes number popups from top row") {
                prefs.showNumberRow = it
            }
            card.addView(makeDivider())
            swOneHanded = addSwitchRow(card, "One-Handed Mode", "Compact keyboard docked to one side") {
                prefs.oneHandedMode = it
            }
            card.addView(makeDivider())
            swHaptic = addSwitchRow(card, "Haptic Feedback", "Crisp vibration on keypress and popups") {
                prefs.hapticFeedback = it
            }
            card.addView(makeDivider())

            // Height slider row
            val heightHeader = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(6))
            }
            heightHeader.addView(TextView(this).apply {
                text = "Keyboard Height"
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            heightBadge = TextView(this).apply {
                setTextColor(accent)
                typeface = Typeface.DEFAULT_BOLD
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(accentSurface)
                }
            }
            heightHeader.addView(heightBadge)
            card.addView(heightHeader)

            heightSeek = SeekBar(this).apply {
                max = 45 // 80..125
                progressTintList = ColorStateList.valueOf(accent)
                thumbTintList = ColorStateList.valueOf(accent)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        val pct = 80 + p
                        heightBadge.text = "$pct%"
                        if (fromUser && !isSyncingUi) {
                            prefs.keyboardHeightPercent = pct
                        }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            card.addView(heightSeek)
        }
    }

    private fun buildSuggestionsCard(): LinearLayout {
        return makeCard(R.drawable.ic_autofill, "Suggestions, Auto-Correct & Emojis") { card ->
            swSuggestions = addSwitchRow(card, "Tab Suggestions Strip (4 Slots)", "Shows the 3 closest context-aware words plus a tone-matched emoji") {
                prefs.suggestionsEnabled = it
            }
            card.addView(makeDivider())
            swAutofill = addSwitchRow(card, "Auto-Correct on Space", "Fixes contractions & fat-finger typos (e.g. im → I'm, ypu → you)") {
                prefs.autofillEnabled = it
            }
            card.addView(makeDivider())
            swEmojiAutoCorrect = addSwitchRow(card, "Include Emojis in Auto-Correct", "Off: emojis appear only in suggestion tabs • On: appends tone emoji on Space") {
                prefs.emojiInAutoCorrect = it
            }
            card.addView(makeDivider())
            swEmojiRecents = addSwitchRow(card, "Open Recents First in Emojis", "Off: always opens Smileys tab first • On: opens Recents tab") {
                prefs.emojiOpenRecentsFirst = it
            }
        }
    }

    private fun buildClipboardCard(): LinearLayout {
        return makeCard(R.drawable.ic_clipboard, "Clipboard & Retention") { card ->
            swClipboard = addSwitchRow(card, "Save Copied Clips", "Keep copied text accessible from the keyboard clipboard") {
                prefs.clipboardEnabled = it
            }
            card.addView(makeDivider())

            card.addView(TextView(this).apply {
                text = "Auto-Reset Schedule"
                setTextColor(textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(0, dp(10), 0, dp(8))
            })

            val policies = ClipboardResetPolicy.entries
            var idx = 0
            while (idx < policies.size) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) }
                }
                val p1 = policies[idx]
                row.addView(makeSelectableChip(p1.label) {
                    prefs.clipboardResetPolicy = p1
                    syncUiFromPrefs()
                }.also { policyChips[p1] = it })
                if (idx + 1 < policies.size) {
                    val p2 = policies[idx + 1]
                    row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8), 1) })
                    row.addView(makeSelectableChip(p2.label) {
                        prefs.clipboardResetPolicy = p2
                        syncUiFromPrefs()
                    }.also { policyChips[p2] = it })
                }
                card.addView(row)
                idx += 2
            }

            clipResetBtn = makePillButton("Reset Clipboard Now", filled = false) {
                clipboardRepo.resetAllManual()
                Toast.makeText(this, "Clipboard cleared", Toast.LENGTH_SHORT).show()
                syncUiFromPrefs()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(40)
                ).apply { topMargin = dp(4) }
            }
            card.addView(clipResetBtn)
        }
    }

    private fun buildGesturesCard(): LinearLayout {
        return makeCard(R.drawable.ic_text_edit, "Gestures") { card ->
            card.addView(TextView(this).apply {
                text = "Spacebar Swipe Action"
                setTextColor(textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(0, dp(2), 0, dp(8))
            })

            val segRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
            SpacebarGestureMode.entries.forEachIndexed { index, mode ->
                if (index > 0) segRow.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8), 1) })
                val shortLabel = if (mode == SpacebarGestureMode.CURSOR_GLIDE) "Cursor Glide" else "Switch Language"
                segRow.addView(makeSelectableChip(shortLabel) {
                    prefs.spacebarGestureMode = mode
                    syncUiFromPrefs()
                }.also { spaceChips[mode] = it })
            }
            card.addView(segRow)

            card.addView(makeDivider())
            swSwipeUp = addSwitchRow(card, "Swipe Up for Secondary Key", "Flick up on any key to insert its secondary character") {
                prefs.swipeUpSecondary = it
            }
            card.addView(makeDivider())
            swBackspaceWord = addSwitchRow(card, "Swipe Left on Backspace", "Delete an entire word with a single swipe") {
                prefs.backspaceSwipeDeleteWord = it
            }
            card.addView(makeDivider())
            swSwipeDown = addSwitchRow(card, "Swipe Down to Hide", "Quickly dismiss the keyboard with a downward swipe") {
                prefs.swipeDownHide = it
            }
            card.addView(makeDivider())
            swCapsEnterNewLine = addSwitchRow(card, "Caps + Enter Inserts New Line", "When Caps is ON, tapping Enter adds a new line (\\n) instead of Send/Search") {
                prefs.capsEnterNewLine = it
            }
        }
    }

    private fun buildUpdatesCard(): LinearLayout {
        return makeCard(R.drawable.ic_update, "GitHub Updates") { card ->
            val currentVer = GitHubUpdater.getInstalledVersionName(this)
            updateStatusText = TextView(this).apply {
                text = "Installed: v$currentVer"
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(bgCardElevated)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
            card.addView(updateStatusText)

            updateProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = 0
                progressTintList = ColorStateList.valueOf(accent)
                visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(8)
                ).apply { bottomMargin = dp(10) }
            }
            card.addView(updateProgressBar)

            updateActionBtn = makePillButton("Check for Updates", filled = true) {
                val info = pendingUpdate
                if (info != null && !isDownloadingUpdate) {
                    startDownloadAndInstall(info)
                } else if (!isDownloadingUpdate) {
                    runUpdateCheck(silent = false)
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(42)
                ).apply { bottomMargin = dp(12) }
            }
            card.addView(updateActionBtn)

            card.addView(TextView(this).apply {
                text = "Update Channel"
                setTextColor(textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(0, dp(2), 0, dp(8))
            })

            val channelRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
            chipChannelStable = makeSelectableChip("Stable Releases") {
                prefs.updateChannelBeta = false
                pendingUpdate = null
                syncUiFromPrefs()
                runUpdateCheck(silent = false)
            }
            chipChannelBeta = makeSelectableChip("Beta Pre-Releases") {
                prefs.updateChannelBeta = true
                pendingUpdate = null
                syncUiFromPrefs()
                runUpdateCheck(silent = false)
            }
            channelRow.addView(chipChannelStable)
            channelRow.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8), 1) })
            channelRow.addView(chipChannelBeta)
            card.addView(channelRow)

            card.addView(makeDivider())
            swAutoCheckUpdates = addSwitchRow(card, "Auto-Check on App Open", "Automatically checks GitHub Releases when opening QuackBoard") {
                prefs.autoCheckUpdates = it
            }
            card.addView(makeDivider())
            swAutoDownloadUpdates = addSwitchRow(card, "Auto-Download & Install", "Automatically downloads new APKs and opens the installer when found") {
                prefs.autoDownloadUpdates = it
            }
        }
    }

    private fun runUpdateCheck(silent: Boolean) {
        if (isDownloadingUpdate) return
        val currentVer = GitHubUpdater.getInstalledVersionName(this)
        updateStatusText.text = "Checking GitHub Releases..."
        updateActionBtn.text = "Checking..."

        GitHubUpdater.checkForUpdate(this, includeBeta = prefs.updateChannelBeta) { result ->
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    pendingUpdate = result.info
                    val sizeMb = String.format("%.1f MB", result.info.sizeBytes / (1024f * 1024f))
                    updateStatusText.text = "Update available: ${result.info.assetName} ($sizeMb)"
                    updateActionBtn.text = "Download & Install Update"
                    if (prefs.autoDownloadUpdates) {
                        startDownloadAndInstall(result.info)
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    pendingUpdate = null
                    updateStatusText.text = "Up to date (v$currentVer)"
                    updateActionBtn.text = "Check for Updates"
                    if (!silent) {
                        Toast.makeText(this, "QuackBoard is up to date", Toast.LENGTH_SHORT).show()
                    }
                }
                is UpdateCheckResult.Error -> {
                    updateStatusText.text = "Installed: v$currentVer • ${result.message}"
                    updateActionBtn.text = "Retry Update Check"
                }
            }
        }
    }

    private fun startDownloadAndInstall(info: UpdateInfo) {
        isDownloadingUpdate = true
        updateProgressBar.visibility = View.VISIBLE
        updateProgressBar.progress = 0
        updateActionBtn.text = "Downloading 0%..."
        updateStatusText.text = "Downloading ${info.assetName}..."

        GitHubUpdater.downloadAndInstall(
            context = this,
            info = info,
            onProgress = { pct ->
                updateProgressBar.progress = pct
                updateActionBtn.text = "Downloading $pct%..."
            },
            onError = { msg ->
                isDownloadingUpdate = false
                updateProgressBar.visibility = View.GONE
                updateStatusText.text = msg
                updateActionBtn.text = "Download & Install Update"
            },
            onInstallLaunched = {
                isDownloadingUpdate = false
                updateProgressBar.visibility = View.GONE
                updateStatusText.text = "Installer opened for ${info.assetName}"
                updateActionBtn.text = "Install Update Again"
            }
        )
    }

    private fun syncUiFromPrefs() {
        if (!this::swAutofill.isInitialized) return
        isSyncingUi = true
        try {
            swAutofill.isChecked = prefs.autofillEnabled
            swEmojiAutoCorrect.isChecked = prefs.emojiInAutoCorrect
            swSuggestions.isChecked = prefs.suggestionsEnabled
            swEmojiRecents.isChecked = prefs.emojiOpenRecentsFirst
            swClipboard.isChecked = prefs.clipboardEnabled
            swSwipeUp.isChecked = prefs.swipeUpSecondary
            swBackspaceWord.isChecked = prefs.backspaceSwipeDeleteWord
            swSwipeDown.isChecked = prefs.swipeDownHide
            swCapsEnterNewLine.isChecked = prefs.capsEnterNewLine
            swNumberRow.isChecked = prefs.showNumberRow
            swOneHanded.isChecked = prefs.oneHandedMode
            swHaptic.isChecked = prefs.hapticFeedback

            val pct = prefs.keyboardHeightPercent
            heightBadge.text = "$pct%"
            heightSeek.progress = (pct - 80).coerceIn(0, 45)

            val activePolicy = prefs.clipboardResetPolicy
            policyChips.forEach { (policy, tv) -> styleChip(tv, policy == activePolicy) }

            val activeSpace = prefs.spacebarGestureMode
            spaceChips.forEach { (mode, tv) -> styleChip(tv, mode == activeSpace) }

            val activeTheme = prefs.themeId
            themeCards.forEach { (id, card) ->
                card.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(bgCardElevated)
                    setStroke(dp(if (id == activeTheme) 2 else 1), if (id == activeTheme) accent else dividerCol)
                }
            }

            val clipCount = clipboardRepo.getItems().size
            clipResetBtn.text = if (clipCount > 0) "Reset Clipboard ($clipCount saved)" else "Reset Clipboard Now"

            swAutoCheckUpdates.isChecked = prefs.autoCheckUpdates
            swAutoDownloadUpdates.isChecked = prefs.autoDownloadUpdates
            styleChip(chipChannelStable, !prefs.updateChannelBeta)
            styleChip(chipChannelBeta, prefs.updateChannelBeta)

            updateSetupStatus()
        } finally {
            isSyncingUi = false
        }
    }

    private fun updateSetupStatus() {
        if (!this::setupStatusText.isInitialized) return
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val pkg = packageName
        val isEnabled = imm.enabledInputMethodList.any { it.packageName == pkg }
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        val isSelected = defaultIme.startsWith("$pkg/")

        when {
            isEnabled && isSelected -> {
                setupStatusText.text = "QuackBoard is active and ready"
                setupStatusIcon.setImageDrawable(tintedDrawable(R.drawable.ic_check, green))
            }
            isEnabled -> {
                setupStatusText.text = "Enabled — tap Select to switch to QuackBoard"
                setupStatusIcon.setImageDrawable(tintedDrawable(R.drawable.ic_settings, accent))
            }
            else -> {
                setupStatusText.text = "Step 1: Enable QuackBoard in Android settings"
                setupStatusIcon.setImageDrawable(tintedDrawable(R.drawable.ic_settings, textSecondary))
            }
        }
    }

    private fun makeCard(@DrawableRes iconRes: Int, title: String, builder: (LinearLayout) -> Unit): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(bgCard)
                setStroke(dp(1), dividerCol)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        header.addView(ImageView(this).apply {
            setImageDrawable(tintedDrawable(iconRes, accent))
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }
        })
        header.addView(TextView(this).apply {
            text = title
            setTextColor(accent)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        })
        card.addView(header)
        builder(card)
        return card
    }

    private fun addSwitchRow(
        parent: LinearLayout,
        title: String,
        subtitle: String,
        onChange: (Boolean) -> Unit
    ): SwitchMaterial {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(12)
            }
            addView(TextView(this@SettingsActivity).apply {
                text = title
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            })
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                setTextColor(textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, dp(2), 0, 0)
            })
        }
        val sw = SwitchMaterial(this).apply {
            thumbTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(accentDark, textSecondary)
            )
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(accent, bgCardElevated)
            )
            setOnCheckedChangeListener { _, checked ->
                if (!isSyncingUi) onChange(checked)
            }
        }
        row.addView(labels)
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        parent.addView(row)
        return sw
    }

    private fun makeThemeSwatch(t: KeyboardTheme): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                prefs.themeId = t.id
                syncUiFromPrefs()
            }
        }
        // Mini keyboard visual preview
        val preview = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(8), dp(6), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(t.keyboardBg)
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)).apply {
                bottomMargin = dp(6)
            }
        }
        repeat(3) {
            preview.addView(View(this).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dp(4).toFloat()
                    setColor(t.keyBg)
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(16), 1f).apply { marginEnd = dp(4) }
            })
        }
        preview.addView(View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(t.actionKeyBg)
            }
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(16))
        })

        card.addView(preview)
        card.addView(TextView(this).apply {
            text = t.name
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            gravity = Gravity.CENTER
        })
        themeCards[t.id] = card
        return card
    }

    private fun makeSelectableChip(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun styleChip(tv: TextView, selected: Boolean) {
        tv.setTextColor(if (selected) accentDark else textPrimary)
        tv.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        tv.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (selected) accent else bgCardElevated)
            if (!selected) setStroke(dp(1), dividerCol)
        }
    }

    private fun makePillButton(label: String, filled: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(if (filled) accentDark else accent)
            background = GradientDrawable().apply {
                cornerRadius = dp(21).toFloat()
                setColor(if (filled) accent else accentSurface)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeDivider(): View = View(this).apply {
        setBackgroundColor(dividerCol)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun tintedDrawable(@DrawableRes resId: Int, color: Int) =
        ContextCompat.getDrawable(this, resId)?.mutate()?.apply { setTint(color) }

    private fun dp(v: Int): Int = (v * density).toInt()
}

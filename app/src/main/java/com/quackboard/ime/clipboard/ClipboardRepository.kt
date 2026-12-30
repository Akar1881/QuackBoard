package com.quackboard.ime.clipboard

import android.content.Context
import android.os.SystemClock
import com.quackboard.ime.NativeEngine
import com.quackboard.ime.model.ClipboardResetPolicy
import com.quackboard.ime.settings.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone

data class ClipItem(
    val id: String,
    val text: String,
    val timestampMs: Long,
    val pinned: Boolean = false
)

class ClipboardRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = Prefs(appContext)
    private val sp = appContext.getSharedPreferences("quackboard_clipboard", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ITEMS = "clip_items_json"
        private const val KEY_LAST_RESET_SEC = "last_reset_epoch_sec"
        private const val KEY_LAST_BOOT_SEC = "last_boot_epoch_sec"
        private const val MAX_ITEMS = 60
    }

    fun checkAndApplyPolicy(): Boolean {
        val policy = prefs.clipboardResetPolicy
        val nowSec = System.currentTimeMillis() / 1000L
        val currentBootSec = nowSec - (SystemClock.elapsedRealtime() / 1000L)
        val tzOffsetSec = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 1000L

        val lastResetSec = sp.getLong(KEY_LAST_RESET_SEC, 0L)
        val lastBootSec = sp.getLong(KEY_LAST_BOOT_SEC, 0L)

        if (lastResetSec == 0L) {
            sp.edit()
                .putLong(KEY_LAST_RESET_SEC, nowSec)
                .putLong(KEY_LAST_BOOT_SEC, currentBootSec)
                .apply()
            return false
        }

        val shouldReset = NativeEngine.shouldResetClipboard(
            policy = policy.id,
            lastResetEpochSec = lastResetSec,
            nowEpochSec = nowSec,
            tzOffsetSec = tzOffsetSec,
            lastBootEpochSec = lastBootSec,
            currentBootEpochSec = currentBootSec
        )

        if (shouldReset) {
            clearUnpinned()
            sp.edit()
                .putLong(KEY_LAST_RESET_SEC, nowSec)
                .putLong(KEY_LAST_BOOT_SEC, currentBootSec)
                .apply()
            return true
        }
        return false
    }

    fun getItems(): List<ClipItem> {
        checkAndApplyPolicy()
        val raw = sp.getString(KEY_ITEMS, "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Throwable) { JSONArray() }
        val result = ArrayList<ClipItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val text = obj.optString("text", "")
            if (text.isNotEmpty()) {
                result.add(
                    ClipItem(
                        id = obj.optString("id", i.toString()),
                        text = text,
                        timestampMs = obj.optLong("ts", 0L),
                        pinned = obj.optBoolean("pinned", false)
                    )
                )
            }
        }
        return result.sortedWith(compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.timestampMs })
    }

    fun addClip(text: String) {
        if (!prefs.clipboardEnabled) return
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        checkAndApplyPolicy()

        val current = getItems().toMutableList()
        val existingIndex = current.indexOfFirst { it.text == cleaned }
        val wasPinned = if (existingIndex >= 0) current.removeAt(existingIndex).pinned else false

        val now = System.currentTimeMillis()
        current.add(0, ClipItem(id = now.toString(), text = cleaned, timestampMs = now, pinned = wasPinned))

        val trimmed = if (current.size > MAX_ITEMS) {
            val pinnedItems = current.filter { it.pinned }
            val unpinnedItems = current.filterNot { it.pinned }.take((MAX_ITEMS - pinnedItems.size).coerceAtLeast(0))
            pinnedItems + unpinnedItems
        } else {
            current
        }
        saveItems(trimmed)
    }

    fun togglePin(id: String) {
        val updated = getItems().map { if (it.id == id) it.copy(pinned = !it.pinned) else it }
        saveItems(updated)
    }

    fun deleteItem(id: String) {
        val updated = getItems().filterNot { it.id == id }
        saveItems(updated)
    }

    fun clearUnpinned() {
        val kept = loadRawItems().filter { it.pinned }
        saveItems(kept)
    }

    fun resetAllManual() {
        val nowSec = System.currentTimeMillis() / 1000L
        val currentBootSec = nowSec - (SystemClock.elapsedRealtime() / 1000L)
        sp.edit()
            .putString(KEY_ITEMS, "[]")
            .putLong(KEY_LAST_RESET_SEC, nowSec)
            .putLong(KEY_LAST_BOOT_SEC, currentBootSec)
            .apply()
    }

    fun onDeviceBootCompleted() {
        if (prefs.clipboardResetPolicy == ClipboardResetPolicy.ON_REBOOT) {
            clearUnpinned()
            val nowSec = System.currentTimeMillis() / 1000L
            val currentBootSec = nowSec - (SystemClock.elapsedRealtime() / 1000L)
            sp.edit()
                .putLong(KEY_LAST_RESET_SEC, nowSec)
                .putLong(KEY_LAST_BOOT_SEC, currentBootSec)
                .apply()
        }
    }

    private fun loadRawItems(): List<ClipItem> {
        val raw = sp.getString(KEY_ITEMS, "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Throwable) { JSONArray() }
        val result = ArrayList<ClipItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            result.add(
                ClipItem(
                    id = obj.optString("id", i.toString()),
                    text = obj.optString("text", ""),
                    timestampMs = obj.optLong("ts", 0L),
                    pinned = obj.optBoolean("pinned", false)
                )
            )
        }
        return result
    }

    private fun saveItems(items: List<ClipItem>) {
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("text", item.text)
            obj.put("ts", item.timestampMs)
            obj.put("pinned", item.pinned)
            arr.put(obj)
        }
        val nowSec = System.currentTimeMillis() / 1000L
        val currentBootSec = nowSec - (SystemClock.elapsedRealtime() / 1000L)
        sp.edit()
            .putString(KEY_ITEMS, arr.toString())
            .putLong(KEY_LAST_BOOT_SEC, currentBootSec)
            .apply()
    }
}

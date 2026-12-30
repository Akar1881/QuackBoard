package com.quackboard.ime.clipboard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Clears unpinned clipboard history on device reboot when the user selects
 * "On reboot" as their clipboard reset policy.
 */
class BootResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            ClipboardRepository(context).onDeviceBootCompleted()
        }
    }
}

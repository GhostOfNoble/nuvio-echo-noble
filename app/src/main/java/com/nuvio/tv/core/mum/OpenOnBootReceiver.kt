package com.nuvio.tv.core.mum

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.nuvio.tv.MainActivity

/**
 * Noble fork: with "Open Noble when the TV turns on" switched on, opens the app once the device has started. On
 * Android 10 and later (newer Fire TV sticks) an app may only do that with the "display over other apps" permission;
 * without it this does nothing.
 */
class OpenOnBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        SimpleMode.init(context)
        if (!SimpleMode.openOnBoot) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Settings.canDrawOverlays(context)) {
            Log.w("NobleOpenOnBoot", "not allowed to open over other apps; skipping")
            return
        }
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        }.onFailure { Log.w("NobleOpenOnBoot", "couldn't open the app", it) }
    }
}

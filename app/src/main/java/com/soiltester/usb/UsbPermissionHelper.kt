package com.soiltester.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.core.content.ContextCompat

class UsbPermissionHelper(private val context: Context) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.soiltester.USB_PERMISSION"
    }

    fun requestPermission(device: UsbDevice, onResult: (Boolean) -> Unit) {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager

        if (manager.hasPermission(device)) {
            onResult(true)
            return
        }

        listenForResult(onResult)
        manager.requestPermission(device, permissionIntent())
    }

    /**
     * The intent Android fires with the user's answer. It must be mutable, because the system adds
     * EXTRA_PERMISSION_GRANTED and the device to it, and from Android 14 a mutable PendingIntent
     * must name its target: without setPackage, creating it throws and the app crashes as soon
     * as a probe is plugged in.
     */
    internal fun permissionIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    )

    /** Waits for one answer to [permissionIntent], then stops listening. */
    internal fun listenForResult(onResult: (Boolean) -> Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                context.unregisterReceiver(this)
                onResult(intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false))
            }
        }
        // Only this app sends it (the PendingIntent above), so nothing else may trigger it.
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(ACTION_USB_PERMISSION), ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }
}

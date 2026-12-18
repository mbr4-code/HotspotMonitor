package com.hotspotmonitor.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** يشغّل المراقبة تلقائياً بعد إعادة تشغيل الهاتف. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            MonitorService.start(context)
        }
    }
}

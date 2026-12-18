package com.hotspotmonitor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hotspotmonitor.App
import com.hotspotmonitor.data.LiveState
import com.hotspotmonitor.data.OuiLookup
import com.hotspotmonitor.data.Prefs
import com.hotspotmonitor.data.ShizukuShell
import com.hotspotmonitor.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * الخدمة الوحيدة التي تستطلع الأجهزة، لتجنب تسجيل الأحداث مرتين عند فتح التطبيق.
 * تعمل بإشعار دائم، وتُرسل إشعاراً عند اتصال جهاز جديد.
 */
class MonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null
    private var previous: Set<String>? = null // null في البداية حتى لا تُرسل تنبيهات للأجهزة الموجودة أصلاً

    override fun onCreate() {
        super.onCreate()
        createChannels()
        startForeground(NOTIF_ID, ongoing("جارٍ المراقبة"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (loop == null) {
            loop = scope.launch {
                while (isActive) {
                    tick()
                    delay(Prefs.intervalSec() * 1000)
                }
            }
        }
        return START_STICKY
    }

    private suspend fun tick() {
        val shizuku = ShizukuShell.isAvailable()
        LiveState.shizukuConnected.value = shizuku
        if (!shizuku) {
            updateOngoing("Shizuku غير متصل")
            return
        }

        val devices = App.instance.repo.poll()
        val macs = devices.map { it.mac }.toSet()
        LiveState.onlineMacs.value = macs

        previous?.let { prev ->
            devices.filter { it.mac !in prev }.forEach { d ->
                notifyAlert(
                    "جهاز جديد اتصل",
                    "${OuiLookup.vendorFor(d.mac)} · ${d.ip}",
                    d.mac.hashCode(),
                )
            }
        }
        previous = macs
        updateOngoing("متصل الآن: ${macs.size}")
    }

    private fun ongoing(text: String): Notification =
        NotificationCompat.Builder(this, CH_MONITOR)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("مراقب الهوتسبوت")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())
            .build()

    private fun updateOngoing(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, ongoing(text))
    }

    private fun notifyAlert(title: String, text: String, id: Int) {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val n = NotificationCompat.Builder(this, CH_ALERTS)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        try {
            NotificationManagerCompat.from(this).notify(id, n)
        } catch (_: SecurityException) { /* الإذن غير ممنوح */ }
    }

    private fun openAppIntent(): PendingIntent =
        PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_MONITOR, "حالة المراقبة", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERTS, "تنبيهات الأجهزة", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    override fun onDestroy() {
        loop?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val NOTIF_ID = 1
        const val CH_MONITOR = "monitor"
        const val CH_ALERTS = "alerts"

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, MonitorService::class.java))
        }
    }
}

package com.hotspotmonitor.data

import com.hotspotmonitor.App
import kotlinx.coroutines.flow.MutableStateFlow

/** حالة حيّة تكتبها الخدمة وتقرأها الواجهة. */
object LiveState {
    val onlineMacs = MutableStateFlow<Set<String>>(emptySet())
    val shizukuConnected = MutableStateFlow(false)
}

/** إعدادات بسيطة تبقى بين مرات التشغيل. */
object Prefs {
    private const val NAME = "monitor"
    private const val KEY_INTERVAL = "interval_sec"

    private val prefs get() = App.instance.getSharedPreferences(NAME, 0)

    fun intervalSec(): Long = prefs.getLong(KEY_INTERVAL, 10L)

    fun setIntervalSec(sec: Long) {
        prefs.edit().putLong(KEY_INTERVAL, sec).apply()
    }
}

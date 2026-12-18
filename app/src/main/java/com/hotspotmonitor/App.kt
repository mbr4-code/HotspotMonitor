package com.hotspotmonitor

import android.app.Application
import androidx.room.Room
import com.hotspotmonitor.data.AppDatabase
import com.hotspotmonitor.data.MonitorRepository
import com.hotspotmonitor.data.ShizukuSource

/** نقطة واحدة تملك قاعدة البيانات والمستودع، ليستخدمهما الخدمة والواجهة معاً. */
class App : Application() {
    val db: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "hotspot.db").build()
    }
    val repo: MonitorRepository by lazy { MonitorRepository(ShizukuSource(), db.deviceDao()) }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: App
            private set
    }
}

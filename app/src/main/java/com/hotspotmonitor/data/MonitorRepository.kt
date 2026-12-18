package com.hotspotmonitor.data

import com.hotspotmonitor.domain.ConnectedDevice
import kotlinx.coroutines.flow.Flow

/**
 * يدمج مخرجات DeviceSource مع قاعدة البيانات:
 * يحدّث الأجهزة، ويسجّل الاتصال والانفصال، ويحفظ عيّنات الاستهلاك.
 */
class MonitorRepository(
    private val source: DeviceSource,
    private val dao: DeviceDao,
) {
    val devices: Flow<List<DeviceEntity>> = dao.observeAll()
    val events: Flow<List<EventEntity>> = dao.observeEvents()

    private var previouslyOnline: Set<String> = emptySet()

    suspend fun poll(now: Long = System.currentTimeMillis()): List<ConnectedDevice> {
        val current = source.currentDevices().filter { it.isOnline }
        val onlineMacs = current.map { it.mac }.toSet()

        for (d in current) {
            val existing = dao.findByMac(d.mac)
            dao.upsert(
                DeviceEntity(
                    mac = d.mac,
                    customName = existing?.customName.orEmpty(),
                    vendor = OuiLookup.vendorFor(d.mac),
                    lastIp = d.ip,
                    lastSeen = now,
                    firstSeen = existing?.firstSeen ?: now,
                )
            )
            if (d.mac !in previouslyOnline) {
                dao.insertEvent(EventEntity(timestamp = now, mac = d.mac, type = "CONNECTED"))
            }
        }
        for (mac in previouslyOnline - onlineMacs) {
            dao.insertEvent(EventEntity(timestamp = now, mac = mac, type = "DISCONNECTED"))
        }
        previouslyOnline = onlineMacs

        source.detectHotspotInterface()?.let { iface ->
            source.counters(iface)?.let { c ->
                dao.insertSample(UsageSampleEntity(timestamp = now, rxBytes = c.rxBytes, txBytes = c.txBytes))
            }
        }
        dao.pruneEvents(now - 30L * 24 * 60 * 60 * 1000)
        return current
    }

    suspend fun rename(mac: String, name: String) = dao.rename(mac, name)
}

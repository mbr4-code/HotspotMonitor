package com.hotspotmonitor.domain

/** جهاز متصل بنقطة الاتصال، كما يقرأه المحلّل من ip neigh. */
data class ConnectedDevice(
    val ip: String,
    val mac: String,
    val iface: String,
    val state: String,
) {
    val isOnline: Boolean get() = state in setOf("REACHABLE", "STALE", "DELAY", "PROBE")
}

/** عدّاد الواجهة الكلي، من /proc/net/dev. */
data class InterfaceCounters(
    val iface: String,
    val rxBytes: Long,
    val txBytes: Long,
)

enum class PermissionLevel { SHIZUKU, ROOT }

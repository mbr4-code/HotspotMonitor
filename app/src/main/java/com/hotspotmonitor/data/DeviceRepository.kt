package com.hotspotmonitor.data

import com.hotspotmonitor.domain.ConnectedDevice
import com.hotspotmonitor.domain.Parsers
import kotlinx.coroutines.flow.Flow

/**
 * الطبقة المجردة. الإصدار الأول يستخدم Shizuku فقط؛
 * طبقة الروت تُضاف لاحقاً كمصدر ثانٍ بنفس الواجهة.
 */
interface DeviceSource {
    fun isAvailable(): Boolean
    fun currentDevices(): List<ConnectedDevice>
    fun counters(iface: String): com.hotspotmonitor.domain.InterfaceCounters?
    fun detectHotspotInterface(): String?
}

class ShizukuSource : DeviceSource {
    override fun isAvailable() = ShizukuShell.isAvailable()

    override fun currentDevices(): List<ConnectedDevice> =
        ShizukuShell.run("ip", "neigh")?.let(Parsers::parseNeighbors).orEmpty()

    override fun counters(iface: String) =
        ShizukuShell.run("cat", "/proc/net/dev")?.let { Parsers.parseInterfaceCounters(it, iface) }

    override fun detectHotspotInterface(): String? {
        val present = ShizukuShell.run("ls", "/sys/class/net")?.split(Regex("\\s+")).orEmpty()
        return Parsers.HOTSPOT_CANDIDATES.firstOrNull { it in present }
    }
}

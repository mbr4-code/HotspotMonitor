package com.hotspotmonitor.domain

private val IPV4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

object Parsers {

    /**
     * يحلل ناتج `ip neigh`. نتجاهل عناوين IPv6 المحلية (fe80::) لأنها تكرر نفس الجهاز.
     * مثال سطر: 192.168.43.12 dev ap0 lladdr a4:3e:51:12:7c:9f REACHABLE
     */
    fun parseNeighbors(output: String): List<ConnectedDevice> =
        output.lineSequence().mapNotNull { line ->
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size < 4 || !IPV4.matches(parts[0])) return@mapNotNull null
            val dev = parts.indexOf("dev").takeIf { it >= 0 }?.let { parts.getOrNull(it + 1) } ?: return@mapNotNull null
            val lladdr = parts.indexOf("lladdr").takeIf { it >= 0 }?.let { parts.getOrNull(it + 1) } ?: return@mapNotNull null
            val state = parts.last()
            ConnectedDevice(ip = parts[0], mac = lladdr.lowercase(), iface = dev, state = state)
        }.toList()

    /**
     * يحلل ناتج /proc/net/dev ويعيد عدّادات واجهة محددة.
     * الصيغة: الاسم: rx_bytes rx_packets ... tx_bytes ... (rx = الحقل 0، tx = الحقل 8)
     */
    fun parseInterfaceCounters(output: String, iface: String): InterfaceCounters? =
        output.lineSequence().firstNotNullOfOrNull { line ->
            val idx = line.indexOf(':')
            if (idx < 0) return@firstNotNullOfOrNull null
            val name = line.substring(0, idx).trim()
            if (name != iface) return@firstNotNullOfOrNull null
            val fields = line.substring(idx + 1).trim().split(Regex("\\s+"))
            if (fields.size < 9) return@firstNotNullOfOrNull null
            InterfaceCounters(iface, fields[0].toLong(), fields[8].toLong())
        }

    /** أسماء واجهات الهوتسبوت المحتملة، بالترتيب، ليُكتشف المناسب تلقائياً. */
    val HOTSPOT_CANDIDATES = listOf("ap0", "swlan0", "wlan1", "softap0")
}

package com.hotspotmonitor.data

/**
 * يحدد اسم الشركة المصنّعة من أول 3 بايتات في عنوان MAC.
 * إذا لم تُعرف الشركة، يميّز بين عنوان ثابت وعنوان خصوصية عشوائي تستخدمه أندرويد الحديثة.
 */
object OuiLookup {
    private val table = mapOf(
        "a4:3e:51" to "Xiaomi", "28:6c:07" to "Xiaomi", "f4:0f:24" to "Apple",
        "5c:2e:7a" to "Samsung", "e0:9d:31" to "Lenovo", "3c:5a:b4" to "Google",
    )

    private fun prefix(mac: String) = mac.lowercase().take(8)

    fun isKnown(mac: String): Boolean = table.containsKey(prefix(mac))

    /** البت الثاني من أول بايت يعني أن العنوان محلي وعشوائي (MAC privacy). */
    fun isRandomized(mac: String): Boolean = try {
        (mac.take(2).toInt(16) and 0x02) != 0
    } catch (_: NumberFormatException) { false }

    fun vendorFor(mac: String): String = table[prefix(mac)] ?: when {
        isRandomized(mac) -> "جهاز بعنوان خصوصية"
        else -> "جهاز غير معروف"
    }

    /** الاسم الذي يظهر للمستخدم: الاسم المخصص أولاً، ثم الشركة، مع لاحقة من MAC إن لم تُعرف الشركة. */
    fun label(mac: String, customName: String = ""): String {
        if (customName.isNotBlank()) return customName
        val vendor = vendorFor(mac)
        return if (isKnown(mac)) vendor else "$vendor · ${mac.takeLast(5)}"
    }
}

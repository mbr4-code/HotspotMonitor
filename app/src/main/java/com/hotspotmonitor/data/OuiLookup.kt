package com.hotspotmonitor.data

/** جدول مختصر لبادئات OUI الشائعة. يُوسّع لاحقاً أو يُستبدل بقاعدة كاملة. */
object OuiLookup {
    private val table = mapOf(
        "a4:3e:51" to "Xiaomi", "28:6c:07" to "Xiaomi", "f4:0f:24" to "Apple",
        "5c:2e:7a" to "Samsung", "e0:9d:31" to "Lenovo", "3c:5a:b4" to "Google",
    )

    fun vendorFor(mac: String): String =
        table[mac.lowercase().take(8)] ?: "جهاز غير معروف"
}

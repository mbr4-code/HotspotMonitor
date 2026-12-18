package com.hotspotmonitor.data

import rikka.shizuku.Shizuku

/**
 * ينفّذ الأوامر بصلاحيات shell عبر Shizuku.
 * Shizuku.newProcess ليس عاماً في كل الإصدارات، لذلك نستدعيه عبر الانعكاس (reflection).
 */
object ShizukuShell {

    fun isAvailable(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == 0
    } catch (_: Throwable) { false }

    fun run(vararg command: String): String? = try {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
        val process = method.invoke(null, arrayOf(*command), null, null) as Process
        val out = process.inputStream.bufferedReader().readText()
        process.waitFor()
        out
    } catch (_: Throwable) { null }
}

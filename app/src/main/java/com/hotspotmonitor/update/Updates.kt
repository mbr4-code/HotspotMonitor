package com.hotspotmonitor.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.hotspotmonitor.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** غيّر هذه القيمة إلى اسم مستودعك على GitHub، مثل: "your-name/hotspot-monitor". */
const val GITHUB_REPO = "USER/hotspot-monitor"

data class Release(val version: String, val apkUrl: String, val notes: String)

object Updates {

    fun currentVersion(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0.0.0"

    /** يجلب آخر إصدار من GitHub. يعيد null إذا فشل الاتصال أو لم يوجد APK. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL("https://api.github.com/repos/$GITHUB_REPO/releases/latest").openConnection() as HttpURLConnection).apply {
                setRequestProperty("Accept", "application/vnd.github+json")
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            if (conn.responseCode != 200) return@withContext null
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val tag = json.getString("tag_name").removePrefix("v")
            val assets = json.getJSONArray("assets")
            var apk: String? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) apk = a.getString("browser_download_url")
            }
            apk?.let { Release(tag, it, json.optString("body")) }
        } catch (_: Exception) { null }
    }

    /** يقارن الأرقام مثل 0.10.0 و0.9.0 بشكل صحيح. */
    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split('.').map { it.toIntOrNull() ?: 0 }
        val l = local.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** ينزّل الـ APK إلى الكاش ويعيد ملفه. */
    suspend fun download(ctx: Context, url: String): File = withContext(Dispatchers.IO) {
        val file = File(ctx.cacheDir, "update.apk")
        (URL(url).openConnection() as HttpURLConnection).apply { instanceFollowRedirects = true }
            .inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
        file
    }

    /** يفتح مثبّت أندرويد. إن لم يُسمح بالتثبيت من التطبيق، يفتح شاشة الإذن. */
    fun install(ctx: Context, apk: File) {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

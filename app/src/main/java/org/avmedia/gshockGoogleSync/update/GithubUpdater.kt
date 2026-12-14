package org.avmedia.gshockGoogleSync.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/** Checks the GitHub releases of this app, downloads a newer APK and hands it to the system installer. */
object GithubUpdater {
    private const val LATEST = "https://api.github.com/repos/maxcodl/CasioGShockSmartSync/releases/latest"
    private val client = OkHttpClient()

    data class Release(val version: String, val apkUrl: String)

    /** True if [latest] ("v42.9.41" or "42.9.41") is a higher dotted version than [current]. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = latest.trim().trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.trim().trimStart('v', 'V').split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    /** The latest release with an APK asset, or null if GitHub can't be reached or has none. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(LATEST).header("Accept", "application/vnd.github+json").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string() ?: return@use null)
                val assets = json.getJSONArray("assets")
                val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                    .firstOrNull { it.getString("name").endsWith(".apk") } ?: return@use null
                Release(json.getString("tag_name").trimStart('v', 'V'), apk.getString("browser_download_url"))
            }
        }.getOrNull()
    }

    /** Downloads [url] to the cache folder the FileProvider shares (`updates/`). */
    suspend fun download(context: Context, url: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, "update.apk")
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            check(response.isSuccessful) { "Download failed (${response.code})" }
            val body = checkNotNull(response.body) { "Empty download" }
            file.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        file
    }

    /** False if the phone first needs "Install unknown apps" allowed; that settings page is opened instead. */
    fun install(context: Context, file: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.healthlog", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }
}

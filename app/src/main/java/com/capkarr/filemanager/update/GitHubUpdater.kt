package com.capkarr.filemanager.update

import android.content.Context
import com.capkarr.filemanager.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tag: String,
    val buildNumber: Int,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val pageUrl: String,
)

/**
 * Checks the GitHub repository this build came from (set automatically by
 * GitHub Actions) for a newer release and downloads its APK.
 */
object GitHubUpdater {
    val repo: String get() = BuildConfig.GITHUB_REPO
    private val apiUrl get() = "https://api.github.com/repos/$repo/releases/latest"

    /** Returns the latest release if it is newer than this build, else null. */
    suspend fun checkForUpdate(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "CapKarr/${BuildConfig.VERSION_NAME}")
                connectTimeout = 15_000
                readTimeout = 15_000
            }
            try {
                when (conn.responseCode) {
                    404 -> return@runCatching null // no releases yet
                    in 200..299 -> Unit
                    else -> error("GitHub returned ${conn.responseCode}")
                }
                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                val tag = json.getString("tag_name")
                val build = tag.substringAfterLast('.').filter { it.isDigit() }.toIntOrNull() ?: 0
                val assets = json.getJSONArray("assets")
                var apkUrl: String? = null
                var apkSize = 0L
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.getString("name").endsWith(".apk", ignoreCase = true)) {
                        apkUrl = a.getString("browser_download_url")
                        apkSize = a.optLong("size", 0L)
                        break
                    }
                }
                if (apkUrl == null || build <= BuildConfig.BUILD_NUMBER) return@runCatching null
                ReleaseInfo(
                    tag = tag,
                    buildNumber = build,
                    notes = json.optString("body", "").ifBlank { "No release notes." },
                    apkUrl = apkUrl,
                    apkSize = apkSize,
                    pageUrl = json.optString("html_url", "https://github.com/$repo/releases"),
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    /** Downloads the release APK, reporting progress 0f..1f. */
    suspend fun download(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.getExternalFilesDir(null) ?: context.cacheDir, "updates")
            dir.mkdirs()
            dir.listFiles()?.forEach { it.delete() }
            val out = File(dir, "CapKarr-${release.tag}.apk")

            val conn = openFollowingRedirects(URL(release.apkUrl))
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            conn.disconnect()
            out
        }
    }

    private fun openFollowingRedirects(start: URL): HttpURLConnection {
        var url = start
        repeat(6) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "CapKarr/${BuildConfig.VERSION_NAME}")
                connectTimeout = 20_000
                readTimeout = 30_000
            }
            val code = conn.responseCode
            if (code in 300..399) {
                url = URL(url, conn.getHeaderField("Location"))
                conn.disconnect()
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                error("Download failed (HTTP $code)")
            }
        }
        error("Too many redirects")
    }
}

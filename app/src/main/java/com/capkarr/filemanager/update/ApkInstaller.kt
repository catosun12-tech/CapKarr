package com.capkarr.filemanager.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.capkarr.filemanager.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ApkInstaller {

    sealed interface Result {
        data object Installed : Result
        data object HandedToSystem : Result
        data class Failed(val message: String) : Result
    }

    /**
     * Installs an APK. With Shizuku connected it installs silently via `pm install`
     * (no headset prompts); otherwise it opens the normal Android installer.
     */
    suspend fun install(context: Context, apkPath: String): Result {
        if (ShizukuManager.service != null) {
            val out = withContext(Dispatchers.IO) {
                val tmp = "/data/local/tmp/capkarr_install.apk"
                ShizukuManager.exec(
                    "cp ${quote(apkPath)} $tmp && pm install -r -t $tmp; rm -f $tmp"
                )
            }
            if (out != null && out.contains("Success")) return Result.Installed
            // If Shizuku couldn't do it, fall through to the system installer.
        }
        return openSystemInstaller(context, apkPath)
    }

    private fun openSystemInstaller(context: Context, apkPath: String): Result {
        val file = File(apkPath)
        if (!file.canRead()) {
            return Result.Failed("Can't read this APK without Shizuku.")
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.HandedToSystem
        } catch (e: Exception) {
            Result.Failed(e.message ?: "Couldn't open the installer.")
        }
    }

    private fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"
}

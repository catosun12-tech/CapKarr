package com.capkarr.filemanager.files

import android.os.Build
import android.os.Environment
import com.capkarr.filemanager.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
    val isApk: Boolean get() = !isDirectory && extension == "apk"
    val isHidden: Boolean get() = name.startsWith(".")
}

enum class SortMode(val label: String) { NAME("Name"), SIZE("Size"), DATE("Date"), TYPE("Type") }

/**
 * Chooses between plain java.io access and the Shizuku service.
 * Shizuku is used whenever it is connected and for the restricted folders
 * (Android/data, Android/obb) that normal apps cannot open on Android 11+.
 */
object FileRepository {
    val storageRoot: String = Environment.getExternalStorageDirectory().absolutePath

    private fun isRestricted(path: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val data = "$storageRoot/Android/data"
        val obb = "$storageRoot/Android/obb"
        return path.startsWith(data) || path.startsWith(obb)
    }

    private fun useShizuku(path: String): Boolean {
        val svc = ShizukuManager.service ?: return false
        // Prefer plain file access for normal folders when we already have it;
        // Shizuku always handles the restricted ones.
        if (!isRestricted(path) && hasAllFilesAccess()) return false
        return svc.asBinder().isBinderAlive
    }

    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    fun needsShizuku(path: String): Boolean = isRestricted(path) && ShizukuManager.service == null

    suspend fun list(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val svc = ShizukuManager.service
            if (svc != null && useShizuku(path)) {
                svc.list(path).mapNotNull { line ->
                    val parts = line.split('|', limit = 4)
                    if (parts.size < 4) return@mapNotNull null
                    FileItem(
                        name = parts[3],
                        path = "${path.trimEnd('/')}/${parts[3]}",
                        isDirectory = parts[0] == "d",
                        size = parts[1].toLongOrNull() ?: 0L,
                        lastModified = parts[2].toLongOrNull() ?: 0L,
                    )
                }
            } else {
                if (needsShizuku(path)) {
                    error("This folder is locked by Android. Connect Shizuku to open it.")
                }
                val dir = File(path)
                val files = dir.listFiles()
                    ?: error("Can't read this folder. Grant storage access or connect Shizuku.")
                files.map { f ->
                    FileItem(
                        name = f.name,
                        path = f.absolutePath,
                        isDirectory = f.isDirectory,
                        size = if (f.isDirectory) 0L else f.length(),
                        lastModified = f.lastModified(),
                    )
                }
            }
        }
    }

    suspend fun delete(path: String): Boolean = io(path,
        shizuku = { it.delete(path) },
        local = { File(path).deleteRecursively() })

    suspend fun rename(from: String, newName: String): Boolean {
        val to = File(File(from).parentFile, newName).absolutePath
        return io(from,
            shizuku = { it.rename(from, to) },
            local = { !File(to).exists() && File(from).renameTo(File(to)) })
    }

    suspend fun mkdir(parent: String, name: String): Boolean {
        val target = "${parent.trimEnd('/')}/$name"
        return io(target,
            shizuku = { it.mkdirs(target) },
            local = { File(target).mkdirs() })
    }

    /** Copies (or moves) [from] into the folder [toDir]. */
    suspend fun paste(from: String, toDir: String, move: Boolean): Boolean {
        val name = File(from).name
        var target = File(toDir, name)
        var n = 1
        while (exists(target.absolutePath)) {
            val base = name.substringBeforeLast('.', name)
            val ext = name.substringAfterLast('.', "").let { if (it.isEmpty() || it == name) "" else ".$it" }
            target = File(toDir, "$base ($n)$ext")
            n++
        }
        val to = target.absolutePath
        if (to.startsWith(from.trimEnd('/') + "/")) return false // can't paste a folder into itself
        if (move) {
            val renamed = io(from, shizuku = { it.rename(from, to) }, local = { File(from).renameTo(target) })
            if (renamed) return true
        }
        val copied = io(to,
            shizuku = { it.copy(from, to) },
            local = { File(from).copyRecursively(target, overwrite = false) })
        if (copied && move) delete(from)
        return copied
    }

    suspend fun exists(path: String): Boolean = io(path,
        shizuku = { it.exists(path) },
        local = { File(path).exists() })

    private suspend fun io(
        path: String,
        shizuku: (com.capkarr.filemanager.IFileService) -> Boolean,
        local: () -> Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val svc = ShizukuManager.service
            if (svc != null && useShizuku(path)) shizuku(svc) else local()
        } catch (e: Exception) {
            false
        }
    }

    fun sort(items: List<FileItem>, mode: SortMode, showHidden: Boolean): List<FileItem> {
        val visible = if (showHidden) items else items.filterNot { it.isHidden }
        val comparator = when (mode) {
            SortMode.NAME -> compareBy<FileItem> { it.name.lowercase() }
            SortMode.SIZE -> compareByDescending<FileItem> { it.size }.thenBy { it.name.lowercase() }
            SortMode.DATE -> compareByDescending<FileItem> { it.lastModified }.thenBy { it.name.lowercase() }
            SortMode.TYPE -> compareBy<FileItem>({ it.extension }, { it.name.lowercase() })
        }
        return visible.sortedWith(compareByDescending<FileItem> { it.isDirectory }.then(comparator))
    }
}

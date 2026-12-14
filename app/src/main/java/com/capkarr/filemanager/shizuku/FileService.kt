package com.capkarr.filemanager.shizuku

import android.content.Context
import androidx.annotation.Keep
import com.capkarr.filemanager.IFileService
import java.io.File
import kotlin.system.exitProcess

/**
 * Shizuku "user service". Shizuku starts this class in its own process running as
 * the shell user (or root), which can see /sdcard/Android/data and /Android/obb
 * and run `pm install`.
 */
class FileService() : IFileService.Stub() {

    @Keep
    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context) : this()

    override fun destroy() {
        exitProcess(0)
    }

    override fun exit() {
        destroy()
    }

    override fun list(path: String?): MutableList<String> {
        val dir = File(path ?: return mutableListOf())
        val children = dir.listFiles() ?: return mutableListOf()
        return children.mapTo(ArrayList(children.size)) { f ->
            val type = if (f.isDirectory) "d" else "f"
            "$type|${if (f.isDirectory) 0 else f.length()}|${f.lastModified()}|${f.name}"
        }
    }

    override fun delete(path: String?): Boolean {
        val f = File(path ?: return false)
        return f.exists() && f.deleteRecursively()
    }

    override fun rename(from: String?, to: String?): Boolean {
        if (from == null || to == null) return false
        val target = File(to)
        if (target.exists()) return false
        return File(from).renameTo(target)
    }

    override fun mkdirs(path: String?): Boolean {
        val f = File(path ?: return false)
        return f.isDirectory || f.mkdirs()
    }

    override fun copy(from: String?, to: String?): Boolean {
        if (from == null || to == null) return false
        return try {
            File(from).copyRecursively(File(to), overwrite = false)
        } catch (e: Exception) {
            false
        }
    }

    override fun exec(command: String?): String {
        if (command.isNullOrBlank()) return "exit=1\nno command"
        return try {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            val code = process.waitFor()
            "exit=$code\n$output"
        } catch (e: Exception) {
            "exit=1\n${e.message}"
        }
    }

    override fun exists(path: String?): Boolean = path != null && File(path).exists()
}

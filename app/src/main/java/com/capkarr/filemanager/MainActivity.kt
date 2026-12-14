package com.capkarr.filemanager

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.content.FileProvider
import com.capkarr.filemanager.files.FileItem
import com.capkarr.filemanager.files.FileRepository
import com.capkarr.filemanager.shizuku.ShizukuManager
import com.capkarr.filemanager.ui.CapKarrTheme
import com.capkarr.filemanager.ui.FileManagerScreen
import com.capkarr.filemanager.ui.FileManagerViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    private val vm: FileManagerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShizukuManager.init()

        setContent {
            CapKarrTheme {
                FileManagerScreen(
                    vm = vm,
                    onOpenFile = ::openFile,
                    onGrantStorage = ::requestStorageAccess,
                    onOpenUrl = ::openUrl,
                    onExit = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ShizukuManager.refresh()
        vm.refresh()
    }

    private fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // With Shizuku we can flip the switch ourselves, no settings trip needed.
            val out = ShizukuManager.exec("appops set --uid $packageName MANAGE_EXTERNAL_STORAGE allow")
            if (out != null && out.startsWith("exit=0")) {
                vm.showMessage("All-files access granted via Shizuku")
                vm.refresh()
                return
            }
            try {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                        .setData(Uri.parse("package:$packageName"))
                )
            } catch (e: ActivityNotFoundException) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (e2: ActivityNotFoundException) {
                    vm.showMessage("Can't open settings here. Connect Shizuku instead.")
                }
            }
        } else {
            requestPermissions(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ),
                1,
            )
        }
    }

    private fun openFile(item: FileItem) {
        if (FileRepository.needsShizuku(item.path) || !File(item.path).canRead()) {
            vm.showMessage("Copy this file to a normal folder to open it.")
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.files", File(item.path))
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(item.extension) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, item.name))
        } catch (e: Exception) {
            vm.showMessage("No app can open ${item.name}")
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            vm.showMessage(url)
        }
    }
}

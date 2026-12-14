package com.capkarr.filemanager.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.capkarr.filemanager.files.FileItem
import com.capkarr.filemanager.files.FileRepository
import com.capkarr.filemanager.files.SortMode
import com.capkarr.filemanager.shizuku.ShizukuManager
import com.capkarr.filemanager.shizuku.ShizukuState
import com.capkarr.filemanager.update.ApkInstaller
import com.capkarr.filemanager.update.GitHubUpdater
import com.capkarr.filemanager.update.ReleaseInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class Clipboard(val path: String, val move: Boolean) {
    val name: String get() = File(path).name
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class Error(val message: String) : UpdateState
}

data class UiState(
    val path: String = FileRepository.storageRoot,
    val items: List<FileItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val sortMode: SortMode = SortMode.NAME,
    val showHidden: Boolean = false,
    val clipboard: Clipboard? = null,
    val message: String? = null,
    val update: UpdateState = UpdateState.Idle,
    val autoUpdate: Boolean = true,
)

class FileManagerViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("capkarr", Context.MODE_PRIVATE)

    private val _ui = MutableStateFlow(
        UiState(
            showHidden = prefs.getBoolean("showHidden", false),
            sortMode = SortMode.entries[prefs.getInt("sort", 0).coerceIn(0, SortMode.entries.size - 1)],
            autoUpdate = prefs.getBoolean("autoUpdate", true),
        )
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()
    val shizuku: StateFlow<ShizukuState> = ShizukuManager.state

    private var rawItems: List<FileItem> = emptyList()

    init {
        load(_ui.value.path)
        viewModelScope.launch {
            // Re-list when Shizuku connects so locked folders open right away.
            ShizukuManager.state.collect { if (it == ShizukuState.CONNECTED) refresh() }
        }
        if (_ui.value.autoUpdate) checkForUpdate(silent = true)
    }

    // ---------- navigation ----------

    fun open(path: String) = load(path)

    fun refresh() = load(_ui.value.path)

    /** Returns false when already at the top so the activity can close. */
    fun goUp(): Boolean {
        val current = File(_ui.value.path)
        val parent = current.parentFile ?: return false
        if (current.absolutePath == FileRepository.storageRoot || current.absolutePath == "/") return false
        load(parent.absolutePath)
        return true
    }

    private fun load(path: String) {
        _ui.update { it.copy(path = path, loading = true, error = null) }
        viewModelScope.launch {
            FileRepository.list(path)
                .onSuccess { list ->
                    rawItems = list
                    _ui.update { it.copy(items = sorted(list), loading = false) }
                }
                .onFailure { e ->
                    rawItems = emptyList()
                    _ui.update { it.copy(items = emptyList(), loading = false, error = e.message ?: "Error") }
                }
        }
    }

    private fun sorted(list: List<FileItem>) =
        FileRepository.sort(list, _ui.value.sortMode, _ui.value.showHidden)

    fun setSort(mode: SortMode) {
        prefs.edit().putInt("sort", mode.ordinal).apply()
        _ui.update { it.copy(sortMode = mode) }
        _ui.update { it.copy(items = sorted(rawItems)) }
    }

    fun toggleHidden() {
        val show = !_ui.value.showHidden
        prefs.edit().putBoolean("showHidden", show).apply()
        _ui.update { it.copy(showHidden = show) }
        _ui.update { it.copy(items = sorted(rawItems)) }
    }

    // ---------- file operations ----------

    fun copy(item: FileItem) = _ui.update {
        it.copy(clipboard = Clipboard(item.path, move = false), message = "Copied ${item.name}")
    }

    fun cut(item: FileItem) = _ui.update {
        it.copy(clipboard = Clipboard(item.path, move = true), message = "Cut ${item.name}")
    }

    fun clearClipboard() = _ui.update { it.copy(clipboard = null) }

    fun paste() {
        val clip = _ui.value.clipboard ?: return
        val dest = _ui.value.path
        _ui.update { it.copy(loading = true) }
        viewModelScope.launch {
            val ok = FileRepository.paste(clip.path, dest, clip.move)
            _ui.update {
                it.copy(
                    clipboard = if (ok && clip.move) null else it.clipboard,
                    message = if (ok) "Pasted ${clip.name}" else "Couldn't paste ${clip.name}",
                )
            }
            refresh()
        }
    }

    fun delete(item: FileItem) = launchOp(
        { FileRepository.delete(item.path) }, "Deleted ${item.name}", "Couldn't delete ${item.name}"
    )

    fun rename(item: FileItem, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty() || clean.contains('/') || clean == item.name) return
        launchOp({ FileRepository.rename(item.path, clean) }, "Renamed to $clean", "Couldn't rename")
    }

    fun newFolder(name: String) {
        val clean = name.trim()
        if (clean.isEmpty() || clean.contains('/')) return
        launchOp({ FileRepository.mkdir(_ui.value.path, clean) }, "Created $clean", "Couldn't create folder")
    }

    private fun launchOp(op: suspend () -> Boolean, ok: String, fail: String) {
        viewModelScope.launch {
            val success = op()
            _ui.update { it.copy(message = if (success) ok else fail) }
            refresh()
        }
    }

    fun installApk(item: FileItem) {
        viewModelScope.launch {
            _ui.update { it.copy(message = "Installing ${item.name}…") }
            val msg = when (val r = ApkInstaller.install(getApplication(), item.path)) {
                ApkInstaller.Result.Installed -> "Installed ${item.name}"
                ApkInstaller.Result.HandedToSystem -> "Opened installer"
                is ApkInstaller.Result.Failed -> r.message
            }
            _ui.update { it.copy(message = msg) }
        }
    }

    fun showMessage(msg: String) = _ui.update { it.copy(message = msg) }

    fun messageShown() = _ui.update { it.copy(message = null) }

    // ---------- updates ----------

    fun setAutoUpdate(enabled: Boolean) {
        prefs.edit().putBoolean("autoUpdate", enabled).apply()
        _ui.update { it.copy(autoUpdate = enabled) }
    }

    fun checkForUpdate(silent: Boolean = false) {
        if (!silent) _ui.update { it.copy(update = UpdateState.Checking) }
        viewModelScope.launch {
            GitHubUpdater.checkForUpdate()
                .onSuccess { release ->
                    _ui.update {
                        it.copy(
                            update = when {
                                release != null -> UpdateState.Available(release)
                                silent -> UpdateState.Idle
                                else -> UpdateState.UpToDate
                            }
                        )
                    }
                }
                .onFailure { e ->
                    if (!silent) _ui.update { it.copy(update = UpdateState.Error(e.message ?: "Update check failed")) }
                }
        }
    }

    fun downloadAndInstall(release: ReleaseInfo) {
        _ui.update { it.copy(update = UpdateState.Downloading(release, 0f)) }
        viewModelScope.launch {
            GitHubUpdater.download(getApplication(), release) { p ->
                _ui.update { it.copy(update = UpdateState.Downloading(release, p)) }
            }.onSuccess { file ->
                _ui.update { it.copy(update = UpdateState.Idle, message = "Installing update…") }
                when (val r = ApkInstaller.install(getApplication(), file.absolutePath)) {
                    is ApkInstaller.Result.Failed -> _ui.update { it.copy(update = UpdateState.Error(r.message)) }
                    else -> Unit
                }
            }.onFailure { e ->
                _ui.update { it.copy(update = UpdateState.Error(e.message ?: "Download failed")) }
            }
        }
    }

    fun dismissUpdate() = _ui.update { it.copy(update = UpdateState.Idle) }
}

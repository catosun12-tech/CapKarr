package com.capkarr.filemanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.capkarr.filemanager.BuildConfig
import com.capkarr.filemanager.files.FileItem
import com.capkarr.filemanager.files.FileRepository
import com.capkarr.filemanager.files.SortMode
import com.capkarr.filemanager.shizuku.ShizukuManager
import com.capkarr.filemanager.shizuku.ShizukuState
import com.capkarr.filemanager.update.GitHubUpdater
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Place(val label: String, val path: String, val icon: ImageVector)

private sealed interface DialogState {
    data object None : DialogState
    data object NewFolder : DialogState
    data class Rename(val item: FileItem) : DialogState
    data class Delete(val item: FileItem) : DialogState
    data object Settings : DialogState
}

@Composable
fun FileManagerScreen(
    vm: FileManagerViewModel,
    onOpenFile: (FileItem) -> Unit,
    onGrantStorage: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onExit: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<DialogState>(DialogState.None) }

    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }

    BackHandler {
        if (!vm.goUp()) onExit()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Row(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Sidebar(
                currentPath = ui.path,
                shizuku = shizuku,
                onNavigate = vm::open,
                onShizuku = { ShizukuManager.requestAccess() },
                onSettings = { dialog = DialogState.Settings },
                onCheckUpdate = { vm.checkForUpdate() },
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 8.dp, end = 16.dp, top = 12.dp)
            ) {
                Toolbar(
                    ui = ui,
                    onUp = { vm.goUp() },
                    onNavigate = vm::open,
                    onRefresh = vm::refresh,
                    onNewFolder = { dialog = DialogState.NewFolder },
                    onPaste = vm::paste,
                    onClearClipboard = vm::clearClipboard,
                    onToggleHidden = vm::toggleHidden,
                    onSort = vm::setSort,
                )
                Spacer(Modifier.height(8.dp))

                if (!FileRepository.hasAllFilesAccess() && shizuku != ShizukuState.CONNECTED) {
                    Banner(
                        text = "CapKarr needs all-files access to manage your storage.",
                        action = "Grant access",
                        onAction = onGrantStorage,
                    )
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        ui.loading && ui.items.isEmpty() -> CircularProgressIndicator(
                            Modifier.align(Alignment.Center)
                        )
                        ui.error != null -> ErrorView(
                            message = ui.error!!,
                            showShizukuButton = shizuku != ShizukuState.CONNECTED,
                            onShizuku = { ShizukuManager.requestAccess() },
                            modifier = Modifier.align(Alignment.Center),
                        )
                        ui.items.isEmpty() -> Text(
                            "This folder is empty",
                            color = Muted,
                            modifier = Modifier.align(Alignment.Center),
                        )
                        else -> FileList(
                            files = ui.items,
                            onClick = { item ->
                                when {
                                    item.isDirectory -> vm.open(item.path)
                                    item.isApk -> vm.installApk(item)
                                    else -> onOpenFile(item)
                                }
                            },
                            onOpen = onOpenFile,
                            onInstall = vm::installApk,
                            onCopy = vm::copy,
                            onCut = vm::cut,
                            onRename = { dialog = DialogState.Rename(it) },
                            onDelete = { dialog = DialogState.Delete(it) },
                        )
                    }
                    if (ui.loading && ui.items.isNotEmpty()) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                    }
                }
            }
        }
    }

    when (val d = dialog) {
        DialogState.None -> Unit
        DialogState.NewFolder -> TextInputDialog(
            title = "New folder",
            initial = "",
            confirm = "Create",
            onConfirm = { vm.newFolder(it); dialog = DialogState.None },
            onDismiss = { dialog = DialogState.None },
        )
        is DialogState.Rename -> TextInputDialog(
            title = "Rename",
            initial = d.item.name,
            confirm = "Rename",
            onConfirm = { vm.rename(d.item, it); dialog = DialogState.None },
            onDismiss = { dialog = DialogState.None },
        )
        is DialogState.Delete -> AlertDialog(
            onDismissRequest = { dialog = DialogState.None },
            title = { Text("Delete ${d.item.name}?") },
            text = {
                Text(
                    if (d.item.isDirectory) "This folder and everything inside it will be removed for good."
                    else "This file will be removed for good."
                )
            },
            confirmButton = {
                Button(onClick = { vm.delete(d.item); dialog = DialogState.None }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { dialog = DialogState.None }) { Text("Cancel") } },
        )
        DialogState.Settings -> SettingsDialog(
            autoUpdate = ui.autoUpdate,
            onAutoUpdate = vm::setAutoUpdate,
            onCheck = { vm.checkForUpdate(); dialog = DialogState.None },
            onOpenRepo = { onOpenUrl("https://github.com/${GitHubUpdater.repo}") },
            onDismiss = { dialog = DialogState.None },
        )
    }

    UpdateDialog(
        state = ui.update,
        onDownload = vm::downloadAndInstall,
        onDismiss = vm::dismissUpdate,
        onOpenUrl = onOpenUrl,
    )
}

// ---------------------------------------------------------------- sidebar

@Composable
private fun Sidebar(
    currentPath: String,
    shizuku: ShizukuState,
    onNavigate: (String) -> Unit,
    onShizuku: () -> Unit,
    onSettings: () -> Unit,
    onCheckUpdate: () -> Unit,
) {
    val root = FileRepository.storageRoot
    val places = remember {
        listOf(
            Place("Internal storage", root, Icons.Filled.Home),
            Place("Download", "$root/Download", Icons.Filled.Download),
            Place("Oculus", "$root/Oculus", Icons.Filled.Videocam),
            Place("Movies", "$root/Movies", Icons.Filled.Movie),
            Place("Pictures", "$root/Pictures", Icons.Filled.Image),
            Place("Music", "$root/Music", Icons.Filled.MusicNote),
            Place("Documents", "$root/Documents", Icons.Filled.Description),
            Place("Android/data", "$root/Android/data", Icons.Filled.Lock),
            Place("Android/obb", "$root/Android/obb", Icons.Filled.SportsEsports),
        )
    }

    Column(
        Modifier
            .width(260.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            Icon(Icons.Filled.Folder, null, tint = Accent, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("CapKarr", style = MaterialTheme.typography.titleLarge)
                Text("v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = Muted)
            }
        }
        Spacer(Modifier.height(8.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            places.forEach { place ->
                val selected = currentPath == place.path
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) AccentDim.copy(alpha = 0.45f) else Color.Transparent)
                        .clickable { onNavigate(place.path) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                ) {
                    Icon(place.icon, null, tint = if (selected) Accent else Muted)
                    Spacer(Modifier.width(14.dp))
                    Text(place.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                }
            }
        }

        ShizukuCard(shizuku, onShizuku)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onCheckUpdate, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.SystemUpdate, null)
                Spacer(Modifier.width(6.dp))
                Text("Updates")
            }
            TextButton(onClick = onSettings, modifier = Modifier.weight(1f)) {
                Text("Settings")
            }
        }
    }
}

@Composable
private fun ShizukuCard(state: ShizukuState, onClick: () -> Unit) {
    val color = when (state) {
        ShizukuState.CONNECTED -> Good
        ShizukuState.CONNECTING, ShizukuState.NO_PERMISSION -> Warn
        else -> Bad
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Bolt, null, tint = color)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Shizuku", style = MaterialTheme.typography.labelLarge)
                Text(state.label, style = MaterialTheme.typography.labelMedium, color = color)
            }
        }
    }
}

// ---------------------------------------------------------------- toolbar

@Composable
private fun Toolbar(
    ui: UiState,
    onUp: () -> Unit,
    onNavigate: (String) -> Unit,
    onRefresh: () -> Unit,
    onNewFolder: () -> Unit,
    onPaste: () -> Unit,
    onClearClipboard: () -> Unit,
    onToggleHidden: () -> Unit,
    onSort: (SortMode) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        BigIconButton(Icons.Filled.ArrowUpward, "Up", onUp)
        Breadcrumbs(ui.path, onNavigate, Modifier.weight(1f))
        ui.clipboard?.let { clip ->
            Surface(color = AccentDim.copy(alpha = 0.4f), shape = RoundedCornerShape(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        (if (clip.move) "Move: " else "Copy: ") + clip.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(140.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    BigIconButton(Icons.Filled.ContentPaste, "Paste here", onPaste)
                    BigIconButton(Icons.Filled.Close, "Clear", onClearClipboard)
                }
            }
            Spacer(Modifier.width(4.dp))
        }
        BigIconButton(Icons.Filled.CreateNewFolder, "New folder", onNewFolder)
        BigIconButton(
            if (ui.showHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
            "Hidden files",
            onToggleHidden,
        )
        Box {
            var open by remember { mutableStateOf(false) }
            BigIconButton(Icons.Filled.FilterList, "Sort") { open = true }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                SortMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text((if (mode == ui.sortMode) "• " else "   ") + mode.label) },
                        onClick = { onSort(mode); open = false },
                    )
                }
            }
        }
        BigIconButton(Icons.Filled.Refresh, "Refresh", onRefresh)
    }
}

@Composable
private fun Breadcrumbs(path: String, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val root = FileRepository.storageRoot
    val crumbs = remember(path) {
        val list = mutableListOf<Pair<String, String>>()
        if (path.startsWith(root)) {
            list += "Storage" to root
            var acc = root
            path.removePrefix(root).split('/').filter { it.isNotEmpty() }.forEach {
                acc = "$acc/$it"
                list += it to acc
            }
        } else {
            var acc = ""
            list += "/" to "/"
            path.split('/').filter { it.isNotEmpty() }.forEach {
                acc = "$acc/$it"
                list += it to acc
            }
        }
        list
    }
    val state = rememberLazyListState()
    LaunchedEffect(crumbs.size) { state.scrollToItem((crumbs.size - 1).coerceAtLeast(0)) }
    LazyRow(
        state = state,
        modifier = modifier.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(crumbs) { index, (label, target) ->
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (index > 0) Icon(Icons.Filled.ChevronRight, null, tint = Muted)
            val last = index == crumbs.lastIndex
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = if (last) MaterialTheme.colorScheme.onBackground else Muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onNavigate(target) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            )
          }
        }
    }
}

@Composable
private fun BigIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(28.dp))
    }
}

// ---------------------------------------------------------------- file list

@Composable
private fun FileList(
    files: List<FileItem>,
    onClick: (FileItem) -> Unit,
    onOpen: (FileItem) -> Unit,
    onInstall: (FileItem) -> Unit,
    onCopy: (FileItem) -> Unit,
    onCut: (FileItem) -> Unit,
    onRename: (FileItem) -> Unit,
    onDelete: (FileItem) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(files, key = { it.path }) { item ->
            FileRow(item, onClick, onOpen, onInstall, onCopy, onCut, onRename, onDelete)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    item: FileItem,
    onClick: (FileItem) -> Unit,
    onOpen: (FileItem) -> Unit,
    onInstall: (FileItem) -> Unit,
    onCopy: (FileItem) -> Unit,
    onCut: (FileItem) -> Unit,
    onRename: (FileItem) -> Unit,
    onDelete: (FileItem) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .combinedClickable(
                    onClick = { onClick(item) },
                    onLongClick = { menu = true },
                )
                .padding(horizontal = 16.dp),
        ) {
            val (icon, tint) = iconFor(item)
            Icon(icon, null, tint = tint, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (item.isHidden) Muted else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    buildString {
                        if (!item.isDirectory) append(formatSize(item.size)).append("  •  ")
                        append(formatDate(item.lastModified))
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Muted,
                )
            }
            // A visible menu button: long-press is awkward with VR controllers.
            BigIconButton(Icons.Filled.MoreVert, "More") { menu = true }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (!item.isDirectory) {
                MenuItem("Open with…", Icons.Filled.OpenInNew) { menu = false; onOpen(item) }
            }
            if (item.isApk) {
                MenuItem("Install", Icons.Filled.Android) { menu = false; onInstall(item) }
            }
            MenuItem("Copy", Icons.Filled.ContentCopy) { menu = false; onCopy(item) }
            MenuItem("Cut", Icons.Filled.ContentCut) { menu = false; onCut(item) }
            MenuItem("Rename", Icons.Filled.Edit) { menu = false; onRename(item) }
            HorizontalDivider()
            MenuItem("Delete", Icons.Filled.Delete, Bad) { menu = false; onDelete(item) }
        }
    }
}

@Composable
private fun MenuItem(label: String, icon: ImageVector, tint: Color = Color.Unspecified, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = if (tint == Color.Unspecified) Color.Unspecified else tint) },
        leadingIcon = { Icon(icon, null, tint = if (tint == Color.Unspecified) Muted else tint) },
        onClick = onClick,
        modifier = Modifier.height(52.dp),
    )
}

private fun iconFor(item: FileItem): Pair<ImageVector, Color> {
    if (item.isDirectory) return Icons.Filled.Folder to Accent
    return when (item.extension) {
        "apk", "apks", "xapk" -> Icons.Filled.Android to Good
        "obb" -> Icons.Filled.SportsEsports to Warn
        "png", "jpg", "jpeg", "gif", "webp", "bmp", "heic" -> Icons.Filled.Image to Color(0xFFA78BFA)
        "mp4", "mkv", "webm", "mov", "avi", "m4v" -> Icons.Filled.Movie to Color(0xFFF472B6)
        "mp3", "wav", "flac", "ogg", "m4a", "aac" -> Icons.Filled.MusicNote to Color(0xFFFBBF24)
        "zip", "rar", "7z", "tar", "gz" -> Icons.Filled.Archive to Color(0xFFFB923C)
        else -> Icons.Filled.Description to Muted
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var i = 0
    while (value >= 1024 && i < units.lastIndex) {
        value /= 1024
        i++
    }
    return String.format(Locale.US, "%.1f %s", value, units[i])
}

private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
private fun formatDate(ms: Long): String = if (ms <= 0) "" else dateFormat.format(Date(ms))

// ---------------------------------------------------------------- misc views

@Composable
private fun Banner(text: String, action: String, onAction: () -> Unit) {
    Surface(
        color = Warn.copy(alpha = 0.15f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, modifier = Modifier.weight(1f), color = Warn)
            Button(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun ErrorView(
    message: String,
    showShizukuButton: Boolean,
    onShizuku: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Lock, null, tint = Warn, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge)
        if (showShizukuButton) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onShizuku) { Text("Connect Shizuku") }
        }
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { Button(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SettingsDialog(
    autoUpdate: Boolean,
    onAutoUpdate: (Boolean) -> Unit,
    onCheck: () -> Unit,
    onOpenRepo: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Check for updates on launch")
                        Text(
                            "From github.com/${GitHubUpdater.repo}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Muted,
                        )
                    }
                    Switch(checked = autoUpdate, onCheckedChange = onAutoUpdate)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.BUILD_NUMBER})",
                    style = MaterialTheme.typography.labelMedium,
                    color = Muted,
                )
            }
        },
        confirmButton = { Button(onClick = onCheck) { Text("Check now") } },
        dismissButton = { TextButton(onClick = onOpenRepo) { Text("Open GitHub") } },
    )
}

@Composable
private fun UpdateDialog(
    state: UpdateState,
    onDownload: (com.capkarr.filemanager.update.ReleaseInfo) -> Unit,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    when (state) {
        UpdateState.Idle -> Unit
        UpdateState.Checking -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Checking GitHub…") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = {},
        )
        UpdateState.UpToDate -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("You're up to date") },
            text = { Text("CapKarr ${BuildConfig.VERSION_NAME} is the latest release.") },
            confirmButton = { Button(onClick = onDismiss) { Text("OK") } },
        )
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Update available: ${state.release.tag}") },
            text = {
                Column(Modifier.height(240.dp).verticalScroll(rememberScrollState())) {
                    Text(state.release.notes, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { Button(onClick = { onDownload(state.release) }) { Text("Update now") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { onOpenUrl(state.release.pageUrl) }) { Text("View on GitHub") }
                    TextButton(onClick = onDismiss) { Text("Later") }
                }
            },
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Downloading ${state.release.tag}") },
            text = {
                Column {
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("${(state.progress * 100).toInt()}%", color = Muted)
                }
            },
            confirmButton = {},
        )
        is UpdateState.Error -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Update problem") },
            text = { Text(state.message) },
            confirmButton = { Button(onClick = onDismiss) { Text("OK") } },
        )
    }
}

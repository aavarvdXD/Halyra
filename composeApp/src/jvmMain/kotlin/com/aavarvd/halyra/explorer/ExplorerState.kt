package com.aavarvd.explorer

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import com.aavarvd.halyra.explorer.FileEntry
import com.aavarvd.halyra.explorer.copyRecursive
import com.aavarvd.halyra.explorer.deleteRecursive
import com.aavarvd.halyra.explorer.movePath
import com.aavarvd.halyra.explorer.moveToTrash
import com.aavarvd.halyra.explorer.openWithSystem
import com.aavarvd.halyra.explorer.readDir
import com.aavarvd.halyra.explorer.typeLabel
import com.aavarvd.halyra.explorer.uniqueTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.math.min
import kotlin.math.max

enum class SortKey { NAME, MODIFIED, TYPE, SIZE }
enum class ViewMode { LIST, GRID }

data class Place(val label: String, val path: Path, val icon: ImageVector)
data class Clip(val paths: List<Path>, val cut: Boolean)

data class MenuItemSpec(
    val label: String,
    val icon: ImageVector? = null,
    val shortcut: String = "",
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val action: () -> Unit,
)

data class MenuSpec(val at: IntOffset, val items: List<MenuItemSpec?>)
data class ConfirmSpec(val title: String, val body: String, val confirmLabel: String, val onConfirm: () -> Unit)

class ExplorerState(private val scope: CoroutineScope, initialDirectory: Path? = null) {
    private val isWindows = System.getProperty("os.name").lowercase().startsWith("windows")
    val home: Path = Paths.get(System.getProperty("user.home"))

    val places: List<Place> = buildList {
        add(Place("Home", home, Icons.Filled.Home))
        listOf(
            "Desktop" to Icons.Filled.DesktopWindows,
            "Documents" to Icons.Filled.Description,
            "Downloads" to Icons.Filled.Download,
            "Pictures" to Icons.Filled.Image,
            "Music" to Icons.Filled.MusicNote,
            "Videos" to Icons.Filled.Movie,
        ).forEach { (name, icon) ->
            val p = home.resolve(name)
            if (Files.isDirectory(p)) add(Place(name, p, icon))
        }
    }

    val roots: List<Path> = buildList {
        addAll(FileSystems.getDefault().rootDirectories)
        if (!isWindows) {
            val user = System.getProperty("user.name")
            for (base in listOf("/media/$user", "/run/media/$user", "/mnt")) {
                val bp = Paths.get(base)
                if (Files.isDirectory(bp))
                    runCatching { Files.newDirectoryStream(bp).use { ds -> ds.filter { Files.isDirectory(it) }.forEach { add(it) } } }
            }
        }
    }

    var current by mutableStateOf<Path>(initialDirectory ?: home)
    val backStack = mutableStateListOf<Path>()
    val forwardStack = mutableStateListOf<Path>()
    var entries by mutableStateOf<List<FileEntry>>(emptyList())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var selection by mutableStateOf<Set<Path>>(emptySet())
    var showHidden by mutableStateOf(false)
    var viewMode by mutableStateOf(ViewMode.LIST)
    var sortKey by mutableStateOf(SortKey.NAME)
    var sortAsc by mutableStateOf(true)
    var filter by mutableStateOf("")
    var clip by mutableStateOf<Clip?>(null)
    var renaming by mutableStateOf<Path?>(null)
    var menu by mutableStateOf<MenuSpec?>(null)
    var confirm by mutableStateOf<ConfirmSpec?>(null)
    var message by mutableStateOf("")
    var refreshTick by mutableIntStateOf(0)
    var pathEditing by mutableStateOf(false)
    var searchFocused by mutableStateOf(false)
    var scrollTo by mutableStateOf<Path?>(null)
    var onFileSelected: ((Path) -> Unit)? = null

    var gridColumns = 1
    var pointer = IntOffset.Zero
    val rootFocus = FocusRequester()
    val searchFocus = FocusRequester()
    private var anchor: Path? = null
    private var lastClickPath: Path? = null
    private var lastClickTime = 0L
    private var toastJob: Job? = null
    private var loadedDir: Path? = null

    val visible: List<FileEntry> by derivedStateOf {
        val q = filter.trim()
        val base = if (q.isEmpty()) entries else entries.filter { it.name.contains(q, ignoreCase = true) }
        val nameCmp = compareBy<FileEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
        val primary: Comparator<FileEntry> = when (sortKey) {
            SortKey.NAME -> nameCmp
            SortKey.MODIFIED -> compareBy<FileEntry> { it.modified }
            SortKey.TYPE -> compareBy<FileEntry> { it.typeLabel().lowercase() }
            SortKey.SIZE -> compareBy<FileEntry> { it.size }
        }
        val directed = if (sortAsc) primary else primary.reversed()
        base.sortedWith(compareByDescending<FileEntry> { it.isDir }.then(directed).then(nameCmp))
    }

    val selectedEntries: List<FileEntry> get() = entries.filter { it.path in selection }

    fun focusRoot() { runCatching { rootFocus.requestFocus() } }

    suspend fun load() {
        val dir = current
        if (loadedDir != dir) loading = true
        val result = withContext(Dispatchers.IO) { runCatching { readDir(dir, showHidden) } }
        result.onSuccess { list ->
            entries = list
            error = null
            if (selection.isNotEmpty()) {
                val paths = list.mapTo(HashSet()) { it.path }
                selection = selection.filterTo(HashSet()) { it in paths }
            }
        }.onFailure { t ->
            entries = emptyList()
            error = when (t) {
                is AccessDeniedException -> "Permission Denied"
                is NoSuchFileException -> "This folder no longer exists"
                else -> t.message ?: "Can't read this folder"
            }
        }
        loadedDir = dir
        loading = false
    }

    fun refresh() { refreshTick++ }

    fun navigate(p: Path, record: Boolean = true) {
        val target = try {
            p.toAbsolutePath().normalize()
        } catch (_: Exception) {
            toast("Invalid path")
            return
        }
        if (!Files.isDirectory(target)) {
            openExternal(target)
            return
        }
        if (target != current && record) {
            backStack.add(current)
            forwardStack.clear()
        }
        switchTo(target)
    }

    private fun switchTo(t: Path) {
        current = t
        selection = emptySet()
        anchor = null
        renaming = null
        filter = ""
        scrollTo = null
        menu = null
        error = null
    }

    fun goBack() {
        if (backStack.isEmpty()) return
        forwardStack.add(current)
        switchTo(backStack.removeAt(backStack.lastIndex))
    }

    fun goForward() {
        if (forwardStack.isEmpty()) return
        backStack.add(current)
        switchTo(forwardStack.removeAt(forwardStack.lastIndex))
    }

    fun goUp() { current.parent?.let { navigate(it) } }

    fun goToText(raw: String) {
        var t = raw.trim().trim('"')
        if (t.isEmpty()) return
        if (t == "~" || t.startsWith("~/") || t.startsWith("~\\")) t = home.toString() + t.substring(1)
        try {
            navigate(Paths.get(t))
        } catch (_: InvalidPathException) {
            toast("Invalid path")
        }
    }

    fun sortBy(key: SortKey) {
        if (sortKey == key)
            sortAsc = !sortAsc
        else {
            sortKey = key
            sortAsc = key == SortKey.NAME || key == SortKey.TYPE
        }
    }

    fun open(e: FileEntry) {
        if (e.isDir) navigate(e.path) else openExternal(e.path)
    }

    fun openSelection() {
        val sel = selectedEntries
        if (sel.size == 1) open(sel[0]) else sel.filter { !it.isDir }.take(8).forEach { openExternal(it.path) }
    }

    fun openExternal(p: Path) {
        scope.launch(Dispatchers.IO) {
            if (!openWithSystem(p)) toast("No application available to open ${p.fileName}")
        }
    }

    fun toast(msg: String) {
        message = msg
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(4000)
            message = ""
        }
    }

    private fun describe(count: Int, first: Path): String = if (count == 1) "\"${first.fileName}\"" else "$count items"

    fun onEntryPress(e: FileEntry, secondary: Boolean, ctrl: Boolean, shift: Boolean) {
        if (renaming == e.path) return
        focusRoot()
        menu = null
        if (secondary) {
            if (e.path !in selection) {
                selection = setOf(e.path)
                anchor = e.path
            }
            openEntryMenu()
            return
        }
        val list = visible
        when {
            shift && anchor != null -> {
                val a = list.indexOfFirst { it.path == anchor }
                val b = list.indexOfFirst { it.path == e.path }
                if (a >= 0 && b >= 0) {
                    val range = list.subList(min(a, b), max(a, b) + 1).map { it.path }.toSet()
                    selection = if (ctrl) selection + range else range
                }
            }
            ctrl -> {
                selection = if (e.path in selection) selection - e.path else selection + e.path
            }
            else -> {
                val now = System.currentTimeMillis()
                if (lastClickPath == e.path && now - lastClickTime < 450) {
                    lastClickTime = 0
                    if (!e.isDir && onFileSelected != null) onFileSelected?.invoke(e.path) else open(e)
                    return
                }
                selection = setOf(e.path)
                anchor = e.path
                lastClickPath = e.path
                lastClickTime = now
            }
        }
    }

    fun onBackgroundPress(secondary: Boolean) {
        focusRoot()
        menu = null
        if (secondary)
            openBackgroundMenu()
        else {
            selection = emptySet()
            anchor = null
        }
    }

    fun copySelection(cut: Boolean) {
        val paths = selectedEntries.map { it.path }
        if (paths.isEmpty()) return
        clip = Clip(paths, cut)
        toast((if (cut) "Cut" else "Copied") + describe(paths.size, paths.first()))
    }

    fun copyPathText() {
        val text = selectedEntries.joinToString("\n") { it.path.toString() }
        if (text.isEmpty()) return
        runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null) }
        toast("Path copied")
    }

    fun paste(dest: Path = current) {
        val c = clip ?: return
        scope.launch(Dispatchers.IO) {
            val done = ArrayList<Path>()
            for (src in c.paths) {
                try {
                    if (!Files.exists(src, LinkOption.NOFOLLOW_LINKS)) continue
                    if (Files.isDirectory(src) && dest.startsWith(src)) {
                        toast("Can't copy a folder into itself")
                        continue
                    }
                    val name = src.fileName.toString()
                    if (c.cut) {
                        if (src.parent == dest) continue
                        val t = if (Files.exists(dest.resolve(name), LinkOption.NOFOLLOW_LINKS)) {
                            uniqueTarget(dest, name)
                        } else {
                            dest.resolve(name)
                        }
                        movePath(src, t)
                        done.add(t)
                    } else {
                        val t = uniqueTarget(dest, name)
                        copyRecursive(src, t)
                        done.add(t)
                    }
                } catch (e: Exception) {
                    toast("Failed: ${src.fileName} (${e.message})")
                }
            }
            if (c.cut) clip = null
            if (done.isNotEmpty() && dest == current) {
                selection = done.toSet()
                anchor = done.last()
                scrollTo = done.last()
            }
            refreshTick++
        }
    }

    private fun create(folder: Boolean) {
        val dir = current
        scope.launch(Dispatchers.IO) {
            try {
                val p = uniqueTarget(dir, if (folder) "New Folder" else "New TXT File", copy = false)
                if (folder) Files.createDirectory(p) else Files.createFile(p)
                selection = setOf(p)
                anchor = p
                renaming = p
                scrollTo = p
                refreshTick++
            } catch (e: Exception) {
                toast("Couldn't create ${e.message}")
            }
        }
    }

    fun newFolder() = create(true)
    fun newFile() = create (false)

    fun startRename() {
        val e = selectedEntries.singleOrNull() ?: return
        renaming = e.path
        scrollTo = e.path
    }

    fun cancelRename() {
        renaming = null
        focusRoot()
    }

    fun commitRename(e: FileEntry, newName: String) {
        if (renaming != e.path) return
        renaming = null
        focusRoot()
        val n = newName.trim()
        if (n.isEmpty() || n == e.name) return
        if (n.contains('/') || n.contains('\\') || n == "." || n == "..") {
            toast("Invalid name")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                val t = e.path.resolveSibling(n)
                if (Files.exists(t, LinkOption.NOFOLLOW_LINKS) && !Files.isSameFile(e.path, t)) {
                    toast("\"$n\" already exists")
                    return@launch
                }
                Files.move(e.path, t)
                selection = setOf(t)
                anchor = t
                refreshTick++
            } catch (ex: Exception) {
                toast("Rename failed: ${ex.message}")
            }
        }
    }

    fun deleteSelection(permanent: Boolean) {
        val targets = selectedEntries.map { it.path }
        if (targets.isEmpty()) return
        if (permanent) {
            confirmPermanent(targets, "")
            return
        }
        scope.launch(Dispatchers.IO) {
            val failed = targets.filter { !moveToTrash(it) }
            if (failed.isNotEmpty()) confirmPermanent(failed, "The Trash isn't available here")
            refreshTick++
        }
    }

    private fun confirmPermanent(targets: List<Path>, prefix: String) {
        confirm = ConfirmSpec(
            title = "Delete permanently?",
            body = prefix + describe(targets.size, targets.first()).replaceFirstChar { it.uppercase() } + " will be deleted forever, this can't be undone",
            confirmLabel = "Delete"
        ) {
            scope.launch(Dispatchers.IO) {
                for (t in targets) {
                    try {
                        deleteRecursive(t)
                    } catch (e: Exception) {
                        toast("Couldn't delete ${t.fileName}: ${e.message}")
                    }
                }
                refreshTick++
            }
        }
    }

    private fun move(delta: Int) {
        val list = visible
        if (list.isEmpty()) return
        val base = list.indexOfFirst { it.path == anchor }.takeIf { it >= 0 }
            ?: list.indexOfLast { it.path in selection }
        val next = if (base < 0) (if (delta > 0) 0 else list.lastIndex) else (base + delta).coerceIn(0, list.lastIndex)
        val p = list[next].path
        selection = setOf(p)
        anchor = p
        scrollTo = p
    }

    private fun openBackgroundMenu() {
        menu = MenuSpec(
            pointer,
            listOf(
                MenuItemSpec("New folder", Icons.Filled.CreateNewFolder, "Ctrl+Shift+N") { newFolder() },
                MenuItemSpec("New file", Icons.Filled.NoteAdd) { newFile() },
                null,
                MenuItemSpec(
                    if (showHidden) "Hide hidden files" else "Show hidden files",
                    Icons.Filled.Visibility, "Ctrl+H"
                ) { showHidden = !showHidden },
                MenuItemSpec("Refresh", Icons.Filled.Refresh, "F5") { refresh() }
            )
        )
    }

    private fun openEntryMenu() {
        val sel = selectedEntries
        val one = sel.size == 1
        menu = MenuSpec(
            pointer,
            listOf(
                MenuItemSpec("Open", Icons.Filled.OpenInNew, "Enter") { openSelection() },
                null,
                MenuItemSpec("Cut", Icons.Filled.ContentCut, "Ctrl+X") { copySelection(true) },
                MenuItemSpec("Copy", Icons.Filled.ContentCopy, "Ctrl+C") { copySelection(false) },
                MenuItemSpec(
                    "Paste into folder", Icons.Filled.ContentPaste, "Ctrl+V",
                    enabled = clip != null && one && sel[0].isDir,
                ) { paste(sel[0].path) },
                MenuItemSpec("Copy path", Icons.Filled.Link) { copyPathText() },
                null,
                MenuItemSpec("Rename", Icons.Filled.DriveFileRenameOutline, "F2", enabled = one) { startRename() },
                MenuItemSpec("Delete", Icons.Filled.Delete, "Del", danger = true) { deleteSelection(false) },
            ),
        )
    }

    fun onKey(ev: KeyEvent): Boolean {
        if (ev.type != KeyEventType.KeyDown) return false
        val c = confirm
        if (c != null)
            return when (ev.key) {
                Key.Escape -> { confirm = null; true }
                Key.Enter, Key.NumPadEnter -> { confirm = null; c.onConfirm(); true }
                else -> true
            }

        if (renaming != null || pathEditing || searchFocused || menu != null) return false

        val ctrl = ev.isCtrlPressed || ev.isMetaPressed
        val shift = ev.isShiftPressed
        val alt = ev.isAltPressed
        val k = ev.key
        val grid = viewMode == ViewMode.GRID
        return when {
            ctrl && k == Key.C -> { copySelection(false); true }
            ctrl && k == Key.X -> { copySelection(true); true }
            ctrl && k == Key.V -> { paste(); true }
            ctrl && k == Key.A -> { selection = visible.map { it.path }.toSet(); true }
            ctrl && k == Key.L -> { pathEditing = true; true }
            ctrl && k == Key.F -> { runCatching { searchFocus.requestFocus() }; true }
            ctrl && k == Key.H -> { showHidden = !showHidden; true }
            ctrl && shift && k == Key.N -> { newFolder(); true }
            alt && k == Key.DirectionLeft -> { goBack(); true }
            alt && k == Key.DirectionRight -> { goForward(); true }
            alt && k == Key.DirectionUp -> { goUp(); true }
            k == Key.F2 -> { startRename(); true }
            k == Key.F5 -> { refresh(); true }
            k == Key.Delete -> { deleteSelection(shift); true }
            k == Key.Backspace -> { goUp(); true }
            k == Key.Enter || k == Key.NumPadEnter -> { openSelection(); true }
            k == Key.Escape -> { selection = emptySet(); true }
            k == Key.DirectionDown -> { move(if (grid) gridColumns else 1); true }
            k == Key.DirectionUp -> { move(if (grid) -gridColumns else -1); true }
            k == Key.DirectionRight && grid -> { move(1); true }
            k == Key.DirectionLeft && grid -> { move(-1); true }
            else -> false
        }
    }
}
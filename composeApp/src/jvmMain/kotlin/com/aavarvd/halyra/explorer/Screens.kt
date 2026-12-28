@file:OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)

package com.aavarvd.halyra.explorer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.aavarvd.explorer.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardWatchEventKinds
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

private val DATE_W = 160.dp
private val TYPE_W = 110.dp
private val SIZE_W = 80.dp

enum class ExplorerPickerMode { OPEN_FILE, SELECT_FOLDER, SAVE_FILE }

@Composable
fun App(s: ExplorerState, modifier: Modifier = Modifier) {
    LaunchedEffect(s.current, s.refreshTick, s.showHidden) { s.load() }
    LaunchedEffect(s.current) { watchDirectory(s, s.current) }
    LaunchedEffect(Unit) { s.focusRoot() }

    Box(
        modifier
            .fillMaxSize()
            .background(Theme.bg)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        ev.changes.firstOrNull()?.let {
                            s.pointer = IntOffset(it.position.x.roundToInt(), it.position.y.roundToInt())
                        }
                    }
                }
            }
            .onKeyEvent { s.onKey(it) }
            .focusRequester(s.rootFocus)
            .focusable(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Toolbar(s)
            HDivider()
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Sidebar(s, Modifier.width(220.dp).fillMaxHeight())
                Box(Modifier.width(1.dp).fillMaxHeight().background(Theme.border))
                Content(s, Modifier.weight(1f).fillMaxHeight())
            }
            HDivider()
            StatusBar(s)
        }

        s.menu?.let { spec -> MenuPopup(spec) { s.menu = null } }
        s.confirm?.let { spec -> ConfirmDialog(spec) { s.confirm = null } }
    }
}

@Composable
fun ExplorerPickerDialog(
    mode: ExplorerPickerMode,
    initialDirectory: Path?,
    suggestedName: String = "",
    onDismissRequest: () -> Unit,
    onSelected: (Path) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val home = remember { Paths.get(System.getProperty("user.home")) }
    val startDirectory = remember(initialDirectory, home) {
        initialDirectory?.takeIf { Files.isDirectory(it) } ?: home
    }
    val state = remember(scope, startDirectory) { ExplorerState(scope, startDirectory) }
    var fileName by remember(suggestedName) { mutableStateOf(suggestedName) }
    state.onFileSelected = if (mode == ExplorerPickerMode.OPEN_FILE) onSelected else null

    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = when (mode) {
            ExplorerPickerMode.OPEN_FILE -> "Open File"
            ExplorerPickerMode.SELECT_FOLDER -> "Select Project Folder"
            ExplorerPickerMode.SAVE_FILE -> "Save File As"
        },
        state = rememberDialogState(width = 1080.dp, height = 720.dp),
        resizable = true,
    ) {
        Column(Modifier.fillMaxSize().background(Theme.bg)) {
            App(state, Modifier.weight(1f))
            if (mode == ExplorerPickerMode.SAVE_FILE) {
                Row(
                    Modifier.fillMaxWidth().background(Theme.panel).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt("File name", color = Theme.textDim)
                    Spacer(Modifier.width(12.dp))
                    BasicTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Theme.text, fontSize = 13.sp),
                        cursorBrush = SolidColor(Theme.accent),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Theme.bg)
                            .border(1.dp, Theme.border, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Theme.panel).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PickerActionButton("Cancel", onClick = onDismissRequest)
                Spacer(Modifier.width(8.dp))
                when (mode) {
                    ExplorerPickerMode.OPEN_FILE -> {
                        val file = state.selectedEntries.singleOrNull()?.takeIf { !it.isDir }?.path
                        PickerActionButton("Open", enabled = file != null) {
                            file?.let(onSelected)
                        }
                    }
                    ExplorerPickerMode.SELECT_FOLDER -> PickerActionButton("Select Folder") {
                        onSelected(state.current)
                    }
                    ExplorerPickerMode.SAVE_FILE -> PickerActionButton("Save", enabled = fileName.isNotBlank()) {
                        runCatching { state.current.resolve(fileName.trim()).normalize() }
                            .getOrNull()
                            ?.let(onSelected)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerActionButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .clip(shape)
            .background(if (enabled) Theme.selection else Theme.bg)
            .border(1.dp, Theme.border, shape)
            .plainClickable(enabled, onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Txt(label, color = if (enabled) Theme.text else Theme.textFaint)
    }
}

@Composable
private fun HDivider() { Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.border)) }

private suspend fun watchDirectory(s: ExplorerState, dir: Path) {
    withContext(Dispatchers.IO) {
        val ws = runCatching { FileSystems.getDefault().newWatchService() }.getOrNull() ?: return@withContext
        try {
            dir.register(
                ws,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_DELETE,
                StandardWatchEventKinds.ENTRY_MODIFY,
            )
            while (isActive) {
                val k = ws.poll(500, TimeUnit.MILLISECONDS) ?: continue
                k.pollEvents()
                k.reset()
                delay(200)
                ws.poll()?.let { extra ->
                    extra.pollEvents()
                    extra.reset()
                }
                s.refreshTick++
            }
        } catch (_: Exception) {
        } finally {
            runCatching { ws.close() }
        }
    }
}

@Composable
private fun Toolbar(s: ExplorerState) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).background(Theme.panel).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ToolButton(Icons.AutoMirrored.Filled.ArrowBack, "Back (Alt+Left)", enabled = s.backStack.isNotEmpty()) { s.goBack() }
        ToolButton(Icons.AutoMirrored.Filled.ArrowForward, "Forward (Alt+Right)", enabled = s.forwardStack.isNotEmpty()) { s.goForward() }
        ToolButton(Icons.Filled.ArrowUpward, "Up (Backspace)", enabled = s.current.parent != null) { s.goUp() }
        ToolButton(Icons.Filled.Refresh, "Refresh (F5)") { s.refresh() }
        Spacer(Modifier.width(8.dp))
        PathBar(s, Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        SearchBox(s, Modifier.width(220.dp))
        Spacer(Modifier.width(4.dp))
        ToolButton(
            if (s.showHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
            "Hidden files (Ctrl+H)",
            active = s.showHidden,
        ) { s.showHidden = !s.showHidden }
    }
}

@Composable
private fun PathBar(s: ExplorerState, modifier: Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .height(30.dp)
            .clip(shape)
            .background(Theme.bg)
            .border(1.dp, if (s.pathEditing) Theme.accent else Theme.border, shape),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (s.pathEditing) PathEditor(s) else Crumbs(s)
    }
}

@Composable
private fun Crumbs(s: ExplorerState) {
    val crumbs = remember(s.current) { crumbsOf(s.current) }
    val sc = rememberScrollState()
    LaunchedEffect(crumbs) { snapshotFlow { sc.maxValue }.collect { sc.scrollTo(it) } }
    Box(Modifier.fillMaxSize().plainClickable { s.pathEditing = true }, contentAlignment = Alignment.CenterStart) {
        Row(Modifier.horizontalScroll(sc).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            crumbs.forEachIndexed { i, (label, path) ->
                if (i > 0) Ico(Icons.Filled.ChevronRight, Theme.textFaint, 14.dp)
                Crumb(label, last = i == crumbs.lastIndex) { s.navigate(path) }
            }
        }
    }
}

@Composable
private fun Crumb(label: String, last: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Box(
        Modifier
            .height(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (hovered) Theme.hoverStrong else Color.Transparent)
            .hoverable(src)
            .plainClickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(label, color = if (last) Theme.text else Theme.textDim, weight = if (last) FontWeight.Medium else FontWeight.Normal)
    }
}

@Composable
private fun PathEditor(s: ExplorerState) {
    val initial = s.current.toString()
    var tf by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val fr = remember { FocusRequester() }
    val seenFocus = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { fr.requestFocus() }
    BasicTextField(
        value = tf,
        onValueChange = { tf = it },
        singleLine = true,
        textStyle = TextStyle(color = Theme.text, fontSize = 13.sp),
        cursorBrush = SolidColor(Theme.accent),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .focusRequester(fr)
            .onFocusChanged { st ->
                if (st.isFocused) seenFocus.value = true
                else if (seenFocus.value) s.pathEditing = false
            }
            .onKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (ev.key) {
                    Key.Enter, Key.NumPadEnter -> {
                        s.pathEditing = false
                        s.goToText(tf.text)
                        s.focusRoot()
                        true
                    }
                    Key.Escape -> {
                        s.pathEditing = false
                        s.focusRoot()
                        true
                    }
                    else -> false
                }
            },
    )
}

@Composable
private fun SearchBox(s: ExplorerState, modifier: Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier
            .height(30.dp)
            .clip(shape)
            .background(Theme.bg)
            .border(1.dp, if (s.searchFocused) Theme.accent else Theme.border, shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(Icons.Filled.Search, Theme.textDim, 16.dp)
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (s.filter.isEmpty()) Txt("Filter this folder", color = Theme.textFaint)
            BasicTextField(
                value = s.filter,
                onValueChange = { s.filter = it },
                singleLine = true,
                textStyle = TextStyle(color = Theme.text, fontSize = 13.sp),
                cursorBrush = SolidColor(Theme.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(s.searchFocus)
                    .onFocusChanged { s.searchFocused = it.isFocused }
                    .onKeyEvent { ev ->
                        if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                        when (ev.key) {
                            Key.Escape -> {
                                s.filter = ""
                                s.focusRoot()
                                true
                            }
                            Key.Enter, Key.NumPadEnter, Key.DirectionDown -> {
                                s.focusRoot()
                                true
                            }
                            else -> false
                        }
                    },
            )
        }
        if (s.filter.isNotEmpty()) {
            Ico(
                Icons.Filled.Close, Theme.textDim, 14.dp,
                Modifier.pointerHoverIcon(PointerIcon.Hand).plainClickable { s.filter = "" },
            )
        }
    }
}

@Composable
private fun Sidebar(s: ExplorerState, modifier: Modifier) {
    Column(
        modifier
            .background(Theme.panel)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        SideLabel("PLACES")
        s.places.forEach { p -> SideItem(p.label, p.icon, s.current == p.path) { s.navigate(p.path) } }
        Spacer(Modifier.height(14.dp))
        SideLabel("DEVICES")
        s.roots.forEach { r -> DriveItem(r, s) }
    }
}

@Composable
private fun SideLabel(text: String) {
    Txt(
        text,
        Modifier.padding(start = 10.dp, top = 2.dp, bottom = 6.dp),
        color = Theme.textFaint, size = 11.sp, weight = FontWeight.SemiBold,
    )
}

@Composable
private fun SideItem(label: String, icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                when {
                    active -> Theme.selection
                    hovered -> Theme.hoverStrong
                    else -> Color.Transparent
                },
            )
            .hoverable(src)
            .pointerHoverIcon(PointerIcon.Hand)
            .plainClickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(icon, if (active) Theme.accentText else Theme.textDim, 18.dp)
        Spacer(Modifier.width(10.dp))
        Txt(label)
    }
}

@Composable
private fun DriveItem(root: Path, s: ExplorerState) {
    val space by produceState<Pair<Long, Long>?>(initialValue = null, key1 = root) {
        value = withContext(Dispatchers.IO) {
            runCatching { Files.getFileStore(root).let { it.totalSpace to it.usableSpace } }.getOrNull()
        }
    }
    Column {
        SideItem(driveLabel(root), Icons.Filled.Storage, s.current == root) { s.navigate(root) }
        space?.let { (total, free) ->
            if (total > 0) {
                val used = (1f - free.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                Column(Modifier.padding(start = 38.dp, end = 10.dp, bottom = 6.dp)) {
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Theme.border)) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(used)
                                .background(if (used > 0.9f) Theme.danger else Theme.accent),
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Txt("${humanSize(free)} free of ${humanSize(total)}", color = Theme.textFaint, size = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun Content(s: ExplorerState, modifier: Modifier) {
    Column(modifier.background(Theme.bg)) {
        if (s.viewMode == ViewMode.LIST) ListHeader(s)
        Box(Modifier.weight(1f).fillMaxWidth().backgroundPointer(s)) {
            val items = s.visible
            when {
                s.error != null -> Message(Icons.Filled.FolderOpen, s.error ?: "", Theme.danger)
                items.isEmpty() && !s.loading ->
                    Message(Icons.Filled.FolderOpen, if (s.filter.isNotBlank()) "No matches" else "This folder is empty", Theme.textDim)
                else -> key(s.current) {
                    if (s.viewMode == ViewMode.LIST) ListView(s, items) else GridView(s, items)
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Message(icon: ImageVector, text: String, color: Color) {
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        Ico(icon, Theme.textFaint, 48.dp)
        Spacer(Modifier.height(8.dp))
        Txt(text, color = color)
    }
}

private fun Modifier.backgroundPointer(s: ExplorerState): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val ev = awaitPointerEvent()
            if (ev.type == PointerEventType.Press && ev.changes.none { it.isConsumed }) {
                s.onBackgroundPress(ev.buttons.isSecondaryPressed)
            }
        }
    }
}

private fun Modifier.entryPointer(e: FileEntry, s: ExplorerState): Modifier = pointerInput(e) {
    awaitPointerEventScope {
        while (true) {
            val ev = awaitPointerEvent()
            if (ev.type == PointerEventType.Press && ev.changes.none { it.isConsumed }) {
                val m = ev.keyboardModifiers
                s.onEntryPress(e, ev.buttons.isSecondaryPressed, m.isCtrlPressed || m.isMetaPressed, m.isShiftPressed)
                ev.changes.forEach { it.consume() }
            }
        }
    }
}

@Composable
private fun ListHeader(s: ExplorerState) {
    Column {
        Row(
            Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderCell("Name", SortKey.NAME, s, Modifier.weight(1f).padding(start = 28.dp))
            HeaderCell("Date modified", SortKey.MODIFIED, s, Modifier.width(DATE_W))
            HeaderCell("Type", SortKey.TYPE, s, Modifier.width(TYPE_W))
            HeaderCell("Size", SortKey.SIZE, s, Modifier.width(SIZE_W), end = true)
        }
        HDivider()
    }
}

@Composable
private fun HeaderCell(label: String, key: SortKey, s: ExplorerState, modifier: Modifier, end: Boolean = false) {
    Row(
        modifier.fillMaxHeight().pointerHoverIcon(PointerIcon.Hand).plainClickable { s.sortBy(key) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (end) Arrangement.End else Arrangement.Start,
    ) {
        Txt(label, color = Theme.textDim, size = 12.sp, weight = FontWeight.Medium)
        if (s.sortKey == key) {
            Spacer(Modifier.width(4.dp))
            Ico(if (s.sortAsc) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward, Theme.textDim, 12.dp)
        }
    }
}

@Composable
private fun ListView(s: ExplorerState, items: List<FileEntry>) {
    val ls = rememberLazyListState()
    LaunchedEffect(s.scrollTo, items) {
        val p = s.scrollTo ?: return@LaunchedEffect
        val idx = items.indexOfFirst { it.path == p }
        if (idx >= 0) {
            ls.reveal(idx)
            s.scrollTo = null
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = ls,
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(items, key = { it.path.toString() }) { e -> ListRow(e, s) }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(ls),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(2.dp),
            style = scrollBarStyle(),
        )
    }
}

@Composable
private fun ListRow(e: FileEntry, s: ExplorerState) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val selected = e.path in s.selection
    val ic = iconFor(e)
    val clip = s.clip
    val cutting = clip != null && clip.cut && e.path in clip.paths
    Row(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                when {
                    selected -> Theme.selection
                    hovered -> Theme.hover
                    else -> Color.Transparent
                },
            )
            .hoverable(src)
            .entryPointer(e, s)
            .alpha(if (cutting) 0.5f else 1f)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(ic.icon, ic.tint, 18.dp)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (s.renaming == e.path) {
                RenameField(e, s, Modifier.fillMaxWidth())
            } else {
                Txt(e.name, color = if (e.hidden) Theme.textDim else Theme.text)
            }
        }
        Txt(fmtDate(e.modified), Modifier.width(DATE_W), color = Theme.textDim, size = 12.sp)
        Txt(e.typeLabel(), Modifier.width(TYPE_W), color = Theme.textDim, size = 12.sp)
        Txt(
            if (e.isDir) "" else humanSize(e.size),
            Modifier.width(SIZE_W), color = Theme.textDim, size = 12.sp, align = TextAlign.End,
        )
    }
}

@Composable
private fun GridView(s: ExplorerState, items: List<FileEntry>) {
    val gs = rememberLazyGridState()
    LaunchedEffect(s.scrollTo, items) {
        val p = s.scrollTo ?: return@LaunchedEffect
        val idx = items.indexOfFirst { it.path == p }
        if (idx >= 0) {
            gs.reveal(idx)
            s.scrollTo = null
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = max(1, ((maxWidth - 16.dp + 4.dp) / (110.dp + 4.dp)).toInt())
        SideEffect { s.gridColumns = cols }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(110.dp),
            state = gs,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(items, key = { it.path.toString() }) { e -> GridCell(e, s) }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(gs),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(2.dp),
            style = scrollBarStyle(),
        )
    }
}

@Composable
private fun GridCell(e: FileEntry, s: ExplorerState) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val selected = e.path in s.selection
    val ic = iconFor(e)
    val clip = s.clip
    val cutting = clip != null && clip.cut && e.path in clip.paths
    Column(
        Modifier
            .fillMaxWidth()
            .height(108.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> Theme.selection
                    hovered -> Theme.hover
                    else -> Color.Transparent
                },
            )
            .hoverable(src)
            .entryPointer(e, s)
            .alpha(if (cutting) 0.5f else 1f)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Ico(ic.icon, ic.tint, 48.dp)
        Spacer(Modifier.height(6.dp))
        if (s.renaming == e.path) {
            RenameField(e, s, Modifier.fillMaxWidth(), center = true)
        } else {
            Txt(
                e.name, Modifier.fillMaxWidth(),
                color = if (e.hidden) Theme.textDim else Theme.text,
                size = 12.sp, maxLines = 2, align = TextAlign.Center,
            )
        }
    }
}

// ---------- rename ----------

@Composable
private fun RenameField(e: FileEntry, s: ExplorerState, modifier: Modifier = Modifier, center: Boolean = false) {
    val dot = e.name.lastIndexOf('.')
    val selectEnd = if (!e.isDir && dot > 0) dot else e.name.length
    var tf by remember { mutableStateOf(TextFieldValue(e.name, TextRange(0, selectEnd))) }
    val fr = remember { FocusRequester() }
    val seenFocus = remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)
    LaunchedEffect(Unit) { fr.requestFocus() }
    BasicTextField(
        value = tf,
        onValueChange = { tf = it },
        singleLine = true,
        textStyle = TextStyle(
            color = Theme.text,
            fontSize = 13.sp,
            textAlign = if (center) TextAlign.Center else TextAlign.Start,
        ),
        cursorBrush = SolidColor(Theme.accent),
        modifier = modifier
            .clip(shape)
            .background(Theme.bg)
            .border(1.dp, Theme.accent, shape)
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .focusRequester(fr)
            .onFocusChanged { st ->
                if (st.isFocused) seenFocus.value = true
                else if (seenFocus.value) s.commitRename(e, tf.text)
            }
            .onKeyEvent { ev ->
                when {
                    ev.key == Key.Escape && ev.type == KeyEventType.KeyDown -> {
                        s.cancelRename()
                        true
                    }
                    ev.key == Key.Enter || ev.key == Key.NumPadEnter -> {
                        if (ev.type == KeyEventType.KeyDown) s.commitRename(e, tf.text)
                        true
                    }
                    else -> false
                }
            },
    )
}

// ---------- scrolling helpers ----------

private suspend fun LazyListState.reveal(idx: Int) {
    val vis = layoutInfo.visibleItemsInfo
    if (vis.isEmpty()) {
        scrollToItem(idx)
        return
    }
    val first = vis.first().index
    val last = vis.last().index
    if (idx <= first) scrollToItem(idx) else if (idx >= last) scrollToItem(max(0, idx - (vis.size - 2)))
}

private suspend fun LazyGridState.reveal(idx: Int) {
    val vis = layoutInfo.visibleItemsInfo
    if (vis.isEmpty()) {
        scrollToItem(idx)
        return
    }
    val first = vis.first().index
    val last = vis.last().index
    if (idx <= first) scrollToItem(idx) else if (idx >= last) scrollToItem(max(0, idx - (vis.size - 2)))
}

// =====================================================================
// Status bar
// =====================================================================

@Composable
private fun StatusBar(s: ExplorerState) {
    val vis = s.visible
    val sel = s.selectedEntries
    val left = buildString {
        append(if (s.loading) "Loading…" else "${vis.size} item${if (vis.size == 1) "" else "s"}")
        if (sel.isNotEmpty()) {
            append("   •   ${sel.size} selected")
            val bytes = sel.filter { !it.isDir }.sumOf { it.size }
            if (bytes > 0) append(" (${humanSize(bytes)})")
        }
    }
    Row(
        Modifier.fillMaxWidth().height(28.dp).background(Theme.panel).padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(left, color = Theme.textDim, size = 12.sp)
        Spacer(Modifier.weight(1f))
        if (s.message.isNotEmpty()) {
            Txt(s.message, color = Theme.accentText, size = 12.sp)
            Spacer(Modifier.width(12.dp))
        }
        ToolButton(
            Icons.AutoMirrored.Filled.ViewList, "List view",
            active = s.viewMode == ViewMode.LIST, box = 24.dp, iconSize = 15.dp,
        ) { s.viewMode = ViewMode.LIST }
        Spacer(Modifier.width(2.dp))
        ToolButton(
            Icons.Filled.GridView, "Grid view",
            active = s.viewMode == ViewMode.GRID, box = 24.dp, iconSize = 15.dp,
        ) { s.viewMode = ViewMode.GRID }
    }
}
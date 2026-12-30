package com.aavarvd.halyra

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState
import com.aavarvd.halyra.editor.*
import com.aavarvd.halyra.editor.search.FindBar
import com.aavarvd.halyra.editor.search.SearchState
import com.aavarvd.halyra.io.FileManager
import com.aavarvd.halyra.io.PythonRunner
import com.aavarvd.halyra.ui.*
import com.aavarvd.halyra.AppState.BottomPanelTab
import com.aavarvd.halyra.settings.SettingsWindow
import com.aavarvd.halyra.explorer.ExplorerPickerDialog
import com.aavarvd.halyra.update.UpdateChecker
import com.aavarvd.halyra.update.UpdateNotification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive

@Composable
fun WindowScope.App(
    windowState: WindowState,
    useCustomTitlebar: Boolean,
    closeRequested: Boolean = false,
    onCloseRequest: () -> Unit,
    onCloseCancelled: () -> Unit = {}
) {
    val appState = rememberAppState()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val fileManager = remember { FileManager(appState) }
    val pythonRunner = remember { PythonRunner(appState, coroutineScope) }
    val editorInputHandler = remember { EditorInputHandler(appState) }

    var showSettings by remember { mutableStateOf(false) }

    val handleCloseRequest: () -> Unit = {
        appState.shellProcess?.stop()
        onCloseRequest()
    }

    LaunchedEffect(Unit) {
        try { appState.availableUpdate = UpdateChecker.checkForUpdate() }
        catch (e: Exception) {
            if (e is CancellationException) ensureActive()
            println("Update check failed: ${e.message}")
        }
        finally { appState.updateCheckCompleted = true }
    }

    LaunchedEffect(Unit) { appState.terminalHeightPx = with(density) { 160.dp.toPx() } }

    LaunchedEffect(closeRequested) {
        if (closeRequested) {
            if (appState.anyModified)
                appState.showExitConfirmation = true
            else
                handleCloseRequest()
        }
    }

    val editorTextStyle = LocalTextStyle.current.copy(
        color = AppColors.Text,
        fontFamily = AppFonts.JBMono,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )

    AppTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (useCustomTitlebar)
                    AppTitleBar(windowState) { if (appState.anyModified) appState.showExitConfirmation = true else handleCloseRequest() }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .onPreviewKeyEvent { event ->
                            val activeTab = appState.activeTab ?: return@onPreviewKeyEvent false
                            AppHotkeys(
                                event = event,
                                text = activeTab.text,
                                onTextChange = { appState.tabs[appState.activeTabIndex] = activeTab.copy(text = it) },
                                onSave = { fileManager.saveCurrentFile() },
                                onRun = { pythonRunner.runCurrentFile() },
                                onNew = { fileManager.newFile() },
                                onOpen = { fileManager.openFileFromDialog() },
                                onFind = {
                                    appState.searchState = if (appState.searchState.visible && !appState.searchState.replaceMode)
                                        SearchState()
                                    else
                                        appState.searchState.copy(visible = true, replaceMode = false)
                                },
                                onFindReplace = {
                                    appState.searchState = if (appState.searchState.visible && appState.searchState.replaceMode)
                                        SearchState()
                                    else
                                        appState.searchState.copy(visible = true, replaceMode = true)

                                }
                            )
                        }
                        .focusable()
                ) {
                    Sidebar(
                        onNew = { fileManager.newFile() },
                        onOpen = { fileManager.openFileFromDialog() },
                        onRun = {
                            pythonRunner.runCurrentFile()
                            appState.shellVisible = true
                            appState.bottomPanelTab = BottomPanelTab.OUTPUT
                        },
                        onStop = { pythonRunner.stopPython() },
                        isRunning = appState.pythonProcess != null,
                        onSave = { fileManager.saveCurrentFile() },
                        onShowOutput = {
                            if (appState.shellVisible && appState.bottomPanelTab == BottomPanelTab.OUTPUT)
                                appState.shellVisible = false
                            else {
                                appState.shellVisible = true
                                appState.bottomPanelTab = BottomPanelTab.OUTPUT
                            }
                        },
                        onShowTerminal = {
                            if (appState.shellVisible && appState.bottomPanelTab == BottomPanelTab.TERMINAL)
                                appState.shellVisible = false
                            else {
                                appState.shellVisible = true
                                appState.bottomPanelTab = BottomPanelTab.TERMINAL
                                if (appState.shellProcess == null || appState.shellProcess?.isRunning() != true)
                                    appState.startShell(coroutineScope)
                            }
                        },
                        onToggleProjectTree = {
                            if (appState.projectRoot == null)
                                appState.showFolderSelectionWarning = true
                            else
                                appState.projectTreeVisible = !appState.projectTreeVisible
                        },
                        onSetting = { showSettings = true },
                        onOpenFolder = { fileManager.openProjectFolder() },
                    )

                    if (appState.projectTreeVisible)
                        appState.projectRoot?.let { root ->
                            FileTree(
                                root = root,
                                appState = appState,
                                fileManager = fileManager
                            )
                        }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(AppColors.Background)
                    ) {
                        TabBar(
                            tabs = appState.tabs,
                            activeTabIndex = appState.activeTabIndex,
                            onTabClick = { appState.activeTabIndex = it },
                            onTabClose = { fileManager.closeTab(it) }
                        )

                        if (appState.searchState.visible) {
                            FindBar(
                                query = appState.searchState.query,
                                replaceMode = appState.searchState.replaceMode,
                                replaceText = appState.searchState.replaceText,
                                onQueryChange = { appState.searchState = appState.searchState.copy(query = it) },
                                onReplaceTextChange = { appState.searchState = appState.searchState.copy(replaceText = it) },
                                onClose = { appState.searchState = SearchState() },
                                onNext = {},
                                onPrevious = {},
                                onReplace = {},
                                onReplaceAll = {}
                            )
                        }

                        if (appState.tabs.isEmpty())
                            NoFileOpenedView()
                        else {
                            val activeTab = appState.activeTab!!

                            val editorScrollState = appState.scrollStateFor(activeTab)
                            val editorState = remember(activeTab.id) { EditorState(editorScrollState) }

                            LaunchedEffect(
                                activeTab.id,
                                activeTab.text.selection,
                                editorState.textLayout,
                                editorState.viewportHeightPx
                            ) {
                                val layout = editorState.textLayout ?: return@LaunchedEffect
                                if (editorState.viewportHeightPx <= 0) return@LaunchedEffect

                                val layoutTextLength = layout.layoutInput.text.length
                                if (activeTab.text.text.length != layoutTextLength) return@LaunchedEffect

                                val caretOffset = activeTab.text.selection.end.coerceIn(0, layoutTextLength)
                                val cursorRect = layout.getCursorRect(caretOffset)

                                val scrollTarget = editorState.calculateScrollTargetForCaret(
                                    currentScroll = editorScrollState.value,
                                    viewportHeight = editorState.viewportHeightPx,
                                    caretTop = with(density) { 8.dp.toPx() } + cursorRect.top,
                                    caretBottom = with(density) { 8.dp.toPx() } + cursorRect.bottom,
                                )

                                if (scrollTarget != null)
                                    editorScrollState.animateScrollTo(scrollTarget.coerceIn(0, editorScrollState.maxValue))
                            }

                            val lineCount = activeTab.text.text.lineSequence().count().coerceAtLeast(1)
                            val editorSurfaceShape = RoundedCornerShape(8.dp)

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EditorLineNumbers(lineCount, editorState, editorTextStyle)

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(editorSurfaceShape)
                                        .background(AppColors.Background)
                                        .border(1.dp, AppColors.Divider, editorSurfaceShape)
                                ) {
                                    EditorPane(activeTab, editorState, editorInputHandler, editorTextStyle, Modifier.fillMaxSize())

                                    VerticalScrollbar(
                                        adapter = rememberScrollbarAdapter(editorScrollState),
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }
                        if (appState.shellVisible) Terminal(appState)
                    }
                }
            }

            if (appState.isLoadingFile) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AppColors.Background.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            appState.loadingFileName?.let { "Opening \"$it\"…" }
                                ?: "Opening file...",
                            color = AppColors.Text,
                            fontFamily = AppFonts.Inter,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            if (appState.updateCheckCompleted && appState.availableUpdate != null)
                UpdateNotification(
                    updateInfo = appState.availableUpdate!!,
                    onDismiss = { appState.availableUpdate = null },
                )
        }

        if (appState.showExitConfirmation)
            ExitConfirmationDialog(appState, fileManager, handleCloseRequest, onCloseCancelled)


        if (appState.showFolderSelectionWarning)
            FolderSelectionWarningDialog(appState)


        if (appState.showNewFileDialog)
            NewFileDialog(appState, fileManager)

        appState.explorerRequest?.let { request ->
            ExplorerPickerDialog(
                mode = request.mode,
                initialDirectory = request.initialDirectory?.toPath(),
                suggestedName = request.suggestedName,
                onDismissRequest = { appState.explorerRequest = null },
                onSelected = { path ->
                    appState.explorerRequest = null
                    request.onSelected(path.toFile())
                },
            )
        }

        if (showSettings)
            SettingsWindow(
                onCloseRequest = { showSettings = false }
            )


        appState.pendingLargeFile?.let { file ->
            AlertDialog(
                onDismissRequest = { appState.pendingLargeFile = null },
                title = { Text("Large File") },
                text = { Text("\"${file.name}\" is large (${file.length() / 1024} KB) and may take a while to open. Continue?") },
                confirmButton = {
                    Button(onClick = {
                        appState.pendingLargeFile = null
                        fileManager.openFile(file, forceOpen = true)
                    }) { Text("Open Anyway") }
                },
                dismissButton = {
                    Button(onClick = { appState.pendingLargeFile = null }) { Text("Cancel") }
                }
            )
        }
        appState.pasteErrorMessage?.let { message ->
            AlertDialog(
                onDismissRequest = { appState.pasteErrorMessage = null },
                title = { Text("Paste Issue") },
                text = { Text(message) },
                confirmButton = {
                    Button(onClick = { appState.pasteErrorMessage = null }) { Text("OK") }
                }
            )
        }
    }
}

@Composable
private fun NoFileOpenedView() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No file opened",
                color = AppColors.TextDim,
                fontSize = 20.sp,
                fontFamily = AppFonts.Inter
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Ctrl+N to create a new file",
                color = AppColors.TextFaint,
                fontSize = 14.sp,
                fontFamily = AppFonts.Inter
            )
            Text(
                text = "Ctrl+O to open a file",
                color = AppColors.TextFaint,
                fontSize = 14.sp,
                fontFamily = AppFonts.Inter
            )
        }
    }
}
package com.aavarvd.halyra.io

import androidx.compose.ui.text.input.TextFieldValue
import com.aavarvd.halyra.AppState
import com.aavarvd.halyra.ExplorerRequest
import com.aavarvd.halyra.editor.EditorTab
import com.aavarvd.halyra.explorer.ExplorerPickerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FileManager(private val appState: AppState) {
    private var untitledCounter = 1

    private fun getNextUntitledName(): String {
        val name = if (untitledCounter == 1) "Untitled.py" else "Untitled$untitledCounter.py"
        untitledCounter++
        return name
    }

    fun newFile() {
        appState.tabs.add(EditorTab(untitledName = getNextUntitledName()))
        appState.activeTabIndex = appState.tabs.size - 1
        appState.output = ""
        appState.terminalInput = ""
    }

    fun openFileFromDialog() {
        appState.explorerRequest = ExplorerRequest(
            mode = ExplorerPickerMode.OPEN_FILE,
            initialDirectory = appState.activeTab?.file?.parentFile ?: appState.projectRoot,
        ) { file ->
            openFile(file)
        }
    }

    fun openProjectFolder() {
        appState.explorerRequest = ExplorerRequest(
            mode = ExplorerPickerMode.SELECT_FOLDER,
            initialDirectory = appState.projectRoot,
        ) { folder ->
            appState.projectRoot = folder
            appState.projectTreeVisible = true
        }
    }

    companion object {
        const val LARGE_FILE_WARNING_BYTES = 100_000L
    }

    fun openFile(file: java.io.File, content: String? = null, forceOpen: Boolean = false) {
        val existingIndex = appState.tabs.indexOfFirst { it.file == file }
        if (existingIndex != -1) {
            appState.activeTabIndex = existingIndex
            return
        }

        if (content == null && !forceOpen && file.length() > LARGE_FILE_WARNING_BYTES) {
            appState.pendingLargeFile = file
            return
        }

        appState.isLoadingFile = true
        appState.loadingFileName = file.name

        CoroutineScope(Dispatchers.Main).launch {
            kotlinx.coroutines.delay(50)

            val fileContent = withContext(Dispatchers.IO) {
                content ?: file.readText()
            }

            val newTab = EditorTab(
                file = file,
                text = TextFieldValue(fileContent),
                lastSavedText = fileContent
            )

            val activeTab = appState.activeTab
            if (
                appState.tabs.size == 1 &&
                activeTab != null &&
                activeTab.file == null &&
                activeTab.text.text.isEmpty() &&
                !activeTab.isModified
            ) {
                appState.tabs[0] = newTab
            } else {
                appState.tabs.add(newTab)
                appState.activeTabIndex = appState.tabs.size - 1
            }
            appState.output = ""
            appState.terminalInput = ""
            appState.isLoadingFile = false
            appState.loadingFileName = null
        }
    }

    fun saveCurrentFile() {
        val current = appState.activeTab ?: return
        val index = appState.activeTabIndex
        if (current.file != null) {
            saveFile(
                current.file,
                current.text.text
            )
            appState.tabs[index] = current.copy(lastSavedText = current.text.text)
        } else {
            requestSaveAs(current)
        }
    }

    fun saveCurrentFileAs() {
        val current = appState.activeTab ?: return
        requestSaveAs(current)
    }

    private fun requestSaveAs(tab: EditorTab, onSaved: () -> Unit = {}) {
        appState.explorerRequest = ExplorerRequest(
            mode = ExplorerPickerMode.SAVE_FILE,
            initialDirectory = tab.file?.parentFile ?: appState.projectRoot,
            suggestedName = tab.title,
        ) { file ->
            val currentIndex = appState.tabs.indexOfFirst { it.id == tab.id }
            val current = appState.tabs.getOrNull(currentIndex) ?: tab
            saveFile(file, current.text.text)
            if (currentIndex >= 0) {
                appState.tabs[currentIndex] = current.copy(file = file, lastSavedText = current.text.text)
            }
            onSaved()
        }
    }

    fun saveModifiedTabsThen(onComplete: () -> Unit) {
        val modifiedTabIds = appState.tabs.filter { it.isModified }.map { it.id }

        fun saveNext(index: Int) {
            if (index >= modifiedTabIds.size) {
                onComplete()
                return
            }
            val tabIndex = appState.tabs.indexOfFirst { it.id == modifiedTabIds[index] }
            val tab = appState.tabs.getOrNull(tabIndex)
            if (tab == null || !tab.isModified) {
                saveNext(index + 1)
                return
            }
            if (tab.file != null) {
                saveFile(tab.file, tab.text.text)
                appState.tabs[tabIndex] = tab.copy(lastSavedText = tab.text.text)
                saveNext(index + 1)
            } else {
                requestSaveAs(tab) { saveNext(index + 1) }
            }
        }

        saveNext(0)
    }

    fun closeTab(index: Int) {
        val tabToClose = appState.tabs[index]

        if (tabToClose.isModified) {
            if (tabToClose.file != null) {
                saveFile(tabToClose.file, tabToClose.text.text)
            } else {
                requestSaveAs(tabToClose) {
                    val savedTabIndex = appState.tabs.indexOfFirst { it.id == tabToClose.id }
                    if (savedTabIndex >= 0) removeTab(savedTabIndex)
                }
                return
            }
        }

        removeTab(index)
    }

    private fun removeTab(index: Int) {
        val tab = appState.tabs[index]
        appState.removeScrollStateFor(tab)
        if (appState.tabs.isNotEmpty()) {
            appState.tabs.removeAt(index)
            if (appState.activeTabIndex >= appState.tabs.size) {
                appState.activeTabIndex = (appState.tabs.size - 1).coerceAtLeast(0)
            }
        }
    }

    fun deleteFiles(files: List<java.io.File>) {
        files.forEach { file ->
            if (file.isDirectory) {
                file.deleteRecursively()
            } else {
                file.delete()
            }
            val tabIndex = appState.tabs.indexOfFirst { it.file == file }
            if (tabIndex != -1) {
                appState.tabs.removeAt(tabIndex)
                if (appState.activeTabIndex >= appState.tabs.size) {
                    appState.activeTabIndex = (appState.tabs.size - 1).coerceAtLeast(0)
                }
            }
        }
        appState.projectTreeRefreshTrigger++
    }

    fun createNewFile(parent: java.io.File, name: String) {
        val newFile = java.io.File(parent, name)
        if (newFile.exists()) return

        if (name.contains("/") || name.contains("\\")) {
            newFile.parentFile.mkdirs()
        }

        newFile.createNewFile()
        appState.projectTreeRefreshTrigger++
        openFile(newFile)
    }

    fun copyFiles(files: List<java.io.File>, cut: Boolean) {
        appState.clipboardFiles = files
        appState.isCutOperation = cut
    }

    fun pasteFiles(targetFolder: java.io.File) {
        val destination = if (targetFolder.isDirectory) targetFolder else targetFolder.parentFile
        val skipped = mutableListOf<String>()

        appState.clipboardFiles.forEach { file ->
            if (!file.exists()) {
                skipped.add(file.name)
                return@forEach
            }

            val destFile = java.io.File(destination, file.name)

            if (destFile.canonicalPath == file.canonicalPath) {
                if (!appState.isCutOperation) {
                    skipped.add("${file.name} (already here)")
                }
                return@forEach
            }

            try {
                if (appState.isCutOperation) {
                    if (!file.renameTo(destFile)) {
                        skipped.add(file.name)
                    }
                } else {
                    if (file.isDirectory) {
                        file.copyRecursively(destFile, overwrite = true)
                    } else {
                        file.copyTo(destFile, overwrite = true)
                    }
                }
            } catch (e: Exception) {
                skipped.add(file.name)
            }
        }

        if (appState.isCutOperation) {
            appState.clipboardFiles = emptyList()
            appState.isCutOperation = false
        }

        if (skipped.isNotEmpty()) {
            appState.pasteErrorMessage = "Skipped: ${skipped.joinToString(", ")}"
        }

        appState.projectTreeRefreshTrigger++
    }
}
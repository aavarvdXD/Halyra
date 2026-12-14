package com.aavarvd.halyra.explorer

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.CoroutineScope
import java.nio.file.Path
import java.nio.file.Paths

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
    val action: () -> Unit
)

data class MenuSpec(val at: IntOffset, val items: List<MenuItemSpec?>)
data class ConfirmSpec(val title: String, val body: String, val confirmLabel: String, val onConfirm: () -> Unit)

class ExplorerState(private val scope: CoroutineScope) {
    private val isWindows = System.getProperty("os.name").lowercase().startsWith("windows")

   // val home: Path = Paths.get()
}
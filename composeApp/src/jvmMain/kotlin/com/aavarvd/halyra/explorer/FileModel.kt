package com.aavarvd.halyra.explorer

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class FileEntry(
    val path: Path,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
    val hidden: Boolean,
    val isLink: Boolean,
) {
    val ext: String = if (isDir || name.lastIndexOf('.') <= 0) "" else
        name.substringAfterLast('.').lowercase()
}

fun FileEntry.typeLabel(): String = when {
    isDir -> "Folder"
    ext.isEmpty() -> "File"
    else -> ext.uppercase() + "File"
}

fun readDir(dir: Path, showHidden: Boolean): List<FileEntry> {
    val out = ArrayList<FileEntry>()
    Files.newDirectoryStream(dir).use { ds ->
        for (p in ds) {
            val name = p.fileName.toString()
            try {
                val a = Files.readAttributes(p, BasicFileAttributes::class.java)
                val hidden = name.startsWith('.') || (try { Files.isHidden(p) } catch (_: Exception) { false })

                if (hidden && !showHidden) continue

                out += FileEntry(
                    path = p,
                    name = name,
                    isDir = a.isDirectory,
                    size = if (a.isDirectory) 0L else a.size(),
                    modified = a.lastModifiedTime().toMillis(),
                    hidden = hidden,
                    isLink = Files.isSymbolicLink(p),
                )
            } catch (_: Exception) {
                if (showHidden || !name.startsWith('.'))
                    out += FileEntry(p, name, false, 0L, 0L, name.startsWith("."), true)
            }
        }
    }

    return out
}

private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

fun fmtDate(ms: Long): String =
    if (ms <= 0) "" else dateFmt.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

fun humanSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = -1
    do {
        v /= 1024
        i++
    } while (v >= 1024 && i < units.lastIndex)
    return String.format(Locale.US, if (v >= 100) "%.0f %s" else "%.1f %s", v, units[i])
}

fun rootLabel(r: Path): String = r.toString()

fun driveLabel(p: Path): String {
    val n = p.fileName
    return if (n == null) (if (p.toString() == "/") "File System" else p.toString()) else n.toString()
}

fun crumbsOf(p: Path): List<Pair<String, Path>> {
    val out = ArrayList<Pair<String, Path>>()
    var acc: Path? = p.root
    for (n in p) {
        val next = acc?.resolve(n) ?: n
        out += n.toString() to next
        acc = next
    }
    return out
}

data class IconSpec(val icon: ImageVector, val tint: Color)

fun iconFor(e: FileEntry): IconSpec {
    if (e.isDir) return IconSpec(Icons.Filled.Folder, Theme.folder)
    return when (e.ext) {
        "py", "kt", "kts", "java", "js", "ts", "tsx", "jsx", "c", "cpp", "cc", "h", "hpp", "cs",
        "rs", "go", "rb", "php", "lua", "swift", "html", "css" -> IconSpec(Icons.Filled.Code, Theme.code)
        "png", "jpg", "jpeg", "gif", "bmp", "webp", "svg", "ico" -> IconSpec(Icons.Filled.Image, Theme.image)
        "mp3", "wav", "ogg", "flac", "m4a" -> IconSpec(Icons.Filled.AudioFile, Theme.media)
        "mp4", "mkv", "avi", "mov", "webm" -> IconSpec(Icons.Filled.VideoFile, Theme.media)
        "zip", "rar", "7z", "tar", "gz", "xz", "jar" -> IconSpec(Icons.Filled.FolderZip, Theme.archive)
        "json", "xml", "yml", "yaml", "toml", "ini", "cfg", "properties", "gradle" -> IconSpec(Icons.Filled.Settings, Theme.config)
        "pdf" -> IconSpec(Icons.Filled.PictureAsPdf, Theme.pdf)
        "txt", "md", "log", "csv", "doc", "docx", "rtf" -> IconSpec(Icons.Filled.Description, Theme.doc)
        "sh", "bat", "cmd", "ps1" -> IconSpec(Icons.Filled.Terminal, Theme.script)

        else -> IconSpec(Icons.Filled.InsertDriveFile, Theme.file)
    }
}
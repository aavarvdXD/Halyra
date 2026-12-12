package com.aavarvd.halyra.explorer

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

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
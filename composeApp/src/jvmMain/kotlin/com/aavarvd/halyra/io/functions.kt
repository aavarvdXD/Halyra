package com.aavarvd.halyra.io

import java.io.File

fun saveFile(file: File, content: String) {
    file.writeText(content)
}
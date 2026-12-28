package com.aavarvd.halyra

import java.io.File

fun saveFile(file: File, content: String) {
    file.writeText(content)
}
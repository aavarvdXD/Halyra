package com.aavarvd.halyra.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class SettingsState {

    private val repository = SettingsRepository()

    var selectedCategory by mutableStateOf(
        SettingsCategory.INTERPRETER
    )
        private set

    var searchQuery by mutableStateOf("")
        private set

    var interpreterPath by mutableStateOf(
        repository.loadInterpreterPath()
    )
        private set

    fun selectCategory(category: SettingsCategory) {
        selectedCategory = category
    }

    fun updateSearch(query: String) {
        searchQuery = query
    }

    fun updateInterpreterPath(path: String) {
        interpreterPath = path
    }

    fun saveInterpreterPath() {
        repository.saveInterpreterPath(interpreterPath)
    }
}
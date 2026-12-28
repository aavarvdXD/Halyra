package com.aavarvd.halyra.settings

import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.aavarvd.halyra.ui.AppTheme

@Composable
fun SettingsWindow(
    onCloseRequest: () -> Unit,
    settingsState: SettingsState = remember { SettingsState() }
) {
    DialogWindow(
        onCloseRequest = onCloseRequest,
        title = "Halyra Settings",
        state = rememberDialogState(
            width = 900.dp,
            height = 620.dp
        ),
        resizable = true,
    ) {
        AppTheme {
            SettingsScreen(
                state = settingsState,
                onClose = onCloseRequest
            )
        }
    }
}
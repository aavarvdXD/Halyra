package com.aavarvd.halyra.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aavarvd.halyra.explorer.ExplorerPickerDialog
import com.aavarvd.halyra.explorer.ExplorerPickerMode
import com.aavarvd.halyra.ui.AppColors
import com.aavarvd.halyra.ui.AppFonts
import java.io.File

@Composable
fun SettingsScreen(
    state: SettingsState,
    onClose: () -> Unit,
) {
    var showInterpreterPicker by remember { mutableStateOf(false) }
    val categories = SettingsCategory.values()
        .filter {
            it.title.contains(state.searchQuery, ignoreCase = true) ||
            it.group.contains(state.searchQuery, ignoreCase = true)
        }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        Column(
            modifier = Modifier
                .width(250.dp)
                .fillMaxHeight()
                .background(AppColors.Panel)
                .padding(12.dp)
        ) {
            Text(
                text = "Settings",
                color = AppColors.Text,
                fontFamily = AppFonts.Inter,
                fontSize = 20.sp
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = state::updateSearch,
                modifier = Modifier
                    .fillMaxWidth(),
                placeholder = { Text("Search Settings", fontSize = 14.sp) },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    color = AppColors.Text,
                    fontFamily = AppFonts.Inter,
                    fontSize = 16.sp
                ),
                colors = TextFieldDefaults.outlinedTextFieldColors(
                    textColor = AppColors.Text,
                    cursorColor = AppColors.Text,
                    focusedBorderColor = AppColors.Divider,
                    unfocusedBorderColor = AppColors.Divider,
                )
            )

            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                categories
                    .groupBy { it.group }
                    .forEach { (group, items) ->
                        Text(
                            text = group.uppercase(),
                            color = AppColors.TextDim,
                            fontSize = 10.sp,
                            fontFamily = AppFonts.Inter,
                            modifier = Modifier.padding(
                                start = 8.dp,
                                top = 12.dp,
                                bottom = 6.dp,
                            )
                        )

                        items.forEach { category ->
                            val selected =
                                state.selectedCategory == category

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .background(
                                        if (selected) AppColors.Selection
                                        else Color.Transparent,
                                        RoundedCornerShape(5.dp)
                                    )
                                    .clickable {
                                        state.selectCategory(category)
                                    }
                                    .padding(
                                        horizontal = 10.dp,
                                        vertical = 4.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = category.title,
                                    color = AppColors.Text,
                                    fontFamily = AppFonts.Inter,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
            }

            Divider(color = AppColors.Divider)

            Text(
                text = "Halyra",
                color = AppColors.TextFaint,
                fontSize = 11.sp,
                modifier = Modifier.padding(
                    start = 8.dp,
                    top = 12.dp,
                )
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(28.dp)
        ) {
            Text(
                text = state.selectedCategory.title,
                color = AppColors.Text,
                fontFamily = AppFonts.Inter,
                fontSize = 24.sp,
            )

            Spacer(Modifier.height(20.dp))

            Divider(color = AppColors.Divider)

            Spacer(Modifier.height(20.dp))

            when (state.selectedCategory) {
                SettingsCategory.INTERPRETER -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Python executable",
                            color = AppColors.Text,
                            fontFamily = AppFonts.Inter,
                            fontSize = 14.sp,
                        )

                        Text(
                            text = "Select the Python interpreter Halyra will use to run the scripts.",
                            color = AppColors.TextDim,
                            fontSize = 12.sp,
                            fontFamily = AppFonts.Inter,
                        )

                        OutlinedTextField(
                            value = state.interpreterPath,
                            onValueChange = state::updateInterpreterPath,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(
                                color = AppColors.Text,
                                fontSize = 13.sp,
                            ),
                            colors = TextFieldDefaults.outlinedTextFieldColors(
                                textColor = AppColors.Text,
                                cursorColor = AppColors.Text,
                                focusedBorderColor = AppColors.Divider,
                                unfocusedBorderColor = AppColors.Divider,
                            )
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { showInterpreterPicker = true }
                            ) {
                                Text("Browse")
                            }

                            Button(
                                onClick = {
                                    state.saveInterpreterPath()
                                }
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }

                else -> {
                    Text(
                        text = "This settings page hasn't been implemented yet",
                        color = AppColors.TextDim,
                        fontSize = 13.sp,
                        fontFamily = AppFonts.Inter,
                    )
                }
            }
        }
    }

    if (showInterpreterPicker) {
        val interpreter = File(state.interpreterPath)
        val initialDirectory = (if (interpreter.isDirectory) interpreter else interpreter.parentFile)
            ?.takeIf { it.isDirectory }
            ?.toPath()
        ExplorerPickerDialog(
            mode = ExplorerPickerMode.OPEN_FILE,
            initialDirectory = initialDirectory,
            onDismissRequest = { showInterpreterPicker = false },
            onSelected = { path ->
                state.updateInterpreterPath(path.toString())
                showInterpreterPicker = false
            },
        )
    }
}
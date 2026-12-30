package com.aavarvd.halyra.update

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aavarvd.halyra.ui.AppColors
import com.aavarvd.halyra.ui.AppFonts

@Composable
fun BoxScope.UpdateNotification(
    updateInfo: UpdateInfo,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(16.dp),
        shape = RoundedCornerShape(8.dp),
        color = AppColors.Panel,
        elevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Halyra update available",
                color = AppColors.Text,
                fontFamily = AppFonts.Inter,
                fontSize = 15.sp
            )

            Text(
                text = "Version ${updateInfo.version} is ready",
                color = AppColors.TextDim,
                fontSize = 13.sp
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.align(Alignment.End)
            ) {
                Button(onClick = onDismiss) { Text("Later") }
                Button(onClick = { onDismiss() }) { Text("Update") }
            }
        }
    }
}
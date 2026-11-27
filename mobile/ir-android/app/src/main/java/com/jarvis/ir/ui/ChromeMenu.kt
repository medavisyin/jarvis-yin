package com.jarvis.ir.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ChromeAction(val label: String, val onClick: () -> Unit)

@Composable
fun ChromeMenu(actions: List<ChromeAction>, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(
            Modifier
                .size(40.dp)
                .shadow(3.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(readingPaper)
                .border(1.dp, readingInk.copy(alpha = 0.22f), CircleShape)
                .clickable { open = true },
            contentAlignment = Alignment.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(3) {
                    Box(
                        Modifier
                            .size(4.dp)
                            .background(readingInk, CircleShape),
                    )
                }
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = readingPaper,
        ) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label, color = readingInk, fontSize = 16.sp) },
                    onClick = {
                        open = false
                        action.onClick()
                    },
                )
            }
        }
    }
}

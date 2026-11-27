package com.jarvis.ir.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class ReadAloudControl {
    var label by mutableStateOf<String?>(null)
    var toggle: (() -> Unit)? = null
}

@Composable
fun PassageSpeakBar(error: String) {
    if (error.isEmpty()) return
    Text(error, color = readingInk, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
}

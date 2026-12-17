package com.amr3d.odycash.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.amr3d.odycash.model.Screen

@Composable
fun Placeholder(s: Screen) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(s.title, style = MaterialTheme.typography.titleLarge)
        Text("الصفحة دي لسه في الطريق", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

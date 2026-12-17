package com.amr3d.odycash

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.Activities
import com.amr3d.odycash.ui.OdyTheme
import com.amr3d.odycash.ui.Shell
import java.io.File

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "أودي كاش") {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            var dark by remember { mutableStateOf(true) }
            OdyTheme(dark) { Surface(Modifier.fillMaxSize()) { App(dark) { dark = !dark } } }
        }
    }
}

@Composable
fun App(dark: Boolean, onToggleTheme: () -> Unit) {
    val store = remember { Store(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "Odycash")) }
    var loaded by remember { mutableStateOf(store.load()) }
    val id = loaded.data.activityId
    if (id.isEmpty()) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("أهلاً بك في أودي كاش", style = MaterialTheme.typography.titleLarge)
            if (loaded.restoredFromBackup) Text("اتسترجعت آخر نسخة سليمة من بياناتك.")
            Text("اختار نوع نشاطك:")
            Activities.all.forEach { a -> Button({ val d = loaded.data.copy(activityId = a.id); store.save(d).onSuccess { loaded = loaded.copy(data = d) } }) { Text(a.nameAr) } }
        }
    } else Shell(Activities.byId(id), dark, onToggleTheme) {
        val d = loaded.data.copy(activityId = ""); store.save(d).onSuccess { loaded = loaded.copy(data = d) }
    }
}

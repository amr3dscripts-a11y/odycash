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
    Window(onCloseRequest = ::exitApplication, title = "اودي كاش") {
        LaunchedEffect(Unit) { window.minimumSize = java.awt.Dimension(640, 480) }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            var dark by remember { mutableStateOf(true) }
            OdyTheme(dark) { Surface(Modifier.fillMaxSize()) { com.amr3d.odycash.ui.ResponsiveScale { App(dark) { dark = !dark } } } }
        }
    }
}

@Composable
fun App(dark: Boolean, onToggleTheme: () -> Unit) {
    val dataDir = remember { File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "Odycash") }
    val model = remember {
        val store = Store(dataDir)
        AppModel(store, store.load())
    }
    LaunchedEffect(Unit) {
        runCatching { com.amr3d.odycash.google.GoogleSync.init(dataDir) }
        while (true) {
            runCatching { if (com.amr3d.odycash.google.GoogleSync.linked) com.amr3d.odycash.google.GoogleSync.syncNow(model) }
            kotlinx.coroutines.delay(60_000)
        }
    }
    val id = model.data.activityId
    if (id.isEmpty()) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("أهلاً بك في اودي كاش", style = MaterialTheme.typography.titleLarge)
            if (model.restored) Text("اتسترجعت آخر نسخة سليمة من بياناتك.")
            Text("اختار نوع نشاطك:")
            Activities.all.forEach { a -> Button({ model.chooseActivity(a.id) }) { Text(a.nameAr) } }
        }
    } else if (!model.data.setupDone) com.amr3d.odycash.ui.SetupWizard(model, Activities.byId(id))
    else if (model.needsLogin) com.amr3d.odycash.ui.LoginScreen(model)
    else Shell(Activities.byId(id), model, dark, onToggleTheme) { model.update { it.copy(activityId = "") } }
}

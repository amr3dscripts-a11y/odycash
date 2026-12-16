package com.amr3d.odycash

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.Activities
import java.io.File

private val AppFont = FontFamily(Font("fonts/NotoSansArabic-Regular.ttf"), Font("fonts/NotoSansArabic-Bold.ttf", FontWeight.Bold))

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "أودي كاش") {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val base = Typography()
            MaterialTheme(
                colorScheme = darkColorScheme(primary = Color(0xFFF5851F), onPrimary = Color(0xFF1A1206), background = Color(0xFF17171A), surface = Color(0xFF232327)),
                typography = base.copy(
                    bodyLarge = base.bodyLarge.copy(fontFamily = AppFont),
                    titleLarge = base.titleLarge.copy(fontFamily = AppFont),
                    labelLarge = base.labelLarge.copy(fontFamily = AppFont),
                ),
            ) { Surface(Modifier.fillMaxSize()) { App() } }
        }
    }
}

@Composable
fun App() {
    val store = remember { Store(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "Odycash")) }
    var data by remember { mutableStateOf(store.load()) }
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("أهلاً بك في أودي كاش", style = MaterialTheme.typography.titleLarge)
        if (data.restoredFromBackup) Text("اتسترجعت آخر نسخة سليمة من بياناتك.")
        if (data.data.activityId.isEmpty()) {
            Text("اختار نوع نشاطك:")
            Activities.all.forEach { a ->
                Button(onClick = {
                    val d = data.data.copy(activityId = a.id)
                    store.save(d).onSuccess { data = data.copy(data = d) }
                }) { Text(a.nameAr) }
            }
        } else Text("النشاط: ${Activities.byId(data.data.activityId).nameAr}")
    }
}

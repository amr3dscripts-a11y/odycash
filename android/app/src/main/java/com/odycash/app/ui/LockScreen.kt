package com.odycash.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** غطاء القفل: فوق التطبيق (من غير ما نفقد الشاشة اللي كان فاتحها)، بيبلع اللمسات لحد ما يتفتح. */
@Composable
fun LockOverlay(onUnlock: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Charcoal)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("🔒", fontSize = 56.sp)
            Text("التطبيق مقفول", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
            Text("افتحه بالبصمة أو رقم الموبايل", fontSize = 18.sp, color = TextMuted, textAlign = TextAlign.Center)
            BigTextButton("افتح", onClick = onUnlock, modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp))
        }
    }
}

/** كارت إعدادات القفل: تشغيل/إيقاف + المهلة. بيتحط في صفحة «حول» في الوضعين. */
@Composable
fun LockSettingsCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences(com.odycash.app.LockSettings.PREFS, android.content.Context.MODE_PRIVATE) }
    var on by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.odycash.app.LockSettings.enabled(prefs)) }
    var delay by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.odycash.app.LockSettings.delayMin(prefs)) }
    CCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("قفل التطبيق", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (on) "التطبيق بيطلب بصمة أو رقم الموبايل أول ما يفتح وبعد ما يقعد في الخلفية." else "القفل مقفول: التطبيق بيفتح مباشرة.",
                    fontSize = 14.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            androidx.compose.material3.Switch(checked = on, onCheckedChange = { on = it; com.odycash.app.LockSettings.setEnabled(prefs, it) })
        }
        if (on) {
            Spacer(Modifier.height(8.dp))
            Text("يقفل بعد ما يقعد في الخلفية:", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in com.odycash.app.LockSettings.DELAYS) {
                    SubChip(if (m == 1) "دقيقة" else "$m دقيقة", selected = delay == m) { delay = m; com.odycash.app.LockSettings.setDelayMin(prefs, m) }
                }
            }
        }
    }
}

package com.odycash.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.R

private object AppInfo {
    const val APP_NAME = "اودي كاش"
    const val DEVELOPER = "Amr3D"
    const val PHONE = "01557502167"
    const val EMAIL = "amr3dscripts@gmail.com"
}

/** صفحة «حول»: الشعار، عن المطوّر، التواصل، والإصدار. */
@Composable
fun AboutScreen(state: AppState, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    fun open(uri: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    val heroShape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onBack != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BigTextButton("رجوع", onClick = onBack, filled = false)
            }
        }
        Column(
            Modifier.fillMaxWidth().clip(heroShape)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF0B0C0E), Color(0xFF1B1E22))))
                .border(1.dp, BrandOrange.copy(alpha = 0.45f), heroShape)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(painter = painterResource(R.drawable.amr3d_logo), contentDescription = "شعار Amr3D", modifier = Modifier.fillMaxWidth(0.34f))
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
            ) {
                Text("powered by: Amr3D", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BrandOrange)
            }
            Text(AppInfo.APP_NAME, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFFF3E8))
        }
        CCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LIcon("chat", 24.dp, tint = BrandOrange)
                Text("للتواصل والدعم", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Text("${AppInfo.DEVELOPER} · ${AppInfo.PHONE}", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AboutActionButton("اتصل بينا", "call", filled = false) { open("tel:${AppInfo.PHONE}") }
            AboutActionButton("واتساب", "chat", filled = false) { open("https://wa.me/201557502167") }
            AboutActionButton("ابعت إيميل", "mail", filled = false) { open("mailto:${AppInfo.EMAIL}") }
            Text(AppInfo.EMAIL, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "الإصدار $version", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun AboutActionButton(label: String, icon: String, filled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val base = Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape)
    val m = if (filled) base.background(BrandOrangeDeep) else base.border(1.dp, CardBorder, shape)
    Row(
        m.clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        LIcon(icon, 22.dp, tint = if (filled) Color.White else BrandOrange)
        Spacer(Modifier.width(10.dp))
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (filled) Color.White else MaterialTheme.colorScheme.onSurface)
    }
}

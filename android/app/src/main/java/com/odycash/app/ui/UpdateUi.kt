package com.odycash.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.core.UpdateState

/** ديالوج التحديث: ظهور/تنزيل/تثبيت. نصوص كبيرة وأزرار عالية عشان النظر الضعيف. */
@Composable
fun UpdateDialog(up: UpdateState) {
    if (up.phase == "idle") return
    val dismissable = up.phase != "downloading"
    Box(
        Modifier.fillMaxSize().background(Color(0xB3000000))
            .clickable(enabled = dismissable) { up.dismiss() },
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.padding(24.dp).fillMaxWidth().widthIn(max = 460.dp)
                .clip(shape).background(CardBg).border(1.dp, CardBorder, shape)
                .clickable(enabled = false) {}
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (up.phase) {
                "checking" -> {
                    Text("بيشيك على تحديث…", fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)), color = BrandOrange)
                }
                "available" -> {
                    val i = up.info
                    Text("فيه تحديث جديد 🎉", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    Text("الإصدار ${i?.versionName ?: ""} جاهز", fontSize = 20.sp, color = TextMuted, textAlign = TextAlign.Center)
                    if (!i?.notes.isNullOrBlank()) Text(i!!.notes, fontSize = 18.sp, color = TextMuted, textAlign = TextAlign.Center)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        UpdateBtn("بعدين", BrandOrange.copy(alpha = 0.25f), Color.White, Modifier.weight(1f)) { up.dismiss() }
                        UpdateBtn("حدّث دلوقتي", BrandOrange, Color.White, Modifier.weight(1f)) { up.startDownload() }
                    }
                }
                "downloading" -> {
                    Text("بيحمّل التحديث…", fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    LinearProgressIndicator(
                        progress = { up.progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                        color = BrandOrange,
                    )
                    Text("${up.progress}٪", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                "ready" -> {
                    Text("التحديث جاهز ✓", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = OkGreen, textAlign = TextAlign.Center)
                    Text("أندرويد هيطلب منك تأكيد التثبيت بضغطة واحدة.", fontSize = 18.sp, color = TextMuted, textAlign = TextAlign.Center)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        UpdateBtn("بعدين", BrandOrange.copy(alpha = 0.25f), Color.White, Modifier.weight(1f)) { up.dismiss() }
                        UpdateBtn("ثبّت دلوقتي", BrandOrange, Color.White, Modifier.weight(1f)) { up.install() }
                    }
                }
                "uptodate" -> {
                    Text("أنت على آخر إصدار ✓", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = OkGreen, textAlign = TextAlign.Center)
                    Text("الإصدار الحالي ${up.currentName}", fontSize = 18.sp, color = TextMuted, textAlign = TextAlign.Center)
                    UpdateBtn("تمام", BrandOrange, Color.White, Modifier.fillMaxWidth()) { up.dismiss() }
                }
                "failed" -> {
                    Text("التحديث ما خلصش", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = DangerRed, textAlign = TextAlign.Center)
                    if (up.message.isNotBlank()) Text(up.message, fontSize = 18.sp, color = TextMuted, textAlign = TextAlign.Center)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        UpdateBtn("إلغاء", BrandOrange.copy(alpha = 0.25f), Color.White, Modifier.weight(1f)) { up.dismiss() }
                        UpdateBtn("جرب تاني", BrandOrange, Color.White, Modifier.weight(1f)) { up.manual() }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateBtn(label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.defaultMinSize(minHeight = 56.dp).clip(RoundedCornerShape(16.dp)).background(bg).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

/** كارت "التحقق عن تحديث" في شاشة حول. */
@Composable
fun UpdateCheckCard(up: UpdateState) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(CardBg).border(1.dp, CardBorder, shape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("تحديث التطبيق", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("الإصدار الحالي ${up.currentName}، والتطبيق بيشيك لوحده أول ما يفتح.", fontSize = 14.sp, color = TextMuted)
        UpdateBtn("التحقق عن تحديث", BrandOrange, Color.White, Modifier.fillMaxWidth()) { up.manual() }
    }
}

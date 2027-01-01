package com.odycash.app.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.odycash.app.data.DemoData
import org.junit.Rule
import org.junit.Test

/**
 * لقطات إضافية للشاشات اللي جت في نسخة المعاينة (v6): المخزون وفيه زرار «امسح»،
 * شاشة «صنف جديد»، وشيت المسح المحاكى، وشيت «الصنف موجود».
 *
 * السبب: اختبار اللقطات الأصلي بيغطي home/stock/more بس. الشيتين هنا بيعتمدوا على
 * `Dialog` (نافذة تانية)، فلو Paparazzi ماطلّعهمش، اللقطة هتبان فاضية — وساعتها
 * ده قيد في أداة اللقطات مش في الشاشة، ولازم يبان في التقرير.
 */
class V2ScanShotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(screenWidth = 390 * 3, screenHeight = 844 * 3, softButtons = false),
        theme = "android:Theme.Material.NoActionBar",
        showSystemUi = false,
    )

    private val sum = DemoData.summary
    private val outC = com.odycash.app.core.StockLevels.outCount(sum.stock)
    private val lowC = com.odycash.app.core.StockLevels.lowCount(sum.stock)

    @Composable
    private fun Shell(tab: V2Tab, content: @Composable () -> Unit) {
        OdycashTheme {
            Column(Modifier.fillMaxSize().background(Charcoal)) {
                AppHeader(
                    sum = sum, heartbeat = DemoData.heartbeat, photo = null, preview = true, syncing = false,
                    reviewCount = outC + lowC + 2, onReview = {}, onSync = {}, onTheme = {}, onAccount = {},
                )
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) { content() }
                Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) { V2Nav(selected = tab, badge = 3, onSelect = {}) }
            }
        }
    }

    /** ١) المخزون ومعاه زرار «امسح» في الهيدر */
    @Test
    fun stockWithScan() {
        paparazzi.snapshot(name = "stock_scan_390") {
            Shell(V2Tab.STOCK) {
                StockV2(
                    itemsCount = sum.stock.size, outCount = outC, lowCount = lowC,
                    section = StockSection.LOW, onSection = {}, onScan = {},
                ) {
                    LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val attention = com.odycash.app.core.StockLevels.needsAttention(sum.stock)
                        items(attention + sum.stock.filter { it !in attention }.take(4)) { i ->
                            StockItemRow(i, showAdd = attention.contains(i), onAdd = {})
                        }
                    }
                }
            }
        }
    }

    /** ٢) شاشة «صنف جديد» بخانة الباركود وزرار «امسح» */
    @Test
    fun newItemScreen() {
        paparazzi.snapshot(name = "newitem_390") {
            Shell(V2Tab.STOCK) {
                NewItemV2(initialBarcode = "6221099000031", onScan = {}, onBack = {}, onSubmit = { _, _, _ -> })
            }
        }
    }

    /** ٣) شيت المسح المحاكى (باركود موجود / جديد / كتابة يدوية) */
    @Test
    fun scanSheet() {
        paparazzi.snapshot(name = "scansheet_390") {
            Shell(V2Tab.STOCK) {
                DemoScanDialog(onDismiss = {}, onCode = {})
            }
        }
    }

    /** ٤) شيت «الصنف موجود» اللي بيطلع بعد المسح */
    @Test
    fun itemFoundSheet() {
        val item = sum.stock.first()
        paparazzi.snapshot(name = "itemfound_390") {
            Shell(V2Tab.STOCK) {
                ItemFoundSheet(item = item, onDismiss = {}, onAddToDraft = {})
            }
        }
    }
}

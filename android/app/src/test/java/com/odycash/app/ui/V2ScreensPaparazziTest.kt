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
import androidx.compose.ui.unit.sp
import org.junit.Rule
import org.junit.Test

/**
 * لقطات الشاشات من نفس كود الواجهة اللي في التطبيق (نفس الـComposable ونفس الخط والأيقونات)،
 * على ٣ مقاسات موبايل، بالداتا التجريبية بتاعة نسخة المعاينة.
 */
class V2ScreensPaparazziTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(screenWidth = 390 * 3, screenHeight = 844 * 3, softButtons = false),
        theme = "android:Theme.Material.NoActionBar",
        showSystemUi = false,
    )

    private val sum = SampleData.summary
    private val outC = com.odycash.app.core.StockLevels.outCount(sum.stock)
    private val lowC = com.odycash.app.core.StockLevels.lowCount(sum.stock)
    private val reviewN = outC + lowC + 1 + 1
    private val reviewRows = listOf(
        "$outC خلصوا",
        "$lowC قرب يخلصوا",
        "جرد مستني",
        "طلب توريد",
    )

    @Composable
    private fun FullScreen(tab: V2Tab, content: @Composable () -> Unit) {
        OdycashTheme {
            Column(Modifier.fillMaxSize().background(Charcoal)) {
                AppHeader(
                    sum = sum,
                    heartbeat = SampleData.heartbeat,
                    photo = null,
                    syncing = false,
                    reviewCount = reviewN,
                    onReview = {},
                    onSync = {},
                    onTheme = {},
                    onAccount = {},
                )
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) { content() }
                Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    V2Nav(selected = tab, badge = 3, onSelect = {})
                }
            }
        }
    }

    @Composable
    private fun Home() = FullScreen(V2Tab.HOME) {
        HomeToday(
            sum = sum,
            pcText = "الكمبيوتر شغّال · آخر تحديث ٧:٥٨ص",
            pcOk = true,
            reviewCount = reviewN,
            reviewRows = reviewRows,
            period = Period.TODAY,
            onPeriod = {},
            onReview = {},
            onPrimary = {},
            onNewItem = {},
            onInvoices = {},
        )
    }

    @Composable
    private fun Stock() = FullScreen(V2Tab.STOCK) {
        StockV2(itemsCount = sum.stock.size, outCount = com.odycash.app.core.StockLevels.outCount(sum.stock), lowCount = com.odycash.app.core.StockLevels.lowCount(sum.stock), section = StockSection.LOW, onSection = {}) {
            LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val attention = com.odycash.app.core.StockLevels.needsAttention(sum.stock)
                items(attention + sum.stock.filter { it !in attention }.take(6)) { i ->
                    StockItemRow(i, showAdd = com.odycash.app.core.StockLevels.needsAttention(sum.stock).contains(i)) {}
                }
            }
        }
    }

    @Composable
    private fun More() = FullScreen(V2Tab.MORE) {
        MoreV2(
            accountTitle = "نسخة معاينة",
            accountSub = "بيانات تجريبية — مفيش أي اتصال بجوجل",
            versionText = "الإصدار 1.0.22",
            reviewCount = reviewN,
            onAccount = {},
            onRoute = {},
        )
    }

    /** البادج بخانة/خانتين/تلات خانات: لازم الرقم يفضل مقروء والدايرة تتوسّع من غير قطع. */
    @Composable
    private fun Badges(n: Int) = FullScreen(V2Tab.HOME) {
        Column(Modifier.fillMaxSize().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.Text("بادج بخانة واحدة / خانتين / تلاتة: $n", fontSize = 16.sp)
            HomeToday(
                sum = sum, pcText = "", pcOk = true, reviewCount = n, reviewRows = reviewRows,
                period = Period.TODAY, onPeriod = {}, onReview = {}, onPrimary = {}, onNewItem = {}, onInvoices = {},
            )
        }
    }

    /** المقاسات بالـdp، واللقطة بتطلع بكسلات ٣× زي موبايل حقيقي (xxhdpi). */
    private fun sizes(): List<Pair<String, DeviceConfig>> = listOf(
        "360" to DeviceConfig.NEXUS_5.copy(screenWidth = 360 * 3, screenHeight = 800 * 3, softButtons = false),
        "390" to DeviceConfig.NEXUS_5.copy(screenWidth = 390 * 3, screenHeight = 844 * 3, softButtons = false),
        "412" to DeviceConfig.NEXUS_5.copy(screenWidth = 412 * 3, screenHeight = 915 * 3, softButtons = false),
    )

    @Test
    fun homeAllSizes() {
        for ((w, cfg) in sizes()) {
            paparazzi.unsafeUpdateConfig(cfg)
            paparazzi.snapshot(name = "home_$w") { Home() }
        }
    }

    @Test
    fun stockAllSizes() {
        for ((w, cfg) in sizes()) {
            paparazzi.unsafeUpdateConfig(cfg)
            paparazzi.snapshot(name = "stock_$w") { Stock() }
        }
    }

    @Test
    fun badgeDigits() {
        paparazzi.unsafeUpdateConfig(sizes()[1].second)
        for (n in listOf(4, 14, 124)) {
            paparazzi.snapshot(name = "badge_$n") { Badges(n) }
        }
    }

    @Test
    fun moreAllSizes() {
        for ((w, cfg) in sizes()) {
            paparazzi.unsafeUpdateConfig(cfg)
            paparazzi.snapshot(name = "more_$w") { More() }
        }
    }
}

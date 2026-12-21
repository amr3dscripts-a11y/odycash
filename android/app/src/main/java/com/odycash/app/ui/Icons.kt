package com.odycash.app.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** أيقونات خطية بسيطة (على طراز Lucide) مرسومة كمسارات، من غير مكتبة أيقونات خارجية. */
object Ic {
    private fun circle(cx: Int, cy: Int, r: Int) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"
    private fun rect(x: Int, y: Int, w: Int, h: Int, r: Int) =
        "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r $r v${h - 2 * r}a$r $r 0 0 1 -$r $r h${-(w - 2 * r)}a$r $r 0 0 1 -$r -$r v${-(h - 2 * r)}a$r $r 0 0 1 $r -$r z"

    private val paths: Map<String, List<String>> = mapOf(
        "chart" to listOf("M3 3v18h18", "M18 17V9", "M13 17V5", "M8 17v-3"),
        "box" to listOf(
            "M16.5 9.4 7.5 4.21",
            "M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z",
            "m3.3 7 8.7 5 8.7-5", "M12 22V12",
        ),
        "clock" to listOf(circle(12, 12, 10), "M12 6v6l4 2"),
        "wallet" to listOf(
            "M19 7V4a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2a1 1 0 0 0-1-1",
            "M3 5v14a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-4",
        ),
        "truck" to listOf(
            "M14 18V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v11a1 1 0 0 0 1 1h2", "M15 18H9",
            "M19 18h2a1 1 0 0 0 1-1v-3.65a1 1 0 0 0-.22-.624l-3.48-4.35A1 1 0 0 0 17.52 8H14",
            circle(17, 18, 2), circle(7, 18, 2),
        ),
        "receipt" to listOf(
            "M4 2v20l2-1 2 1 2-1 2 1 2-1 2 1 2-1 2 1V2l-2 1-2-1-2 1-2-1-2 1-2-1-2 1Z",
            "M16 8h-6a2 2 0 1 0 0 4h4a2 2 0 1 1 0 4H8", "M12 17.5v-11",
        ),
        "clip" to listOf(
            rect(8, 2, 8, 4, 1), "M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2",
            "M12 11h4", "M12 16h4", "M8 11h.01", "M8 16h.01",
        ),
        // جرد: حافظة عليها علامة صح
        "count" to listOf(
            rect(8, 2, 8, 4, 1), "M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2",
            "m9 14 2 2 4-4",
        ),
        // شمس: الوضع الفاتح (بيوري الوضع اللي هتتحول له)
        "sun" to listOf(
            "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8",
            "M12 2v2", "M12 20v2", "M2 12h2", "M20 12h2",
            "m4.9 4.9 1.4 1.4", "m17.7 17.7 1.4 1.4", "m19.1 4.9-1.4 1.4", "m6.3 17.7-1.4 1.4",
        ),
        // هلال: الوضع الغامق
        "moon" to listOf(
            "M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8Z",
        ),
        "refresh" to listOf(
            "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5",
            "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16", "M8 16H3v5",
        ),
        "unlink" to listOf(
            "m18.84 12.25 1.72-1.71a5 5 0 0 0-7.07-7.07l-1.72 1.71", "m5.17 11.75-1.71 1.71a5 5 0 0 0 7.07 7.07l1.71-1.71",
            "M8 2v3", "M2 8h3", "M16 19v3", "M19 16h3",
        ),
        "store" to listOf(
            "m2 7 4.41-4.41A2 2 0 0 1 7.83 2h8.34a2 2 0 0 1 1.42.59L22 7",
            "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8",
            "M15 22v-4a2 2 0 0 0-2-2h-2a2 2 0 0 0-2 2v4", "M2 7h20",
        ),
        "phone" to listOf(rect(5, 2, 14, 20, 2), "M12 18h.01"),
        "alert" to listOf("m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3", "M12 9v4", "M12 17h.01"),
        "plus" to listOf("M5 12h14", "M12 5v14"),
        "check" to listOf("M20 6 9 17l-5-5"),
        "up" to listOf("M22 7 13.5 15.5 8.5 10.5 2 17", "M16 7h6v6"),
        "down" to listOf("M22 17 13.5 8.5 8.5 13.5 2 7", "M16 17h6v-6"),
        "chev" to listOf("m15 18-6-6 6-6"),
        "home" to listOf("m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M9 22V12h6v10"),
        "users" to listOf(
            "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2", circle(9, 7, 4), "M22 21v-2a4 4 0 0 0-3-3.87", "M16 3.13a4 4 0 0 1 0 7.75",
        ),
        "user" to listOf("M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2", circle(12, 7, 4)),
        "info" to listOf(circle(12, 12, 10), "M12 16v-4", "M12 8h.01"),
        "card" to listOf(rect(2, 5, 20, 14, 2), "M2 10h20"),
        "undo" to listOf("M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11"),
        "call" to listOf("M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72c.13.96.36 1.9.7 2.81a2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45c.91.34 1.85.57 2.81.7A2 2 0 0 1 22 16.92z"),
        "mail" to listOf(rect(2, 4, 20, 16, 2), "m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7"),
        "chat" to listOf("M7.9 20A9 9 0 1 0 4 16.1L2 22Z"),
        "cash" to listOf(rect(2, 6, 20, 12, 2), circle(12, 12, 2), "M6 12h.01", "M18 12h.01"),
    )

    private val cache = HashMap<String, ImageVector>()

    fun vector(name: String, stroke: Float = 2f): ImageVector = cache.getOrPut("$name/$stroke") {
        val b = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (d in paths[name] ?: emptyList()) {
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        b.build()
    }
}

@Composable
fun LIcon(name: String, size: Dp = 24.dp, tint: Color = LocalContentColor.current, stroke: Float = 2f, modifier: Modifier = Modifier) {
    Icon(Ic.vector(name, stroke), contentDescription = null, tint = tint, modifier = modifier.size(size))
}

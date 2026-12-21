package com.odycash.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.core.Calc
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clipToBounds
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** الجذر: شاشة اختيار الوضع أو وضع اودي كاش. */
@Composable
fun AppRoot(state: com.odycash.app.AppState, context: android.content.Context) {
    if (state.showChooser) {
        ModeChooser(state)
    } else {
        CasherkMode(state)
    }
}

@androidx.compose.foundation.ExperimentalFoundationApi
@Composable
internal fun NavChip(
    icon: String,
    label: String,
    selected: Boolean,
    red: Boolean,
    outlined: Boolean = false,
    badge: Int = 0,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val fg = when {
        selected -> Color.White
        red -> DangerRed
        else -> MaterialTheme.colorScheme.onSurface
    }
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(selected) { if (selected) requester.bringIntoView() }
    var m = Modifier.bringIntoViewRequester(requester).widthIn(min = 80.dp).heightIn(min = 78.dp).clip(shape)
    m = when {
        selected -> m.background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(BrandOrange, BrandOrangeDeep)))
        outlined -> m.border(1.dp, if (red) DangerRed.copy(alpha = 0.55f) else CardBorder, shape)
        else -> m.background(SurfaceAlt)
    }
    Box {
        Column(
            m.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (icon.startsWith("@")) LIcon(icon.drop(1), 28.dp, tint = fg) else Text(icon, fontSize = 22.sp)
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1, softWrap = false)
        }
        if (badge > 0) {
            Box(
                Modifier.align(Alignment.TopStart).padding(5.dp).defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                    .clip(RoundedCornerShape(11.dp)).background(Color(0xFFD93025)).padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) { Text("$badge", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White) }
        }
    }
}

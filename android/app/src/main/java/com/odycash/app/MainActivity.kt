package com.odycash.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.odycash.app.ui.AppRoot
import com.odycash.app.ui.ThemeState
import com.odycash.app.ui.OdycashTheme

class MainActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}

    /** وضع ملء الشاشة: إخفاء شريط الحالة وأزرار التنقل، وبيظهروا مؤقتاً بسحبة من الحافة. */
    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    private val lock = AppLock(this)

    override fun onStart() {
        super.onStart()
        lock.onStart()
        if (lock.enabled && !lock.deviceSecure && !warnedNoLock) {
            warnedNoLock = true
            android.widget.Toast.makeText(this, "الموبايل من غير قفل شاشة: فعّل بصمة أو رقم عشان التطبيق يتأمّن", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun onStop() {
        lock.onStop()
        super.onStop()
    }

    private var warnedNoLock = false

    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /** مرجع الحالة: الإشعار وهو التطبيق مفتوح بيوصل من onNewIntent مش من onCreate. */
    private var appState: AppState? = null

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(com.odycash.app.data.AlertChecker.EXTRA_REVIEW, false)) {
            appState?.openReviewFromNotification()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lock.onCreate()
        // قناة تنبيهات كاشيرك + طلب إذن الإشعارات (أندرويد 13+) مرة واحدة
        com.odycash.app.data.AlertChecker.ensureChannel(this)
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        // الوضع الغامق/الفاتح المحفوظ من آخر مرة
        ThemeState.attach(this)
        com.odycash.app.ui.UiScale.attach(this)
        enableEdgeToEdge()
        hideSystemBars()
        val state = AppState(this)
        appState = state
        // دوسة على الفقاعة/الإشعار بتيجي مع extra بيفتح شاشة «محتاج مراجعة»
        if (intent?.getBooleanExtra(com.odycash.app.data.AlertChecker.EXTRA_REVIEW, false) == true) {
            state.openReviewFromNotification()
        }
        // فحص صامت على تحديث جديد وقت الفتح
        state.updater.auto()
        // ولما يرجع من الـ Recent من غير ما يتقفل: نفس الفحص بحد أقصى مرة كل 30 دقيقة
        lifecycle.addObserver(androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) state.updater.autoThrottled()
        })
        setContent {
            OdycashTheme {
                val dark = ThemeState.dark
                // أيقونات شريط الحالة تتبع الوضع (غامق: أيقونات بيضاء، فاتح: سوداء)
                LaunchedEffect(dark) {
                    val style = if (dark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    hideSystemBars()
                }
                // واجهة عربية من اليمين لليسار دائماً
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize()) {
                        // الشريطان مخفيان؛ safeDrawing بيحمي من النوتش والكيبورد وقت ظهورهم
                        // أي لمسة فاضية أو تمرير بيقفل الكيبورد ويشيل التركيز من خانة البحث
                        val focus = LocalFocusManager.current
                        val keyboard = LocalSoftwareKeyboardController.current
                        val density = LocalDensity.current
                        val imeOpen by rememberUpdatedState(WindowInsets.ime.getBottom(density) > 0)
                        val dismiss = {
                            focus.clearFocus(force = true)
                            keyboard?.hide()
                        }
                        val scrollWatcher = remember {
                            object : NestedScrollConnection {
                                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                    if (imeOpen) dismiss()
                                    return Offset.Zero
                                }
                            }
                        }
                        Box(
                            Modifier.fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .nestedScroll(scrollWatcher)
                                .pointerInput(Unit) { detectTapGestures { dismiss() } },
                        ) {
                            AppRoot(state, this@MainActivity)
                            if (lock.locked) com.odycash.app.ui.LockOverlay(onUnlock = { lock.prompt() })
                            com.odycash.app.ui.UpdateDialog(state.updater)
                        }
                        // مفيش لقطة شاشة/معاينة تطبيقات حديثة وقت القفل
                        LaunchedEffect(lock.locked) {
                            if (lock.locked) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                            else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
                }
            }
        }
    }
}

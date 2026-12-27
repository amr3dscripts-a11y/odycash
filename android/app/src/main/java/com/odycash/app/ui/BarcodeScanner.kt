package com.odycash.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode as MlBarcode
import com.google.mlkit.vision.common.InputImage
import com.odycash.app.core.Barcode
import com.odycash.app.core.ScanConfirmer
import java.util.concurrent.Executors

/**
 * ماسح باركود بالكاميرا: مسح متتالي (الكاميرا تفضل شغالة)، وكل قراءة مؤكدة بتستدعي [onCode].
 * - دقة 1080p + تركيز تلقائي مستمر + كشاف + زوم
 * - لازم نفس الرقم يتقرا مرتين ورا بعض، وأرقام EAN/UPC برقم تحقق غلط بتترفض
 * - صوت + اهتزاز عند كل قراءة مقبولة
 */
@Composable
fun BarcodeScanner(onCode: (String) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    fun grantedNow() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    // أندرويد بيرجع false من shouldShowRequestPermissionRationale بعد رفضين (أو «متسألش تاني»)،
    // وساعتها نافذة الإذن مش هتظهر تاني — الطريق الوحيد إعدادات التطبيق.
    fun canAskNow(askedBefore: Boolean) =
        activity != null && (!askedBefore || ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA))

    var granted by remember { mutableStateOf(grantedNow()) }
    var asked by remember { mutableStateOf(false) }
    var canAsk by remember { mutableStateOf(canAskNow(false)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        asked = true
        granted = ok
        canAsk = !ok && canAskNow(true)
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    val lifecycleOwner = LocalLifecycleOwner.current
    // رجوع من إعدادات التطبيق: نعيد الفحص بدل ما الشاشة تفضل على «مفيش إذن» وزر الإذن ميت
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                granted = grantedNow()
                if (!granted) canAsk = canAskNow(asked)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    if (!granted) {
        Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("محتاجين إذن الكاميرا عشان نقرا الباركود", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                if (canAsk) "لو رفضت الإذن قبل كده، اضغط «اطلب الإذن» واختار «أثناء استخدام التطبيق»."
                else "الإذن مرفوض مرتين وأندرويد مش هيسأل تاني. افتح إعدادات التطبيق، فعّل «الكاميرا»، وارجع للشاشة دي.",
                fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp),
            )
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (canAsk) {
                    Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("اطلب الإذن") }
                } else {
                    Button(onClick = { openAppSettings(context) }) { Text("افتح إعدادات التطبيق") }
                }
                OutlinedButton(onClick = onClose) { Text("رجوع") }
            }
        }
        return
    }

    val feedback = remember { ScanFeedback(context) }
    val confirmer = remember { ScanConfirmer() }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    MlBarcode.FORMAT_EAN_13, MlBarcode.FORMAT_EAN_8, MlBarcode.FORMAT_UPC_A,
                    MlBarcode.FORMAT_UPC_E, MlBarcode.FORMAT_CODE_128, MlBarcode.FORMAT_CODE_39,
                    MlBarcode.FORMAT_QR_CODE,
                ).build()
        )
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(0.15f) }
    var soundOn by remember { mutableStateOf(feedback.soundOn) }
    var last by remember { mutableStateOf("") }
    var attempts by remember { mutableStateOf(0) }
    val currentOnCode by androidx.compose.runtime.rememberUpdatedState(onCode)

    DisposableEffect(Unit) {
        onDispose {
            try { ProcessCameraProvider.getInstance(context).get().unbindAll() } catch (_: Exception) {}
            scanner.close(); executor.shutdown(); feedback.release()
        }
    }
    LaunchedEffect(torch) { camera?.cameraControl?.enableTorch(torch) }
    LaunchedEffect(zoom, camera) { camera?.cameraControl?.setLinearZoom(zoom) }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val view = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    val provider = future.get()
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(
                            ResolutionSelector.Builder()
                                .setResolutionStrategy(ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                                .build()
                        )
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(executor) { proxy ->
                        val media = proxy.image
                        if (media == null) { proxy.close(); return@setAnalyzer }
                        val img = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                        scanner.process(img)
                            .addOnSuccessListener { list ->
                                val raw = list.firstOrNull { !it.rawValue.isNullOrBlank() }
                                if (raw != null) {
                                    val code = raw.rawValue!!.trim()
                                    val gtin = raw.format in intArrayOf(MlBarcode.FORMAT_EAN_13, MlBarcode.FORMAT_EAN_8, MlBarcode.FORMAT_UPC_A)
                                    attempts++
                                    if (gtin && !Barcode.checkDigitOk(code)) {
                                        // قراءة مشوّشة: نتجاهلها وننتظر قراءة أنضف
                                    } else if (confirmer.feed(code, System.currentTimeMillis())) {
                                        feedback.ok()
                                        last = code
                                        attempts = 0
                                        currentOnCode(code)
                                    }
                                }
                            }
                            .addOnCompleteListener { proxy.close() }
                    }
                    provider.unbindAll()
                    camera = provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                }, ContextCompat.getMainExecutor(ctx))
                view
            },
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xAA000000)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (last.isBlank()) "وجّه الكاميرا على الباركود" else "آخر قراءة: $last",
                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            )
            if (attempts >= 15) Text("لو القراءة بطيئة: قرّب، أو شغّل الكشاف، أو اكتب الرقم يدوي", color = Color(0xFFFFC107), fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("زوم", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
                Slider(value = zoom, onValueChange = { zoom = it }, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { torch = !torch }, modifier = Modifier.weight(1f)) {
                    Text(if (torch) "اقفل الكشاف" else "كشاف", color = Color.White)
                }
                OutlinedButton(onClick = { soundOn = !soundOn; feedback.soundOn = soundOn }, modifier = Modifier.weight(1f)) {
                    Text(if (soundOn) "الصوت شغال" else "الصوت مقفول", color = Color.White)
                }
                Button(onClick = onClose, modifier = Modifier.weight(1f)) { Text("تم") }
            }
        }
    }
}

/** النشاط اللي جواه الـ composable — محتاجينه لـ shouldShowRequestPermissionRationale. */
private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        val base = c.baseContext
        if (base === c) return null
        c = base
    }
    return null
}

/** إعدادات التطبيق نفسها (مش إعدادات النظام كلها) — المستخدم يفعّل الكاميرا ويرجع. */
private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

package io.github.murrayb52.snapstash

import android.util.Size
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage

/**
 * The camera of a scan button: it watches for a QR code or barcode and, as soon as it reads one
 * that is a web link, hands the link to [onLink] (which opens it in [WebPageScreen]). There's no
 * shutter; pointing at the code is enough.
 *
 * [ignoreUntilGone] is the code that was just opened. Coming back from its page with the camera
 * still on it would open it straight away again, so it's ignored until it has left the picture.
 */
@Composable
fun ScanScreen(
    button: CaptureButton,
    ignoreUntilGone: String?,
    onBack: () -> Unit,
    onLink: (url: String, code: String) -> Unit,
) {
    BackHandler(onBack = onBack)
    CameraPermissionGate(reason = "SnapStash needs the camera to scan codes.", onBack = onBack) {
        ScanContent(button, ignoreUntilGone, onBack, onLink)
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
private fun ScanContent(
    button: CaptureButton,
    ignoreUntilGone: String?,
    onBack: () -> Unit,
    onLink: (url: String, code: String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current

    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    val scanner = remember { BarcodeScanning.getClient() } // every format: QR codes and barcodes
    DisposableEffect(scanner) { onDispose { scanner.close() } }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    /** A code that needs a decision before anything opens, or null while scanning. */
    var held by remember { mutableStateOf<Pair<String, ScanLinks.Verdict>?>(null) }
    /** Once a link opens, stop reading codes so it can't open twice. */
    var opened by remember { mutableStateOf(false) }
    /** A code the user has already seen and turned down; see [ScanScreen]. */
    var ignored by remember { mutableStateOf(ignoreUntilGone) }

    fun onCodes(codes: List<String>) {
        val ignoring = ignored
        if (ignoring != null && ignoring !in codes) ignored = null
        if (opened || held != null) return
        val raw = codes.firstOrNull { it != ignored } ?: return

        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        when (val verdict = ScanLinks.check(raw, button.trustedHost)) {
            is ScanLinks.Verdict.Open -> {
                // The first link a button opens tells it which site its codes belong to.
                if (button.trustedHost == null) ButtonStore.setTrustedHost(context, button.id, verdict.host)
                opened = true
                onLink(verdict.url, raw)
            }
            else -> held = raw to verdict
        }
    }
    val latestOnCodes by rememberUpdatedState(::onCodes)

    DisposableEffect(lifecycleOwner) {
        val main = ContextCompat.getMainExecutor(context)
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            // Above the 640x480 default, so a small code on a meter reads from arm's length.
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                    )
                    .build()
            )
            .build()
        // ML Kit does its work on its own thread; this only hands it each frame, one at a time.
        analysis.setAnalyzer(main) { frame ->
            val image = frame.image
            if (image == null) {
                frame.close()
                return@setAnalyzer
            }
            scanner.process(InputImage.fromMediaImage(image, frame.imageInfo.rotationDegrees))
                .addOnSuccessListener(main) { codes ->
                    latestOnCodes(codes.mapNotNull { it.rawValue?.takeIf(String::isNotBlank) })
                }
                .addOnCompleteListener(main) { frame.close() }
        }

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                provider.unbindAll()
                camera = provider.bindToLifecycle(
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
            } catch (e: Exception) {
                error = "Couldn't start the camera: ${e.message ?: e.javaClass.simpleName}"
            }
        }, main)
        onDispose {
            analysis.clearAnalyzer()
            if (future.isDone) runCatching { future.get().unbindAll() }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        ScanChrome(
            button = button,
            hasTorch = camera?.cameraInfo?.hasFlashUnit() == true,
            torchOn = torchOn,
            onBack = onBack,
            onTorch = {
                torchOn = !torchOn
                camera?.cameraControl?.enableTorch(torchOn)
            },
        )
    }

    held?.let { (raw, verdict) ->
        fun dismiss() {
            ignored = raw
            held = null
        }
        when (verdict) {
            is ScanLinks.Verdict.Unfamiliar -> AlertDialog(
                onDismissRequest = ::dismiss,
                containerColor = Stash.Drawer,
                icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = Stash.Danger) },
                title = { Text("Unfamiliar link") },
                text = {
                    Text(
                        "This code goes to ${verdict.host}, but your ${button.label} codes go to " +
                            "${verdict.usualHost}.\n\nFake QR stickers on parking meters are a common scam. " +
                            "Only open it if you're sure.",
                    )
                },
                confirmButton = { TextButton(onClick = ::dismiss) { Text("Don't open") } },
                dismissButton = {
                    TextButton(onClick = {
                        held = null
                        opened = true
                        onLink(verdict.url, raw)
                    }) { Text("Open anyway", color = Stash.Danger) }
                },
            )
            is ScanLinks.Verdict.NotALink -> AlertDialog(
                onDismissRequest = ::dismiss,
                containerColor = Stash.Drawer,
                title = { Text("Not a web link") },
                text = {
                    Text(verdict.text, fontFamily = Stash.Mono, fontSize = 14.sp, maxLines = 8, overflow = TextOverflow.Ellipsis)
                },
                confirmButton = { TextButton(onClick = ::dismiss) { Text("Scan again") } },
                dismissButton = {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(verdict.text))
                        dismiss()
                    }) { Text("Copy") }
                },
            )
            is ScanLinks.Verdict.Open -> Unit // never held
        }
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            containerColor = Stash.Drawer,
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = Stash.Danger) },
            title = { Text("Can't scan") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}

/**
 * Everything drawn over the scanner's preview: which button this is, a frame to aim with, and the
 * torch. Kept separate from the camera so it can be screenshot-tested.
 */
@Composable
fun ScanChrome(
    button: CaptureButton,
    hasTorch: Boolean,
    torchOn: Boolean,
    onBack: () -> Unit,
    onTorch: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                .statusBarsPadding()
                .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.35f), CircleShape),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Stash.Paper)
            }
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier
                    .weight(1f)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(30.dp).background(button.color, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_scan), contentDescription = null, tint = Stash.Ink, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        button.label,
                        color = Stash.Paper,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        button.subtitle(),
                        color = Stash.Paper.copy(alpha = 0.6f),
                        fontFamily = Stash.Mono,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(250.dp).border(4.dp, button.color, RoundedCornerShape(28.dp)))
                Spacer(Modifier.height(20.dp))
                Text(
                    "Point at the code",
                    color = Stash.Paper,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                .navigationBarsPadding()
                .padding(top = 32.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (hasTorch) {
                IconButton(
                    onClick = onTorch,
                    modifier = Modifier
                        .size(64.dp)
                        .background(if (torchOn) Stash.Paper else Color.Black.copy(alpha = 0.45f), CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_torch),
                        contentDescription = if (torchOn) "Turn torch off" else "Turn torch on",
                        tint = if (torchOn) Stash.Ink else Stash.Paper,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Text(if (torchOn) "Torch on" else "Torch", color = Stash.Paper.copy(alpha = 0.7f), fontSize = 12.sp)
            } else {
                Spacer(Modifier.height(64.dp))
            }
        }
    }
}

package com.renggacandhy.gcam.ui

import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.renggacandhy.gcam.camera.GcamCameraController
import com.renggacandhy.gcam.model.*
import com.renggacandhy.gcam.sensor.rememberGyroRollAngle
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun GcamScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var state by remember { mutableStateOf(GcamUiState()) }
    var status by remember { mutableStateOf("Menyiapkan kamera…") }

    val controller = remember(context, lifecycleOwner) {
        GcamCameraController(context, lifecycleOwner)
    }
    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val roll by rememberGyroRollAngle(
        context,
        state.stabilizerMode != StabilizerMode.OFF
    )

    LaunchedEffect(
        state.stabilizerMode, state.sharpDetailMode, state.hdrEnabled, state.flashMode
    ) {
        controller.bindCamera(
            previewView, state.stabilizerMode, state.sharpDetailMode,
            state.hdrEnabled, state.flashMode
        )
    }

    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }

    LaunchedEffect(roll) {
        state = state.copy(horizonRollDegrees = roll)
    }

    Column(
        Modifier.fillMaxSize().background(Color.Black)
            .statusBarsPadding().navigationBarsPadding()
    ) {
        GcamTopBar(
            hdrEnabled = state.hdrEnabled,
            flashMode = state.flashMode,
            timerSeconds = state.timerSeconds,
            onToggleHdr = { state = state.copy(hdrEnabled = !state.hdrEnabled) },
            onToggleFlash = { state = state.copy(flashMode = (state.flashMode + 1) % 3) },
            onToggleTimer = {
                state = state.copy(timerSeconds = when (state.timerSeconds) {
                    0 -> 3
                    3 -> 10
                    else -> 0
                })
            }
        )

        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp)
                .clip(RoundedCornerShape(24.dp)).background(Color(0xFF101010))
        ) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HudPillBadge(
                    Icons.Rounded.GraphicEq, state.stabilizerMode.label,
                    state.stabilizerMode != StabilizerMode.OFF,
                    when (state.stabilizerMode) {
                        StabilizerMode.ON -> Color(0xFF4ADE80)
                        StabilizerMode.LOCKED -> Color(0xFFFACC15)
                        StabilizerMode.OFF -> Color.Gray
                    }
                ) { state = state.copy(stabilizerMode = state.stabilizerMode.next()) }

                HudPillBadge(
                    Icons.Rounded.AutoAwesome, state.sharpDetailMode.label, true,
                    if (state.sharpDetailMode == SharpDetailMode.ULTRA_SHARP)
                        Color(0xFF38BDF8) else Color.LightGray
                ) { state = state.copy(sharpDetailMode = state.sharpDetailMode.toggle()) }
            }

            if (state.stabilizerMode != StabilizerMode.OFF) {
                GyroHorizonIndicator(
                    state.horizonRollDegrees,
                    state.stabilizerMode == StabilizerMode.LOCKED,
                    Modifier.align(Alignment.Center)
                )
            }

            DualExposureOverlay(
                state.shadowExposure, state.brightnessExposure,
                { state = state.copy(shadowExposure = it) },
                {
                    state = state.copy(brightnessExposure = it)
                    controller.setExposureCompensation(it)
                },
                Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 8.dp)
            )

            ZoomSelectorBar(
                state.zoomRatio,
                {
                    state = state.copy(zoomRatio = it)
                    controller.setZoomRatio(it)
                },
                Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
            )

            if (status.isNotBlank()) {
                Text(
                    status,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 58.dp)
                        .background(Color.Black.copy(.65f), CircleShape).padding(8.dp),
                    color = Color.White, fontSize = 10.sp
                )
            }
        }

        GcamBottomBar(
            isCapturing = state.isCapturing,
            onShutterClick = {
                if (!state.isCapturing) {
                    state = state.copy(isCapturing = true)
                    LaunchedEffect(Unit) { }
                    // Timer is handled in the coroutine scope below.
                }
            },
            onCapture = {
                controller.takePicture(
                    onSaved = {
                        state = state.copy(isCapturing = false)
                        status = "Foto tersimpan ke Galeri"
                    },
                    onError = {
                        state = state.copy(isCapturing = false)
                        status = "Gagal mengambil foto: ${it.message}"
                    }
                )
            }
        )
    }
}

@Composable
private fun GcamTopBar(
    hdrEnabled: Boolean, flashMode: Int, timerSeconds: Int,
    onToggleHdr: () -> Unit, onToggleFlash: () -> Unit, onToggleTimer: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("HDR+", color = if (hdrEnabled) Color(0xFFFACC15) else Color.Gray,
                fontWeight = FontWeight.ExtraBold, modifier = Modifier.clickable { onToggleHdr() })
            IconButton(onClick = onToggleFlash, Modifier.size(34.dp)) {
                Icon(
                    when (flashMode) {
                        1 -> Icons.Rounded.FlashAuto
                        2 -> Icons.Rounded.FlashOn
                        else -> Icons.Rounded.FlashOff
                    }, "Flash", tint = if (flashMode > 0) Color(0xFFFACC15) else Color.White
                )
            }
            IconButton(onClick = onToggleTimer, Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Timer, "Timer", tint = if (timerSeconds > 0) Color(0xFFFACC15) else Color.White)
            }
            if (timerSeconds > 0) Text("${timerSeconds}s", color = Color(0xFFFACC15), fontSize = 10.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("GCAM BY RENGGA CANDHY", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
            Box(
                Modifier.size(32.dp).clip(CircleShape)
                    .background(Brush.sweepGradient(listOf(
                        Color(0xFF4285F4), Color(0xFF34A853),
                        Color(0xFFFBBC05), Color(0xFFEA4335), Color(0xFF4285F4)
                    ))).padding(2.dp).background(Color(0xFF111111), CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
        }
    }
}

@Composable
private fun HudPillBadge(
    icon: ImageVector, label: String, active: Boolean, accent: Color, onClick: () -> Unit
) {
    val bg by animateColorAsState(if (active) Color.Black.copy(.62f) else Color.Black.copy(.35f), label = "hudBg")
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = CircleShape, color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = .65f))
    ) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GyroHorizonIndicator(roll: Float, locked: Boolean, modifier: Modifier = Modifier) {
    val level = abs(roll) < 1.2f
    val color = if (level) Color(0xFF4ADE80) else if (locked) Color(0xFFFACC15) else Color.White
    Box(modifier.size(160.dp, 40.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2
            drawLine(Color.White.copy(.35f), Offset(0f, y), Offset(size.width * .22f, y), 2f)
            drawLine(Color.White.copy(.35f), Offset(size.width * .78f, y), Offset(size.width, y), 2f)
        }
        Box(Modifier.width(76.dp).height(2.dp).rotate(-roll).background(color, CircleShape))
    }
}

@Composable
private fun DualExposureOverlay(
    shadow: Float, brightness: Float,
    onShadow: (Float) -> Unit, onBrightness: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Contrast, null, tint = Color.White, modifier = Modifier.size(16.dp))
            Slider(shadow, onShadow, valueRange = -1f..1f,
                modifier = Modifier.width(112.dp).rotate(-90f),
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF38BDF8)))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFFFACC15), modifier = Modifier.size(16.dp))
            Slider(brightness, onBrightness, valueRange = -1f..1f,
                modifier = Modifier.width(112.dp).rotate(-90f),
                colors = SliderDefaults.colors(thumbColor = Color(0xFFFACC15), activeTrackColor = Color(0xFFFACC05)))
        }
    }
}

@Composable
private fun ZoomSelectorBar(
    selected: Float, onSelect: (Float) -> Unit, modifier: Modifier = Modifier
) {
    Surface(modifier, shape = CircleShape, color = Color.Black.copy(.62f)) {
        Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(.6f to "0.6x", 1f to "1x", 2f to "2x", 5f to "5x").forEach { (ratio, label) ->
                val selectedNow = abs(selected - ratio) < .08f
                Box(
                    Modifier.clip(CircleShape)
                        .background(if (selectedNow) Color.White else Color.Transparent)
                        .clickable { onSelect(ratio) }.padding(horizontal = 9.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (selectedNow) Color.Black else Color.White,
                        fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GcamBottomBar(
    isCapturing: Boolean,
    onShutterClick: () -> Unit,
    onCapture: () -> Unit
) {
    val scope = rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 34.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF202020))
            .border(1.dp, Color.White.copy(.5f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PhotoLibrary, "Galeri", tint = Color.White)
        }

        Box(
            Modifier.size(82.dp).clip(CircleShape)
                .background(Brush.sweepGradient(listOf(
                    Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFFFBBC05),
                    Color(0xFF34A853), Color(0xFF4285F4)
                ))).padding(5.dp).clip(CircleShape).background(Color.White)
                .padding(4.dp).clip(CircleShape).background(Color.White)
                .clickable(enabled = !isCapturing) {
                    onShutterClick()
                    scope.launch {
                        // Timer count-down is applied by screen state in a future integration.
                        onCapture()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.fillMaxSize().padding(3.dp).clip(CircleShape)
                .background(if (isCapturing) Color(0xFFB91C1C) else Color.White)
                .border(3.dp, Color.Black, CircleShape))
        }

        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF202020))
            .border(1.dp, Color.White.copy(.5f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Cameraswitch, "Ganti kamera", tint = Color.White)
        }
    }
}

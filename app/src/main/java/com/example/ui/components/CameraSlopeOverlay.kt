package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.location.InclinometerSensorHelper
import com.example.math.DistanceMath
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GlassStrokeStrong
import com.example.ui.theme.HydroCyan
import com.example.ui.theme.HydroCyanTint
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.LaserEmeraldTint
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlopeAmber
import com.example.ui.theme.SlopeAmberTint
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

private const val MAX_CLAMP_ANGLE_DEG = 80.0

/**
 * Full-screen live CameraX inclinometer with a precision telescopic mil-dot reticle.
 * Phone held strictly vertical (upright) = 0.0°.
 * Automatically computes Δh and total 3D slope distance from horizontal distance A -> B.
 */
@Composable
fun CameraSlopeOverlay(
    horizontalDistanceMeters: Double,
    pointCount: Int,
    onApplySlopeHeight: (deltaHeightMeters: Double, angleDegrees: Double) -> Unit,
    onMessage: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    val sensorHelper = remember(context) { InclinometerSensorHelper(context) }
    val reading by sensorHelper.reading.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var isAngleLocked by remember { mutableStateOf(false) }
    var lockedPitchDegrees by remember { mutableFloatStateOf(0f) }

    val msgCalibrated = stringResource(R.string.msg_camera_zero_calibrated)
    val msgZeroReset = stringResource(R.string.msg_camera_zero_reset)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(lifecycleOwner, sensorHelper) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sensorHelper.start()
                Lifecycle.Event.ON_PAUSE -> sensorHelper.stop()
                else -> Unit
            }
        }
        sensorHelper.start()
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorHelper.stop()
        }
    }

    BackHandler(onBack = onClose)

    val activePitchDeg = (if (isAngleLocked) lockedPitchDegrees else reading.pitchDegrees)
        .toDouble()
        .coerceIn(-MAX_CLAMP_ANGLE_DEG, MAX_CLAMP_ANGLE_DEG)
    val rollDeg = reading.rollDegrees
    val isLevel = abs(rollDeg) <= 3.5f

    val deltaHeightMeters = remember(horizontalDistanceMeters, activePitchDeg) {
        if (horizontalDistanceMeters <= 0.0) {
            0.0
        } else {
            horizontalDistanceMeters * tan(Math.toRadians(activePitchDeg))
        }
    }
    val totalSlopeMeters = remember(horizontalDistanceMeters, deltaHeightMeters) {
        DistanceMath.slopeDistanceMeters(horizontalDistanceMeters, deltaHeightMeters)
    }

    val reticleAccent = when {
        isAngleLocked -> HydroCyan
        isLevel -> LaserEmerald
        else -> SlopeAmber
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSurface)
            .testTag("camera_slope_overlay"),
    ) {
        // 1. Live rear CameraX preview (or dark background fallback when denied)
        if (hasCameraPermission) {
            CameraXPreview(
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF060B16)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = ObsidianGlass,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .padding(horizontal = 32.dp)
                        .border(1.dp, GlassStrokeStrong, RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = HydroCyan,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.msg_camera_permission_needed),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HydroCyan,
                                contentColor = ObsidianSurface,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("camera_grant_permission_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_grant_camera),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // 2. Precision telescopic scope vignette & mil-dot crosshair reticle
        TelescopicScopeReticle(
            pitchDegrees = activePitchDeg.toFloat(),
            rollDegrees = rollDeg,
            accentColor = reticleAccent,
            isLocked = isAngleLocked,
            modifier = Modifier.fillMaxSize(),
        )

        // 3. Top Header & Live Telemetry Strip
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = ObsidianGlass,
                        shape = CircleShape,
                        modifier = Modifier.border(1.dp, GlassStrokeStrong, CircleShape),
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("camera_slope_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = InkPrimary,
                            )
                        }
                    }

                    Column {
                        Text(
                            text = stringResource(R.string.title_camera_slope),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatusDotPill(
                                label = stringResource(
                                    if (isAngleLocked) R.string.label_angle_locked else R.string.label_angle_live,
                                ),
                                color = if (isAngleLocked) HydroCyan else LaserEmerald,
                            )
                            StatusDotPill(
                                label = if (isLevel) {
                                    stringResource(R.string.label_level_ok)
                                } else {
                                    stringResource(
                                        R.string.label_level_tilted,
                                        String.format(Locale.US, "%+.0f", rollDeg),
                                    )
                                },
                                color = if (isLevel) LaserEmerald else SlopeAmber,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live readout card updating smoothly as phone tilts
            Surface(
                color = ObsidianGlass.copy(alpha = 0.88f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, reticleAccent.copy(alpha = 0.58f), RoundedCornerShape(18.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TelemetryMiniStat(
                        label = stringResource(R.string.label_slope_angle),
                        value = String.format(Locale.US, "%+.1f°", activePitchDeg),
                        valueColor = reticleAccent,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMiniStat(
                        label = stringResource(R.string.label_slope_height_delta),
                        value = String.format(Locale.US, "%+.1f m", deltaHeightMeters),
                        valueColor = InkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMiniStat(
                        label = stringResource(R.string.label_slope_flat_dist),
                        value = String.format(Locale.US, "%.1f m", horizontalDistanceMeters),
                        valueColor = InkSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryMiniStat(
                        label = stringResource(R.string.label_slope_total_3d),
                        value = String.format(Locale.US, "%.2f m", totalSlopeMeters),
                        valueColor = SlopeAmber,
                        isHero = true,
                        modifier = Modifier.weight(1.25f),
                    )
                }
            }

            if (pointCount < 2 || horizontalDistanceMeters <= 0.1) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.msg_camera_slope_hint_no_points),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlopeAmber,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SlopeAmberTint, RoundedCornerShape(10.dp))
                        .border(1.dp, SlopeAmber.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            if (!reading.isSensorAvailable) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.msg_inclinometer_unavailable),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlopeAmber,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 4. Bottom Action Dock (Calibrate 0°, Lock/Hold Angle, Apply to Map)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = ObsidianGlass.copy(alpha = 0.92f),
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GlassStrokeStrong, RoundedCornerShape(22.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Calibrate / Reset 0°
                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (reading.isCalibrated) {
                                sensorHelper.resetCalibration()
                                onMessage(msgZeroReset)
                            } else {
                                sensorHelper.calibrateZero()
                                onMessage(msgCalibrated)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("camera_calibrate_zero_button"),
                    ) {
                        Icon(
                            imageVector = if (reading.isCalibrated) Icons.Rounded.RestartAlt else Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = if (reading.isCalibrated) SlopeAmber else InkPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                if (reading.isCalibrated) R.string.action_reset_zero else R.string.action_calibrate_zero,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (reading.isCalibrated) SlopeAmber else InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Lock / Unlock live angle
                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (isAngleLocked) {
                                isAngleLocked = false
                            } else {
                                lockedPitchDegrees = reading.pitchDegrees
                                isAngleLocked = true
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .border(
                                width = if (isAngleLocked) 1.5.dp else 0.dp,
                                color = if (isAngleLocked) HydroCyan else Color.Transparent,
                                shape = RoundedCornerShape(999.dp),
                            )
                            .testTag("camera_lock_angle_button"),
                    ) {
                        Icon(
                            imageVector = if (isAngleLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (isAngleLocked) HydroCyan else InkPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                if (isAngleLocked) R.string.action_unlock_angle else R.string.action_lock_angle,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isAngleLocked) HydroCyan else InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Apply computed Δh to map total distance
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onApplySlopeHeight(deltaHeightMeters, activePitchDeg)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LaserEmerald,
                            contentColor = ObsidianSurface,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("camera_apply_slope_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_apply_slope),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraXPreview(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var boundProvider: ProcessCameraProvider? = null

        providerFuture.addListener(
            {
                runCatching {
                    val provider = providerFuture.get()
                    boundProvider = provider
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                    )
                }
            },
            executor,
        )

        onDispose {
            runCatching { boundProvider?.unbindAll() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

/**
 * Precision First-Focal-Plane optical scope reticle featuring:
 * - Subtle outer dark vignette bezel framing the circular lens view
 * - Heavy duplex outer posts tapering into hairline etched center crosshairs
 * - Evenly spaced Mil-Dot stadia ticks & numeric markers (2 / 4 / 6)
 * - Rotating artificial-horizon level wings showing sideways roll tilt
 * - High-contrast center aiming dot color-coded by level / locked status
 */
@Composable
private fun TelescopicScopeReticle(
    pitchDegrees: Float,
    rollDegrees: Float,
    accentColor: Color,
    isLocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val scopeRadius = min(size.width, size.height) * 0.44f
        val innerGap = scopeRadius * 0.05f
        val postStart = scopeRadius * 0.60f

        // Outer optical lens vignette mask
        val lensPath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = cx - scopeRadius,
                    top = cy - scopeRadius,
                    right = cx + scopeRadius,
                    bottom = cy + scopeRadius,
                ),
            )
        }
        clipPath(lensPath, clipOp = ClipOp.Difference) {
            drawRect(color = Color(0xA6020617))
        }

        // Crisp optical bezel ring + subtle outer degree ticks
        drawCircle(
            color = Color(0xCC0F172A),
            radius = scopeRadius + 3.dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 6.dp.toPx()),
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.72f),
            radius = scopeRadius,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6.dp.toPx()),
        )
        for (deg in 0 until 360 step 15) {
            val rad = Math.toRadians(deg.toDouble())
            val isCardinal = deg % 90 == 0
            val isMajor = deg % 45 == 0
            val tickLen = when {
                isCardinal -> 11.dp.toPx()
                isMajor -> 7.5.dp.toPx()
                else -> 4.dp.toPx()
            }
            val start = Offset(
                cx + (scopeRadius - tickLen) * cos(rad).toFloat(),
                cy + (scopeRadius - tickLen) * sin(rad).toFloat(),
            )
            val end = Offset(
                cx + scopeRadius * cos(rad).toFloat(),
                cy + scopeRadius * sin(rad).toFloat(),
            )
            drawLine(
                color = if (isCardinal) accentColor else Color.White.copy(alpha = 0.45f),
                start = start,
                end = end,
                strokeWidth = if (isCardinal) 1.8.dp.toPx() else 1.dp.toPx(),
            )
        }

        // Thin shadow underlay ensures hairline reticle stays crisp against bright sky or dark trees
        val shadowColor = Color(0x99000000)
        val fineColor = Color.White.copy(alpha = 0.92f)
        val fineW = 1.15.dp.toPx()
        val shadowW = 2.6.dp.toPx()
        val postW = 3.6.dp.toPx()

        // Horizontal etched crosshair (left + right with small open center gap)
        drawLine(shadowColor, Offset(cx - scopeRadius, cy), Offset(cx - innerGap, cy), strokeWidth = shadowW)
        drawLine(shadowColor, Offset(cx + innerGap, cy), Offset(cx + scopeRadius, cy), strokeWidth = shadowW)
        drawLine(fineColor, Offset(cx - scopeRadius, cy), Offset(cx - innerGap, cy), strokeWidth = fineW)
        drawLine(fineColor, Offset(cx + innerGap, cy), Offset(cx + scopeRadius, cy), strokeWidth = fineW)

        // Vertical etched crosshair (top + bottom with small open center gap)
        drawLine(shadowColor, Offset(cx, cy - scopeRadius), Offset(cx, cy - innerGap), strokeWidth = shadowW)
        drawLine(shadowColor, Offset(cx, cy + innerGap), Offset(cx, cy + scopeRadius), strokeWidth = shadowW)
        drawLine(fineColor, Offset(cx, cy - scopeRadius), Offset(cx, cy - innerGap), strokeWidth = fineW)
        drawLine(fineColor, Offset(cx, cy + innerGap), Offset(cx, cy + scopeRadius), strokeWidth = fineW)

        // Heavy duplex outer stadia posts (left, right, bottom) for authentic professional scope silhouette
        drawLine(Color(0xE6020617), Offset(cx - scopeRadius, cy), Offset(cx - postStart, cy), strokeWidth = postW + 1.5.dp.toPx(), cap = StrokeCap.Butt)
        drawLine(Color(0xE6020617), Offset(cx + postStart, cy), Offset(cx + scopeRadius, cy), strokeWidth = postW + 1.5.dp.toPx(), cap = StrokeCap.Butt)
        drawLine(Color(0xE6020617), Offset(cx, cy + postStart), Offset(cx, cy + scopeRadius), strokeWidth = postW + 1.5.dp.toPx(), cap = StrokeCap.Butt)

        drawLine(accentColor.copy(alpha = 0.85f), Offset(cx - scopeRadius, cy), Offset(cx - postStart, cy), strokeWidth = 1.6.dp.toPx())
        drawLine(accentColor.copy(alpha = 0.85f), Offset(cx + postStart, cy), Offset(cx + scopeRadius, cy), strokeWidth = 1.6.dp.toPx())
        drawLine(accentColor.copy(alpha = 0.85f), Offset(cx, cy + postStart), Offset(cx, cy + scopeRadius), strokeWidth = 1.6.dp.toPx())

        // Mil-Dot stadia ticks & dots along all 4 axes
        val milSpacing = (postStart - innerGap) / 6f
        labelPaint.textSize = 9.5.sp.toPx()
        labelPaint.color = Color.White.copy(alpha = 0.82f).toArgb()

        for (i in 1..5) {
            val dist = innerGap + i * milSpacing
            val isEven = i % 2 == 0
            val hashHalf = if (isEven) 6.5.dp.toPx() else 3.2.dp.toPx()
            val dotR = if (isEven) 2.2.dp.toPx() else 1.4.dp.toPx()

            // Horizontal axis stadia (left & right)
            for (dir in listOf(-1f, 1f)) {
                val tx = cx + dir * dist
                drawLine(shadowColor, Offset(tx, cy - hashHalf), Offset(tx, cy + hashHalf), strokeWidth = 2.4.dp.toPx())
                drawLine(fineColor, Offset(tx, cy - hashHalf), Offset(tx, cy + hashHalf), strokeWidth = 1.1.dp.toPx())
                drawCircle(accentColor.copy(alpha = 0.9f), radius = dotR * 0.7f, center = Offset(tx, cy))
                if (isEven) {
                    drawContext.canvas.nativeCanvas.drawText(
                        i.toString(),
                        tx,
                        cy + hashHalf + 11.dp.toPx(),
                        labelPaint,
                    )
                }
            }

            // Vertical axis stadia (top & bottom — bullet-drop / slope compensation ticks)
            for (dir in listOf(-1f, 1f)) {
                val ty = cy + dir * dist
                val vHashHalf = if (isEven) (7.5.dp.toPx() + i * 0.8.dp.toPx()) else 3.8.dp.toPx()
                drawLine(shadowColor, Offset(cx - vHashHalf, ty), Offset(cx + vHashHalf, ty), strokeWidth = 2.4.dp.toPx())
                drawLine(fineColor, Offset(cx - vHashHalf, ty), Offset(cx + vHashHalf, ty), strokeWidth = 1.1.dp.toPx())
                drawCircle(accentColor.copy(alpha = 0.9f), radius = dotR * 0.7f, center = Offset(cx, ty))
                if (isEven && dir > 0) {
                    drawContext.canvas.nativeCanvas.drawText(
                        i.toString(),
                        cx + vHashHalf + 8.dp.toPx(),
                        ty + 3.dp.toPx(),
                        labelPaint,
                    )
                }
            }
        }

        // Rotating horizon roll level wing bars around the center ring
        val ringRadius = 20.dp.toPx()
        rotate(degrees = -rollDegrees.coerceIn(-45f, 45f), pivot = Offset(cx, cy)) {
            val wingInner = ringRadius + 10.dp.toPx()
            val wingOuter = ringRadius + 24.dp.toPx()
            drawLine(shadowColor, Offset(cx - wingOuter, cy), Offset(cx - wingInner, cy), strokeWidth = 3.8.dp.toPx(), cap = StrokeCap.Round)
            drawLine(shadowColor, Offset(cx + wingInner, cy), Offset(cx + wingOuter, cy), strokeWidth = 3.8.dp.toPx(), cap = StrokeCap.Round)
            drawLine(accentColor, Offset(cx - wingOuter, cy), Offset(cx - wingInner, cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawLine(accentColor, Offset(cx + wingInner, cy), Offset(cx + wingOuter, cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }

        // Inner optical rangefinder ring + glowing precision center aiming dot
        drawCircle(
            color = shadowColor,
            radius = ringRadius,
            center = Offset(cx, cy),
            style = Stroke(width = 2.6.dp.toPx()),
        )
        drawCircle(
            color = accentColor.copy(alpha = if (isLocked) 1f else 0.8f),
            radius = ringRadius,
            center = Offset(cx, cy),
            style = Stroke(width = 1.25.dp.toPx()),
        )
        drawCircle(
            color = Color(0xCC020617),
            radius = 4.2.dp.toPx(),
            center = Offset(cx, cy),
        )
        drawCircle(
            color = accentColor,
            radius = 2.6.dp.toPx(),
            center = Offset(cx, cy),
        )

        // Small live angle stamp right beside the right inner ring
        labelPaint.textSize = 11.5.sp.toPx()
        labelPaint.textAlign = Paint.Align.LEFT
        labelPaint.color = accentColor.toArgb()
        drawContext.canvas.nativeCanvas.drawText(
            String.format(Locale.US, "%+.1f°", pitchDegrees),
            cx + ringRadius + 8.dp.toPx(),
            cy - 10.dp.toPx(),
            labelPaint,
        )
        labelPaint.textAlign = Paint.Align.CENTER
    }
}

@Composable
private fun StatusDotPill(
    label: String,
    color: Color,
) {
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color, CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
            ),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun TelemetryMiniStat(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    isHero: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = (if (isHero) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge).copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = valueColor,
            maxLines = 1,
        )
    }
}

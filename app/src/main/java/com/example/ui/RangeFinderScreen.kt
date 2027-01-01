package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChangeHistory
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.AiEnhanceUiState
import com.example.location.CompassSensorHelper
import com.example.location.GpsLocationHelper
import com.example.math.DistanceMath
import com.example.model.CloseZoomStyle
import com.example.model.ImageryProvider
import com.example.model.MapMode
import com.example.ui.components.AiEnhanceDialog
import com.example.ui.components.CameraSlopeOverlay
import com.example.ui.components.CloseZoomStyleDialog
import com.example.ui.components.CompassPill
import com.example.ui.components.CompassRoseCard
import com.example.ui.components.CrosshairOverlay
import com.example.ui.components.ElevationEditorDialog
import com.example.ui.components.ElevationProfileSheet
import com.example.ui.components.FloatingDistanceBadge
import com.example.ui.components.ManualSlopeHeightDialog
import com.example.ui.components.ResetConfirmDialog
import com.example.ui.components.SlopeCalculatorDialog
import com.example.ui.map.MapEngineController
import com.example.ui.map.SatelliteMapView
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GlassStrokeStrong
import com.example.ui.theme.HydroCyan
import com.example.ui.theme.HydroCyanTint
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.LaserEmeraldTint
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlopeAmber
import com.example.ui.theme.SlopeAmberTint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@Composable
fun RangeFinderScreen(
    viewModel: RangeFinderViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val aiEnhanceState by viewModel.aiEnhanceState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val mapController = remember { MapEngineController() }
    val gpsHelper = remember(context) { GpsLocationHelper(context.applicationContext) }
    val compassHelper = remember(context) { CompassSensorHelper(context) }
    val compassReading by compassHelper.reading.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showCompassCard by remember { mutableStateOf(false) }
    var isHeadingUpEnabled by remember { mutableStateOf(false) }
    var isCapturingForAi by remember { mutableStateOf(false) }
    var showCameraSlope by remember { mutableStateOf(false) }

    val isAiBusy = isCapturingForAi ||
        aiEnhanceState is AiEnhanceUiState.Capturing ||
        aiEnhanceState is AiEnhanceUiState.Loading

    fun triggerAiSnapshot() {
        if (isAiBusy) return
        if (!uiState.isMapReady) {
            viewModel.onSnapshotCaptureFailed(
                "Peta masih dimuat. Tunggu sampai gambar peta muncul lalu coba lagi.",
            )
            return
        }
        val activity = context.findActivity()
        if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
            isCapturingForAi = true
            scope.launch {
                // Brief frame pause so HUD overlays clear before PixelCopy captures the clean map
                delay(90L)
                mapController.captureNativeBitmap(activity) { bmp ->
                    isCapturingForAi = false
                    if (bmp != null) {
                        viewModel.onSnapshotBitmapReady(bmp)
                    } else {
                        viewModel.onStartCapturingSnapshot()
                        mapController.captureSnapshot()
                    }
                }
            }
        } else {
            viewModel.onStartCapturingSnapshot()
            mapController.captureSnapshot()
        }
    }

    DisposableEffect(lifecycleOwner, compassHelper) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> compassHelper.start()
                Lifecycle.Event.ON_PAUSE -> compassHelper.stop()
                else -> Unit
            }
        }
        compassHelper.start()
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            compassHelper.stop()
        }
    }

    val msgPermissionDenied = stringResource(R.string.msg_gps_permission_denied)
    val msgGpsUnavailable = stringResource(R.string.msg_gps_unavailable)
    val msgWaterOn = stringResource(R.string.msg_water_flow_on)
    val msgWaterOff = stringResource(R.string.msg_water_flow_off)
    val msgSat3dOn = stringResource(R.string.msg_sat_3d_on)
    val msgSimOff = stringResource(R.string.msg_sim_3d_off)
    val msgSharpOn = stringResource(R.string.msg_manual_sharpen_on)
    val msgSharpOff = stringResource(R.string.msg_manual_sharpen_off)

    fun fetchAndCenterGps() {
        viewModel.onSetLocatingGps(true)
        scope.launch {
            val location = gpsHelper.getCurrentLocation()
            if (location != null) {
                viewModel.onFlyToLocation(location.latitude, location.longitude, zoom = 17.2)
            } else {
                viewModel.onSetLocatingGps(false)
                viewModel.onShowMessage(msgGpsUnavailable)
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            fetchAndCenterGps()
        } else {
            viewModel.onShowMessage(msgPermissionDenied)
        }
    }

    fun requestGpsCenter() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchAndCenterGps()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.onClearMessage()
        }
    }

    // Automatically center on device GPS once when map initializes if permission is already granted
    LaunchedEffect(uiState.isMapReady) {
        if (uiState.isMapReady && uiState.points.isEmpty()) {
            val hasFine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                fetchAndCenterGps()
            }
        }
    }

    // Smoothly align map bearing with phone orientation when heading-up mode is active
    LaunchedEffect(isHeadingUpEnabled, compassReading.azimuthDegrees, uiState.isMapReady) {
        if (isHeadingUpEnabled && uiState.isMapReady && compassReading.isSensorAvailable) {
            mapController.setBearing(compassReading.azimuthDegrees.toDouble())
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-screen clean satellite & 3D terrain WebGL engine
        SatelliteMapView(
            controller = mapController,
            points = uiState.points,
            mapMode = uiState.mapMode,
            imageryProvider = uiState.imageryProvider,
            closeZoomStyle = uiState.closeZoomStyle,
            isManualSharpEnabled = uiState.isManualSharpEnabled,
            terrainExaggeration = uiState.terrainExaggeration,
            isWaterFlowEnabled = uiState.isWaterFlowEnabled,
            isMapReady = uiState.isMapReady,
            pendingCameraTarget = uiState.pendingCameraTarget,
            isFetchingProfile = uiState.isFetchingTerrainProfile,
            onMapReady = viewModel::onMapReady,
            onCameraMoved = viewModel::onCameraMoved,
            onCenterDemElevation = viewModel::onCenterDemElevationUpdated,
            onPointTapped = viewModel::onOpenPointEditor,
            onPointMoved = viewModel::onPointMoved,
            onDemElevationForPoint = viewModel::onDemElevationForPoint,
            onTerrainProfileReady = viewModel::onTerrainProfileReceived,
            onSimModeChanged = viewModel::onSimModeChanged,
            onSnapshotCaptured = viewModel::onSnapshotCaptured,
            onCameraTargetConsumed = viewModel::onConsumeCameraTarget,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Optical center crosshair (+) locked to dead center
        if (!isCapturingForAi) {
            CrosshairOverlay(
                latitude = uiState.centerLatitude,
                longitude = uiState.centerLongitude,
                demElevationMeters = uiState.centerDemElevationMeters,
            )
        }

        // 3. Top floating distance badge + live compass pill stacked neatly without overlap
        if (!isCapturingForAi) Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FloatingDistanceBadge(
                summary = uiState.summary,
                pointCount = uiState.points.size,
                lastPoint = uiState.points.lastOrNull(),
                centerLatitude = uiState.centerLatitude,
                centerLongitude = uiState.centerLongitude,
                centerDemElevationMeters = uiState.centerDemElevationMeters,
                manualSlopeHeightMeters = uiState.manualSlopeHeightMeters,
                mapMode = uiState.mapMode,
                onBadgeClick = viewModel::onOpenProfileSheet,
                onToggleMapMode = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onToggleMapMode()
                },
                onStepManualHeight = { delta ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onStepManualSlopeHeight(delta)
                },
                onOpenManualHeightDialog = viewModel::onOpenManualHeightDialog,
                onOpenCameraSlope = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showCameraSlope = true
                },
                onResetManualHeight = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onSetManualSlopeHeight(0.0)
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CompassPill(
                    reading = compassReading,
                    isHeadingUpEnabled = isHeadingUpEnabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showCompassCard = !showCompassCard
                    },
                )

                AnimatedVisibility(
                    visible = uiState.isSim3DActive && uiState.closeZoomStyle == CloseZoomStyle.SATELLITE_3D,
                    enter = fadeIn() + scaleIn(initialScale = 0.9f),
                    exit = fadeOut() + scaleOut(targetScale = 0.9f),
                ) {
                    val badgeAccent = HydroCyan
                    Surface(
                        color = ObsidianGlass,
                        shape = RoundedCornerShape(999.dp),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, badgeAccent.copy(alpha = 0.8f), RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.onOpenCloseZoomDialog()
                            }
                            .testTag("sim_3d_active_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apartment,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.label_sat_3d_active),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeAccent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 4. Right-side compact precision utility rail (Water Flow, Relief Scale, Compass, Zoom)
        if (!isCapturingForAi) Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End,
        ) {
            // Satellite imagery source toggle (Google Satelit / Esri Satelit)
            Surface(
                color = ObsidianGlass,
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(
                        1.dp,
                        if (uiState.imageryProvider == ImageryProvider.GOOGLE) LaserEmerald.copy(alpha = 0.6f) else HydroCyan.copy(alpha = 0.6f),
                        RoundedCornerShape(14.dp),
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.onToggleImageryProvider()
                    }
                    .testTag("imagery_provider_button"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (uiState.imageryProvider == ImageryProvider.GOOGLE) "G-Sat" else "Esri",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (uiState.imageryProvider == ImageryProvider.GOOGLE) LaserEmerald else HydroCyan,
                    )
                }
            }

            // Map style & manual sharpening picker button (Satelit + Gedung 3D or Satelit Saja)
            val styleAccent = when (uiState.closeZoomStyle) {
                CloseZoomStyle.SATELLITE_3D -> if (uiState.isSim3DActive) HydroCyan else SlopeAmber
                CloseZoomStyle.OFF -> if (uiState.isManualSharpEnabled) LaserEmerald else InkSecondary
            }
            val styleBg = when {
                uiState.isSim3DActive && uiState.closeZoomStyle == CloseZoomStyle.SATELLITE_3D -> HydroCyan.copy(alpha = 0.22f)
                uiState.closeZoomStyle == CloseZoomStyle.OFF && uiState.isManualSharpEnabled -> LaserEmerald.copy(alpha = 0.16f)
                else -> ObsidianGlass
            }
            val styleLabelRes = when (uiState.closeZoomStyle) {
                CloseZoomStyle.SATELLITE_3D -> R.string.label_sat_3d_short
                CloseZoomStyle.OFF -> R.string.label_sat_only_short
            }
            val styleIcon = when (uiState.closeZoomStyle) {
                CloseZoomStyle.SATELLITE_3D -> Icons.Rounded.Apartment
                CloseZoomStyle.OFF -> Icons.Rounded.SatelliteAlt
            }
            Surface(
                color = styleBg,
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(
                        1.dp,
                        if (uiState.isSim3DActive) styleAccent else styleAccent.copy(alpha = 0.55f),
                        RoundedCornerShape(14.dp),
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.onOpenCloseZoomDialog()
                    }
                    .testTag("sim_3d_toggle_button"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = styleIcon,
                        contentDescription = stringResource(R.string.cd_toggle_sim_3d),
                        tint = styleAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = stringResource(styleLabelRes),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                        ),
                        color = styleAccent,
                        maxLines = 1,
                    )
                }
            }

            // Snapshot & Enhance current map area (Free Local HD default, optional AI Cloud inside dialog)
            Surface(
                color = if (isAiBusy) LaserEmeraldTint else ObsidianGlass,
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(
                        1.dp,
                        LaserEmerald.copy(alpha = if (uiState.isSim3DActive || isAiBusy) 0.9f else 0.6f),
                        RoundedCornerShape(14.dp),
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isAiBusy) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        triggerAiSnapshot()
                    }
                    .testTag("ai_enhance_snapshot_button"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (isAiBusy) {
                        CircularProgressIndicator(
                            color = LaserEmerald,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = stringResource(R.string.cd_capture_ai_enhance),
                            tint = LaserEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = stringResource(R.string.label_ai_short),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                        ),
                        color = LaserEmerald,
                        maxLines = 1,
                    )
                }
            }

            // Straight-line building height / slope calculator (e.g. 80m flat + 30m height = 85.44m)
            RailIconButton(
                icon = Icons.Rounded.ChangeHistory,
                contentDescription = "Kalkulator tinggi dan garis miring",
                tint = SlopeAmber,
                activeBg = SlopeAmberTint,
                activeBorder = SlopeAmber.copy(alpha = 0.7f),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onOpenSlopeCalculator()
                },
                testTag = "slope_calculator_button",
            )

            // Real-time water flow contour simulation toggle
            RailIconButton(
                icon = Icons.Rounded.WaterDrop,
                contentDescription = stringResource(R.string.cd_toggle_water),
                tint = if (uiState.isWaterFlowEnabled) HydroCyan else InkPrimary,
                activeBg = if (uiState.isWaterFlowEnabled) HydroCyanTint else ObsidianGlass,
                activeBorder = if (uiState.isWaterFlowEnabled) HydroCyan else GlassStroke,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val turningOn = !uiState.isWaterFlowEnabled
                    viewModel.onToggleWaterFlow()
                    viewModel.onShowMessage(if (turningOn) msgWaterOn else msgWaterOff)
                },
                testTag = "water_flow_toggle_button",
            )

            // Relief exaggeration pill when 3D Terrain mode is active
            AnimatedVisibility(
                visible = uiState.mapMode == MapMode.TERRAIN_3D,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                Surface(
                    color = ObsidianGlass,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .border(1.dp, SlopeAmber.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onCycleTerrainExaggeration()
                        }
                        .testTag("terrain_exaggeration_button"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f×", uiState.terrainExaggeration),
                            style = MaterialTheme.typography.labelMedium,
                            color = SlopeAmber,
                        )
                    }
                }
            }

            // North compass reset (appears whenever map is rotated)
            AnimatedVisibility(
                visible = abs(uiState.centerBearing) > 2.0,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                Surface(
                    color = ObsidianGlass,
                    shape = CircleShape,
                    modifier = Modifier
                        .border(1.dp, GlassStrokeStrong, CircleShape),
                ) {
                    IconButton(
                        onClick = {
                            isHeadingUpEnabled = false
                            viewModel.onResetNorth()
                        },
                        modifier = Modifier.testTag("north_compass_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = stringResource(R.string.cd_north_compass),
                            tint = SlopeAmber,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate((-uiState.centerBearing).toFloat()),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Fine Zoom + / - stack for pinpoint corner accuracy
            Surface(
                color = ObsidianGlass,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.border(1.dp, GlassStroke, RoundedCornerShape(16.dp)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { mapController.zoomBy(1.0) },
                        modifier = Modifier.testTag("zoom_in_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_zoom_in),
                            tint = InkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(1.dp)
                            .background(GlassStroke),
                    )
                    IconButton(
                        onClick = { mapController.zoomBy(-1.0) },
                        modifier = Modifier.testTag("zoom_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.cd_zoom_out),
                            tint = InkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // 5. Snackbar & clean bottom action dock
        if (!isCapturingForAi) Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = ObsidianCard,
                    contentColor = InkPrimary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }

            // Primary "Tambah Titik" pill: reads exact live center directly from MapLibre
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    mapController.getLiveCenter(
                        fallbackLat = uiState.centerLatitude,
                        fallbackLng = uiState.centerLongitude,
                    ) { liveLat, liveLng ->
                        viewModel.onAddPointAt(liveLat, liveLng)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LaserEmerald,
                    contentColor = ObsidianSurface,
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("add_point_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddLocationAlt,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_add_point),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    ),
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3 requested primary bottom controls: GPS / Lokasi Saya, Undo, Reset
            Surface(
                color = ObsidianGlass,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GlassStrokeStrong, RoundedCornerShape(22.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BottomDockAction(
                        icon = Icons.Rounded.MyLocation,
                        label = stringResource(R.string.action_gps),
                        isLoading = uiState.isLocatingGps,
                        tint = HydroCyan,
                        enabled = !uiState.isLocatingGps,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            requestGpsCenter()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gps_button"),
                    )

                    VerticalDockDivider()

                    BottomDockAction(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        label = stringResource(R.string.action_undo),
                        tint = if (uiState.points.isNotEmpty()) InkPrimary else InkMuted,
                        enabled = uiState.points.isNotEmpty(),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onUndoLastPoint()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("undo_button"),
                    )

                    VerticalDockDivider()

                    BottomDockAction(
                        icon = Icons.Rounded.DeleteSweep,
                        label = stringResource(R.string.action_reset),
                        tint = if (uiState.points.isNotEmpty()) DangerCoral else InkMuted,
                        enabled = uiState.points.isNotEmpty(),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onRequestReset()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reset_button"),
                    )
                }
            }
        }

        // 4b. Floating precision compass rose card (opened via CompassPill)
        CompassRoseCard(
            visible = showCompassCard && !isCapturingForAi,
            reading = compassReading,
            isHeadingUpEnabled = isHeadingUpEnabled,
            onToggleHeadingUp = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val next = !isHeadingUpEnabled
                isHeadingUpEnabled = next
                if (next && compassReading.isSensorAvailable && uiState.isMapReady) {
                    mapController.setBearing(compassReading.azimuthDegrees.toDouble())
                }
            },
            onSnapNorth = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                isHeadingUpEnabled = false
                viewModel.onResetNorth()
            },
            onDismiss = { showCompassCard = false },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 420.dp)
                .navigationBarsPadding()
                .padding(bottom = 156.dp),
        )

        // Local HD Snapshot Enhancement & Optional AI Cloud Dialog
        AiEnhanceDialog(
            state = aiEnhanceState,
            onSelectPreset = { preset ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.onSelectLocalPreset(preset)
            },
            onEnhanceWithAiCloud = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.onEnhanceWithAiCloud()
            },
            onEnhanceWithLocalHd = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.onEnhanceWithLocalHd()
            },
            onRetry = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val current = aiEnhanceState
                if (current is AiEnhanceUiState.Error && current.originalBitmap != null) {
                    viewModel.onRetryAiEnhance()
                } else {
                    viewModel.onDismissAiEnhance()
                    triggerAiSnapshot()
                }
            },
            onDismiss = viewModel::onDismissAiEnhance,
        )

        // Map style & manual sharpening picker dialog (Satelit + Gedung 3D or Satelit Saja)
        if (uiState.showCloseZoomDialog) {
            CloseZoomStyleDialog(
                selectedStyle = uiState.closeZoomStyle,
                isManualSharpEnabled = uiState.isManualSharpEnabled,
                onSelectStyle = { style ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onSelectCloseZoomStyle(style)
                    when (style) {
                        CloseZoomStyle.SATELLITE_3D -> {
                            mapController.enterCloseZoomNow(style)
                            viewModel.onShowMessage(msgSat3dOn)
                        }
                        CloseZoomStyle.OFF -> {
                            viewModel.onShowMessage(msgSimOff)
                        }
                    }
                },
                onToggleManualSharp = { enabled ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onToggleManualSharp(enabled)
                    viewModel.onShowMessage(if (enabled) msgSharpOn else msgSharpOff)
                },
                onDismiss = viewModel::onDismissCloseZoomDialog,
            )
        }

        // Manual Elevation Input / Direct Marker Edit Dialog
        uiState.editorState?.let { editor ->
            ElevationEditorDialog(
                editorState = editor,
                onSave = viewModel::onSavePointElevation,
                onMoveToCrosshair = { pointId ->
                    mapController.getLiveCenter(
                        fallbackLat = uiState.centerLatitude,
                        fallbackLng = uiState.centerLongitude,
                    ) { liveLat, liveLng ->
                        viewModel.onMovePointToCrosshair(pointId, liveLat, liveLng)
                    }
                },
                onUseDem = viewModel::onUseDemForPoint,
                onDelete = viewModel::onDeletePoint,
                onDismiss = viewModel::onDismissEditor,
            )
        }

        // Quick manual slope height dialog opened from the top badge value chip
        if (uiState.showManualHeightDialog) {
            val activeFlat = if (uiState.points.size >= 2) {
                uiState.summary.totalHorizontalMeters
            } else {
                val lastPt = uiState.points.lastOrNull()
                if (lastPt != null) {
                    com.example.math.DistanceMath.haversineMeters(
                        lastPt.latitude,
                        lastPt.longitude,
                        uiState.centerLatitude,
                        uiState.centerLongitude,
                    )
                } else {
                    0.0
                }
            }
            ManualSlopeHeightDialog(
                currentHeightMeters = uiState.manualSlopeHeightMeters,
                currentFlatDistanceMeters = activeFlat,
                onConfirm = viewModel::onSetManualSlopeHeight,
                onOpenCameraSlope = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onDismissManualHeightDialog()
                    showCameraSlope = true
                },
                onDismiss = viewModel::onDismissManualHeightDialog,
            )
        }

        // Building Height / Straight-Line Slope Calculator Dialog
        if (uiState.showSlopeCalculator) {
            val lastSeg = uiState.summary.segments.lastOrNull()
            val liveFlat = if (lastSeg != null) {
                lastSeg.horizontalMeters
            } else {
                val lastPt = uiState.points.lastOrNull()
                if (lastPt != null) {
                    com.example.math.DistanceMath.haversineMeters(
                        lastPt.latitude,
                        lastPt.longitude,
                        uiState.centerLatitude,
                        uiState.centerLongitude,
                    )
                } else {
                    80.0
                }
            }
            SlopeCalculatorDialog(
                initialHorizontalMeters = liveFlat,
                initialDeltaHeightMeters = lastSeg?.deltaElevationMeters ?: 30.0,
                canApplyToMap = uiState.points.size >= 2,
                applyTargetLabel = uiState.points.lastOrNull()?.label,
                onApplyToLastPoint = viewModel::onApplyRelativeHeightToLastPoint,
                onDismiss = viewModel::onDismissSlopeCalculator,
            )
        }

        // Elevation Profile & Points List Sheet
        if (uiState.showProfileSheet) {
            ElevationProfileSheet(
                points = uiState.points,
                summary = uiState.summary,
                samples = uiState.terrainProfile,
                isLoadingProfile = uiState.isFetchingTerrainProfile,
                onEditPoint = { pointId ->
                    viewModel.onOpenPointEditor(pointId)
                },
                onDismiss = viewModel::onDismissProfileSheet,
            )
        }

        // Reset Confirmation Dialog
        if (uiState.showResetConfirm) {
            ResetConfirmDialog(
                pointCount = uiState.points.size,
                onConfirm = viewModel::onConfirmReset,
                onDismiss = viewModel::onDismissResetConfirm,
            )
        }

        // Full-screen Camera Slope Inclinometer with telescopic mil-dot reticle
        if (showCameraSlope) {
            val activeFlat = if (uiState.points.size >= 2) {
                uiState.summary.totalHorizontalMeters
            } else {
                val lastPt = uiState.points.lastOrNull()
                if (lastPt != null) {
                    DistanceMath.haversineMeters(
                        lastPt.latitude,
                        lastPt.longitude,
                        uiState.centerLatitude,
                        uiState.centerLongitude,
                    )
                } else {
                    0.0
                }
            }
            CameraSlopeOverlay(
                horizontalDistanceMeters = activeFlat,
                pointCount = uiState.points.size,
                onApplySlopeHeight = { deltaH, angleDeg ->
                    viewModel.onSetManualSlopeHeight(deltaH)
                    showCameraSlope = false
                    val angleText = String.format(Locale.US, "%+.1f", angleDeg)
                    val deltaText = String.format(Locale.US, "%+.1f", deltaH)
                    viewModel.onShowMessage(
                        context.getString(R.string.msg_camera_slope_applied, angleText, deltaText),
                    )
                },
                onMessage = viewModel::onShowMessage,
                onClose = { showCameraSlope = false },
            )
        }
    }
}

@Composable
private fun RailIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    activeBg: Color,
    activeBorder: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        color = activeBg,
        shape = CircleShape,
        shadowElevation = 6.dp,
        modifier = Modifier.border(1.dp, activeBorder, CircleShape),
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun BottomDockAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = HydroCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VerticalDockDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(GlassStroke),
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

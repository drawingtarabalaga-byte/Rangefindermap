package com.example.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiEnhanceUiState
import com.example.ai.LocalEnhancePreset
import com.example.ai.LocalMapEnhancer
import com.example.ai.MapAiEnhancer
import com.example.math.DistanceMath
import com.example.model.CameraTarget
import com.example.model.CloseZoomStyle
import com.example.model.ElevationEditorState
import com.example.model.ImageryProvider
import com.example.model.MapMode
import com.example.model.MeasurePoint
import com.example.model.RangeFinderUiState
import com.example.model.TerrainProfileSample
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class RangeFinderViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(RangeFinderUiState())
    val uiState: StateFlow<RangeFinderUiState> = _uiState.asStateFlow()

    private val aiEnhancer = MapAiEnhancer()
    private val _aiEnhanceState = MutableStateFlow<AiEnhanceUiState>(AiEnhanceUiState.Idle)
    val aiEnhanceState: StateFlow<AiEnhanceUiState> = _aiEnhanceState.asStateFlow()
    private var lastSnapshotBitmap: Bitmap? = null
    private var captureWatchdogJob: Job? = null
    private var selectedLocalPreset: LocalEnhancePreset = LocalEnhancePreset.SHARP

    private var nextPointId = 1L
    private var nextCameraRequestId = 1L

    private val exaggerationSteps = listOf(1.0, 1.5, 2.5)

    fun onMapReady() {
        _uiState.update { it.copy(isMapReady = true) }
    }

    fun onCameraMoved(
        latitude: Double,
        longitude: Double,
        zoom: Double,
        bearing: Double,
    ) {
        _uiState.update {
            it.copy(
                centerLatitude = latitude,
                centerLongitude = longitude,
                centerZoom = zoom,
                centerBearing = bearing,
            )
        }
    }

    fun onCenterDemElevationUpdated(elevationMeters: Double?) {
        _uiState.update { it.copy(centerDemElevationMeters = elevationMeters) }
    }

    fun onTerrainProfileReceived(samples: List<TerrainProfileSample>) {
        _uiState.update {
            it.copy(
                terrainProfile = samples,
                isFetchingTerrainProfile = false,
            )
        }
    }

    /**
     * Adds a point at an exact coordinate (queried live from MapLibre when tapping Tambah Titik
     * so Point A can never get stuck at the initial startup location).
     * Does NOT block the screen with a modal popup, keeping Google Maps-style effortless flow;
     * users can drag any point or tap it anytime to edit elevation.
     */
    fun onAddPointAt(latitude: Double, longitude: Double, demOverride: Double? = null) {
        val current = _uiState.value
        val dem = demOverride ?: current.centerDemElevationMeters
        val initialElevation = dem?.let { ((it * 10.0).roundToInt() / 10.0) } ?: 0.0
        val newIndex = current.points.size
        val label = DistanceMath.pointLabelForIndex(newIndex)
        val newPoint = MeasurePoint(
            id = nextPointId++,
            label = label,
            latitude = latitude,
            longitude = longitude,
            elevationMeters = initialElevation,
            demElevationMeters = initialElevation.takeIf { dem != null },
            isManualElevation = false,
        )
        val updatedPoints = current.points + newPoint
        _uiState.update {
            it.copy(
                centerLatitude = latitude,
                centerLongitude = longitude,
                points = updatedPoints,
                summary = DistanceMath.summarize(updatedPoints, current.manualSlopeHeightMeters),
                statusMessage = null,
            )
        }
    }

    fun onAddPointAtCrosshair() {
        val current = _uiState.value
        onAddPointAt(current.centerLatitude, current.centerLongitude)
    }

    /**
     * Updates a point's position when the user drags it directly on the map.
     */
    fun onPointMoved(pointId: Long, latitude: Double, longitude: Double) {
        _uiState.update { state ->
            val updated = state.points.map { pt ->
                if (pt.id == pointId) {
                    pt.copy(latitude = latitude, longitude = longitude)
                } else {
                    pt
                }
            }
            state.copy(
                points = updated,
                summary = DistanceMath.summarize(updated, state.manualSlopeHeightMeters),
            )
        }
    }

    /**
     * Moves any existing point (including Point A) directly to the current center crosshair (+).
     */
    fun onMovePointToCrosshair(pointId: Long, latitude: Double, longitude: Double) {
        _uiState.update { state ->
            val updated = state.points.map { pt ->
                if (pt.id == pointId) {
                    pt.copy(latitude = latitude, longitude = longitude)
                } else {
                    pt
                }
            }
            state.copy(
                points = updated,
                summary = DistanceMath.summarize(updated, state.manualSlopeHeightMeters),
                editorState = null,
            )
        }
    }

    /**
     * Opens the elevation editor directly for any tapped marker on the map or in the point list.
     */
    fun onOpenPointEditor(pointId: Long) {
        val points = _uiState.value.points
        val index = points.indexOfFirst { it.id == pointId }
        if (index == -1) return
        val point = points[index]
        val prevPoint = if (index > 0) points[index - 1] else null
        val segHoriz = prevPoint?.let {
            DistanceMath.haversineMeters(it.latitude, it.longitude, point.latitude, point.longitude)
        }
        _uiState.update {
            it.copy(
                editorState = ElevationEditorState(
                    pointId = point.id,
                    label = point.label,
                    latitude = point.latitude,
                    longitude = point.longitude,
                    demElevationMeters = point.demElevationMeters,
                    initialInput = String.format(Locale.US, "%.1f", point.elevationMeters),
                    isNewPoint = false,
                    referenceLabel = prevPoint?.label,
                    referenceElevationMeters = prevPoint?.elevationMeters,
                    segmentHorizontalMeters = segHoriz,
                ),
            )
        }
    }

    fun onSavePointElevation(pointId: Long, rawInput: String) {
        val normalized = rawInput.trim().replace(',', '.')
        val parsed = normalized.toDoubleOrNull() ?: return
        val clamped = parsed.coerceIn(-500.0, 9500.0)
        _uiState.update { state ->
            val updated = state.points.map { point ->
                if (point.id == pointId) {
                    point.copy(
                        elevationMeters = clamped,
                        isManualElevation = true,
                    )
                } else {
                    point
                }
            }
            state.copy(
                points = updated,
                summary = DistanceMath.summarize(updated, state.manualSlopeHeightMeters),
                editorState = null,
            )
        }
    }

    fun onUseDemForPoint(pointId: Long) {
        _uiState.update { state ->
            val editorDem = state.editorState?.demElevationMeters
            val updated = state.points.map { point ->
                if (point.id == pointId) {
                    val dem = editorDem ?: point.demElevationMeters ?: 0.0
                    point.copy(
                        elevationMeters = (dem * 10.0).roundToInt() / 10.0,
                        demElevationMeters = dem,
                        isManualElevation = false,
                    )
                } else {
                    point
                }
            }
            state.copy(
                points = updated,
                summary = DistanceMath.summarize(updated, state.manualSlopeHeightMeters),
                editorState = null,
            )
        }
    }

    fun onDeletePoint(pointId: Long) {
        _uiState.update { state ->
            val remaining = state.points
                .filterNot { it.id == pointId }
                .mapIndexed { idx, pt -> pt.copy(label = DistanceMath.pointLabelForIndex(idx)) }
            state.copy(
                points = remaining,
                summary = DistanceMath.summarize(remaining, state.manualSlopeHeightMeters),
                editorState = null,
                terrainProfile = if (remaining.size < 2) emptyList() else state.terrainProfile,
            )
        }
    }

    fun onDismissEditor() {
        _uiState.update { it.copy(editorState = null) }
    }

    fun onUndoLastPoint() {
        _uiState.update { state ->
            if (state.points.isEmpty()) return@update state
            val updated = state.points.dropLast(1)
            state.copy(
                points = updated,
                summary = DistanceMath.summarize(updated, state.manualSlopeHeightMeters),
                editorState = null,
                terrainProfile = if (updated.size < 2) emptyList() else state.terrainProfile,
            )
        }
    }

    fun onRequestReset() {
        val current = _uiState.value
        if (current.points.isEmpty() && current.manualSlopeHeightMeters == 0.0) return
        if (current.points.size <= 1) {
            onConfirmReset()
        } else {
            _uiState.update { it.copy(showResetConfirm = true) }
        }
    }

    fun onDismissResetConfirm() {
        _uiState.update { it.copy(showResetConfirm = false) }
    }

    fun onConfirmReset() {
        _uiState.update {
            it.copy(
                points = emptyList(),
                manualSlopeHeightMeters = 0.0,
                summary = DistanceMath.summarize(emptyList(), 0.0),
                terrainProfile = emptyList(),
                editorState = null,
                showResetConfirm = false,
                showProfileSheet = false,
            )
        }
    }

    fun onSetManualSlopeHeight(heightMeters: Double) {
        val clamped = ((heightMeters.coerceIn(-5000.0, 9500.0) * 10.0).roundToInt()) / 10.0
        _uiState.update { state ->
            state.copy(
                manualSlopeHeightMeters = clamped,
                summary = DistanceMath.summarize(state.points, clamped),
                showManualHeightDialog = false,
            )
        }
    }

    fun onStepManualSlopeHeight(deltaMeters: Double) {
        _uiState.update { state ->
            val next = ((state.manualSlopeHeightMeters + deltaMeters).coerceIn(-5000.0, 9500.0) * 10.0).roundToInt() / 10.0
            state.copy(
                manualSlopeHeightMeters = next,
                summary = DistanceMath.summarize(state.points, next),
            )
        }
    }

    fun onOpenManualHeightDialog() {
        _uiState.update { it.copy(showManualHeightDialog = true) }
    }

    fun onDismissManualHeightDialog() {
        _uiState.update { it.copy(showManualHeightDialog = false) }
    }

    fun onToggleMapMode() {
        _uiState.update { state ->
            val nextMode = if (state.mapMode == MapMode.SATELLITE_2D) {
                MapMode.TERRAIN_3D
            } else {
                MapMode.SATELLITE_2D
            }
            state.copy(
                mapMode = nextMode,
                isWaterFlowEnabled = if (nextMode == MapMode.SATELLITE_2D) false else state.isWaterFlowEnabled,
            )
        }
    }

    fun onToggleImageryProvider() {
        _uiState.update { state ->
            val next = if (state.imageryProvider == ImageryProvider.GOOGLE) {
                ImageryProvider.ESRI
            } else {
                ImageryProvider.GOOGLE
            }
            state.copy(imageryProvider = next)
        }
    }

    fun onSimModeChanged(isActive: Boolean) {
        _uiState.update { state ->
            state.copy(isSim3DActive = isActive)
        }
    }

    fun onSelectCloseZoomStyle(style: CloseZoomStyle) {
        _uiState.update { state ->
            state.copy(
                closeZoomStyle = style,
                showCloseZoomDialog = false,
            )
        }
    }

    fun onOpenCloseZoomDialog() {
        _uiState.update { it.copy(showCloseZoomDialog = true) }
    }

    fun onDismissCloseZoomDialog() {
        _uiState.update { it.copy(showCloseZoomDialog = false) }
    }

    fun onStartCapturingSnapshot() {
        captureWatchdogJob?.cancel()
        _aiEnhanceState.value = AiEnhanceUiState.Capturing
        captureWatchdogJob = viewModelScope.launch {
            delay(4_000L)
            if (_aiEnhanceState.value is AiEnhanceUiState.Capturing) {
                _aiEnhanceState.value = AiEnhanceUiState.Error(
                    originalBitmap = null,
                    message = "Pengambilan gambar peta gagal atau melebihi waktu tunggu. Coba lagi.",
                )
            }
        }
    }

    fun onSnapshotBitmapReady(bitmap: Bitmap) {
        captureWatchdogJob?.cancel()
        captureWatchdogJob = null
        lastSnapshotBitmap = bitmap
        runLocalEnhancement(bitmap, selectedLocalPreset)
    }

    fun onSnapshotCaptureFailed(message: String) {
        captureWatchdogJob?.cancel()
        captureWatchdogJob = null
        _aiEnhanceState.value = AiEnhanceUiState.Error(
            originalBitmap = null,
            message = message,
            fromAiCloud = false,
        )
    }

    fun onSnapshotCaptured(dataUrl: String) {
        captureWatchdogJob?.cancel()
        captureWatchdogJob = null
        if (dataUrl.startsWith("ERR:")) {
            _aiEnhanceState.value = AiEnhanceUiState.Error(
                originalBitmap = null,
                message = "Gagal memotret peta (${dataUrl.removePrefix("ERR:")}).",
                fromAiCloud = false,
            )
            return
        }
        if (dataUrl.isBlank()) {
            _aiEnhanceState.value = AiEnhanceUiState.Error(
                originalBitmap = null,
                message = "Gagal memotret area peta. Pastikan peta sudah selesai dimuat.",
                fromAiCloud = false,
            )
            return
        }
        val bitmap = MapAiEnhancer.decodeDataUrlToBitmap(dataUrl)
        if (bitmap == null) {
            _aiEnhanceState.value = AiEnhanceUiState.Error(
                originalBitmap = null,
                message = "Format gambar tangkapan peta tidak valid. Coba ulangi.",
                fromAiCloud = false,
            )
            return
        }
        lastSnapshotBitmap = bitmap
        runLocalEnhancement(bitmap, selectedLocalPreset)
    }

    fun onSelectLocalPreset(preset: LocalEnhancePreset) {
        selectedLocalPreset = preset
        val existing = lastSnapshotBitmap ?: return
        runLocalEnhancement(existing, preset)
    }

    fun onEnhanceWithLocalHd() {
        val existing = lastSnapshotBitmap ?: return
        runLocalEnhancement(existing, selectedLocalPreset)
    }

    fun onEnhanceWithAiCloud() {
        val existing = lastSnapshotBitmap ?: return
        runAiEnhancement(existing)
    }

    fun onRetryAiEnhance() {
        val existing = lastSnapshotBitmap ?: return
        val current = _aiEnhanceState.value
        if (current is AiEnhanceUiState.Error && current.fromAiCloud) {
            runAiEnhancement(existing)
        } else {
            runLocalEnhancement(existing, selectedLocalPreset)
        }
    }

    fun onDismissAiEnhance() {
        captureWatchdogJob?.cancel()
        captureWatchdogJob = null
        _aiEnhanceState.value = AiEnhanceUiState.Idle
    }

    private fun runLocalEnhancement(bitmap: Bitmap, preset: LocalEnhancePreset) {
        val state = _uiState.value
        val isCartoon = state.isSim3DActive && state.closeZoomStyle == CloseZoomStyle.CARTOON_SIM
        val isSat3d = state.isSim3DActive && state.closeZoomStyle == CloseZoomStyle.SATELLITE_3D
        val modeLabel = when {
            isCartoon -> "Simulator 3D Kartun"
            isSat3d -> "Satelit + Gedung 3D"
            else -> "Satelit"
        }

        viewModelScope.launch {
            if (_aiEnhanceState.value !is AiEnhanceUiState.Success) {
                _aiEnhanceState.value = AiEnhanceUiState.Loading(bitmap, modeLabel, isLocalMode = true)
            }
            try {
                val enhanced = LocalMapEnhancer.enhance(
                    source = bitmap,
                    preset = preset,
                    isCartoonMode = isCartoon,
                    isSatellite3dMode = isSat3d,
                )
                _aiEnhanceState.value = AiEnhanceUiState.Success(
                    originalBitmap = bitmap,
                    enhancedBitmap = enhanced,
                    modeLabel = modeLabel,
                    isLocalMode = true,
                    preset = preset,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiEnhanceState.value = AiEnhanceUiState.Error(
                    originalBitmap = bitmap,
                    message = e.localizedMessage ?: "Gagal menajamkan gambar di perangkat.",
                    fromAiCloud = false,
                )
            }
        }
    }

    private fun runAiEnhancement(bitmap: Bitmap) {
        val state = _uiState.value
        val isCartoon = state.isSim3DActive && state.closeZoomStyle == CloseZoomStyle.CARTOON_SIM
        val isSat3d = state.isSim3DActive && state.closeZoomStyle == CloseZoomStyle.SATELLITE_3D
        val modeLabel = when {
            isCartoon -> "Simulator 3D Kartun"
            isSat3d -> "Satelit + Gedung 3D"
            else -> "Satelit"
        }

        viewModelScope.launch {
            _aiEnhanceState.value = AiEnhanceUiState.Loading(bitmap, modeLabel, isLocalMode = false)
            try {
                val enhanced = aiEnhancer.enhanceMapSnapshot(
                    originalBitmap = bitmap,
                    isCartoonMode = isCartoon,
                    isSatellite3dMode = isSat3d,
                )
                _aiEnhanceState.value = AiEnhanceUiState.Success(
                    originalBitmap = bitmap,
                    enhancedBitmap = enhanced,
                    modeLabel = modeLabel,
                    isLocalMode = false,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiEnhanceState.value = AiEnhanceUiState.Error(
                    originalBitmap = bitmap,
                    message = e.localizedMessage ?: "Gagal memperjelas area dengan AI.",
                    fromAiCloud = true,
                )
            }
        }
    }

    fun onToggleWaterFlow() {
        _uiState.update { state ->
            val nextWater = !state.isWaterFlowEnabled
            state.copy(
                mapMode = if (nextWater) MapMode.TERRAIN_3D else state.mapMode,
                isWaterFlowEnabled = nextWater,
            )
        }
    }

    fun onCycleTerrainExaggeration() {
        _uiState.update { state ->
            val currentIdx = exaggerationSteps.indexOf(state.terrainExaggeration)
            val nextIdx = if (currentIdx == -1) 0 else (currentIdx + 1) % exaggerationSteps.size
            state.copy(terrainExaggeration = exaggerationSteps[nextIdx])
        }
    }

    fun onOpenProfileSheet() {
        _uiState.update { state ->
            state.copy(
                showProfileSheet = true,
                isFetchingTerrainProfile = state.points.size >= 2,
            )
        }
    }

    fun onDismissProfileSheet() {
        _uiState.update { it.copy(showProfileSheet = false) }
    }

    fun onOpenSlopeCalculator() {
        _uiState.update { it.copy(showSlopeCalculator = true) }
    }

    fun onDismissSlopeCalculator() {
        _uiState.update { it.copy(showSlopeCalculator = false) }
    }

    /**
     * Applies a relative building/target height (Δh) onto the last point relative to the
     * previous point (e.g. A = ground, B = top of 30m building).
     */
    fun onApplyRelativeHeightToLastPoint(deltaHeightMeters: Double) {
        _uiState.update { state ->
            if (state.points.size < 2) {
                return@update state.copy(showSlopeCalculator = false)
            }
            val prev = state.points[state.points.lastIndex - 1]
            val last = state.points.last()
            val updated = state.points.dropLast(1) + last.copy(
                elevationMeters = prev.elevationMeters + deltaHeightMeters,
                isManualElevation = true,
            )
            state.copy(
                points = updated,
                summary = DistanceMath.summarize(updated),
                showSlopeCalculator = false,
            )
        }
    }

    fun onFlyToLocation(latitude: Double, longitude: Double, zoom: Double = 18.0) {
        _uiState.update {
            it.copy(
                isLocatingGps = false,
                centerLatitude = latitude,
                centerLongitude = longitude,
                centerZoom = zoom,
                pendingCameraTarget = CameraTarget(
                    latitude = latitude,
                    longitude = longitude,
                    zoom = zoom,
                    requestId = nextCameraRequestId++,
                ),
            )
        }
    }

    fun onResetNorth() {
        val current = _uiState.value
        _uiState.update {
            it.copy(
                pendingCameraTarget = CameraTarget(
                    latitude = current.centerLatitude,
                    longitude = current.centerLongitude,
                    bearing = 0.0,
                    requestId = nextCameraRequestId++,
                ),
            )
        }
    }

    fun onSetLocatingGps(isLocating: Boolean) {
        _uiState.update { it.copy(isLocatingGps = isLocating) }
    }

    fun onConsumeCameraTarget() {
        _uiState.update { it.copy(pendingCameraTarget = null) }
    }

    fun onShowMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun onClearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    /**
     * Updates the auto-fetched DEM elevation of a newly dropped point if it hasn't been manually
     * overridden yet and arrives shortly after point creation.
     */
    fun onDemElevationForPoint(pointId: Long, demElevationMeters: Double) {
        val rounded = (demElevationMeters * 10.0).roundToInt() / 10.0
        _uiState.update { state ->
            val updated = state.points.map { pt ->
                if (pt.id == pointId) {
                    val useAuto = !pt.isManualElevation && pt.demElevationMeters == null
                    pt.copy(
                        demElevationMeters = rounded,
                        elevationMeters = if (useAuto) rounded else pt.elevationMeters,
                    )
                } else {
                    pt
                }
            }
            val updatedEditor = state.editorState?.let { ed ->
                if (ed.pointId == pointId && ed.demElevationMeters == null) {
                    ed.copy(
                        demElevationMeters = rounded,
                        initialInput = if (ed.isNewPoint) {
                            String.format(Locale.US, "%.1f", rounded)
                        } else {
                            ed.initialInput
                        },
                    )
                } else {
                    ed
                }
            }
            state.copy(
                points = updated,
                summary = DistanceMath.summarize(updated, state.manualSlopeHeightMeters),
                editorState = updatedEditor,
            )
        }
    }
}

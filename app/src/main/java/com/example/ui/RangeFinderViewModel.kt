package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.math.DistanceMath
import com.example.model.CameraTarget
import com.example.model.ElevationEditorState
import com.example.model.ImageryProvider
import com.example.model.MapMode
import com.example.model.MeasurePoint
import com.example.model.RangeFinderUiState
import com.example.model.TerrainProfileSample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import kotlin.math.roundToInt

class RangeFinderViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(RangeFinderUiState())
    val uiState: StateFlow<RangeFinderUiState> = _uiState.asStateFlow()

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
     * Adds a point at the exact center crosshair (+) and opens the compact elevation input modal
     * pre-populated with the real DEM terrain elevation so users can either accept or customize it.
     */
    fun onAddPointAtCrosshair() {
        val current = _uiState.value
        val dem = current.centerDemElevationMeters
        val initialElevation = dem?.let { ((it * 10.0).roundToInt() / 10.0) } ?: 0.0
        val newIndex = current.points.size
        val label = DistanceMath.pointLabelForIndex(newIndex)
        val newPoint = MeasurePoint(
            id = nextPointId++,
            label = label,
            latitude = current.centerLatitude,
            longitude = current.centerLongitude,
            elevationMeters = initialElevation,
            demElevationMeters = initialElevation.takeIf { dem != null },
            isManualElevation = false,
        )
        val updatedPoints = current.points + newPoint
        _uiState.update {
            it.copy(
                points = updatedPoints,
                summary = DistanceMath.summarize(updatedPoints),
                editorState = ElevationEditorState(
                    pointId = newPoint.id,
                    label = newPoint.label,
                    latitude = newPoint.latitude,
                    longitude = newPoint.longitude,
                    demElevationMeters = dem,
                    initialInput = if (dem != null) {
                        String.format(Locale.US, "%.1f", initialElevation)
                    } else {
                        "0"
                    },
                    isNewPoint = true,
                ),
                statusMessage = null,
            )
        }
    }

    /**
     * Opens the elevation editor directly for any tapped marker on the map or in the point list.
     */
    fun onOpenPointEditor(pointId: Long) {
        val point = _uiState.value.points.find { it.id == pointId } ?: return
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
                summary = DistanceMath.summarize(updated),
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
                summary = DistanceMath.summarize(updated),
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
                summary = DistanceMath.summarize(remaining),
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
                summary = DistanceMath.summarize(updated),
                editorState = null,
                terrainProfile = if (updated.size < 2) emptyList() else state.terrainProfile,
            )
        }
    }

    fun onRequestReset() {
        val current = _uiState.value
        if (current.points.isEmpty()) return
        if (current.points.size == 1) {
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
                summary = DistanceMath.summarize(emptyList()),
                terrainProfile = emptyList(),
                editorState = null,
                showResetConfirm = false,
                showProfileSheet = false,
            )
        }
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

    fun onFlyToLocation(latitude: Double, longitude: Double, zoom: Double = 18.0) {
        _uiState.update {
            it.copy(
                isLocatingGps = false,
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
                summary = DistanceMath.summarize(updated),
                editorState = updatedEditor,
            )
        }
    }
}

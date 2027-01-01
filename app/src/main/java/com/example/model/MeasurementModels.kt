package com.example.model

enum class MapMode {
    SATELLITE_2D,
    TERRAIN_3D,
}

enum class ImageryProvider {
    GOOGLE,
    ESRI,
}

enum class CloseZoomStyle {
    OFF,
    SATELLITE_3D,
}

data class MeasurePoint(
    val id: Long,
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Double,
    val demElevationMeters: Double? = null,
    val isManualElevation: Boolean = false,
)

data class SegmentMeasurement(
    val from: MeasurePoint,
    val to: MeasurePoint,
    val horizontalMeters: Double,
    val deltaElevationMeters: Double,
    val slopeMeters: Double,
    val slopeAngleDegrees: Double,
    val slopeGradePercent: Double,
)

data class MeasurementSummary(
    val totalHorizontalMeters: Double = 0.0,
    val totalSlopeMeters: Double = 0.0,
    val totalElevationGainMeters: Double = 0.0,
    val totalElevationLossMeters: Double = 0.0,
    val maxSlopePercent: Double = 0.0,
    val averageSlopePercent: Double = 0.0,
    val manualSlopeHeightMeters: Double = 0.0,
    val hasElevationDifference: Boolean = false,
    val segments: List<SegmentMeasurement> = emptyList(),
)

data class TerrainProfileSample(
    val cumulativeHorizontalMeters: Double,
    val elevationMeters: Double,
    val isPointVertex: Boolean = false,
    val vertexLabel: String? = null,
)

data class ElevationEditorState(
    val pointId: Long,
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val demElevationMeters: Double?,
    val initialInput: String,
    val isNewPoint: Boolean,
    val referenceLabel: String? = null,
    val referenceElevationMeters: Double? = null,
    val segmentHorizontalMeters: Double? = null,
)

data class CameraTarget(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double? = null,
    val pitch: Double? = null,
    val bearing: Double? = null,
    val requestId: Long = 0L,
)

data class RangeFinderUiState(
    val points: List<MeasurePoint> = emptyList(),
    val summary: MeasurementSummary = MeasurementSummary(),
    val manualSlopeHeightMeters: Double = 0.0,
    val showManualHeightDialog: Boolean = false,
    val mapMode: MapMode = MapMode.SATELLITE_2D,
    val imageryProvider: ImageryProvider = ImageryProvider.GOOGLE,
    val closeZoomStyle: CloseZoomStyle = CloseZoomStyle.SATELLITE_3D,
    val isManualSharpEnabled: Boolean = true,
    val isSim3DActive: Boolean = false,
    val showCloseZoomDialog: Boolean = false,
    val isWaterFlowEnabled: Boolean = false,
    val terrainExaggeration: Double = 1.5,
    val centerLatitude: Double = -6.9175,
    val centerLongitude: Double = 107.6191,
    val centerZoom: Double = 16.0,
    val centerBearing: Double = 0.0,
    val centerDemElevationMeters: Double? = null,
    val isMapReady: Boolean = false,
    val isLocatingGps: Boolean = false,
    val isFetchingTerrainProfile: Boolean = false,
    val terrainProfile: List<TerrainProfileSample> = emptyList(),
    val editorState: ElevationEditorState? = null,
    val showProfileSheet: Boolean = false,
    val showSlopeCalculator: Boolean = false,
    val showResetConfirm: Boolean = false,
    val statusMessage: String? = null,
    val pendingCameraTarget: CameraTarget? = null,
)

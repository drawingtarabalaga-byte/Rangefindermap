package com.example.ui.map

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.CameraTarget
import com.example.model.CloseZoomStyle
import com.example.model.ImageryProvider
import com.example.model.MapMode
import com.example.model.MeasurePoint
import com.example.model.TerrainProfileSample
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MapEngineController {
    var webView: WebView? = null
    private var lastRequestedPointIds: Set<Long> = emptySet()

    fun syncPoints(points: List<MeasurePoint>) {
        val wv = webView ?: return
        val arr = JSONArray()
        points.forEach { pt ->
            arr.put(
                JSONObject().apply {
                    put("id", pt.id)
                    put("label", pt.label)
                    put("lat", pt.latitude)
                    put("lng", pt.longitude)
                    put("elev", pt.elevationMeters)
                    put("manual", pt.isManualElevation)
                },
            )
        }
        wv.evaluateJavascript("window.rfSetPoints && window.rfSetPoints($arr);", null)

        // Request real DEM elevation for newly added points whose DEM hasn't arrived yet
        val currentIds = points.map { it.id }.toSet()
        points.forEach { pt ->
            if (pt.demElevationMeters == null && !lastRequestedPointIds.contains(pt.id)) {
                wv.evaluateJavascript(
                    "window.rfFetchElevationForPoint && window.rfFetchElevationForPoint(${pt.id}, ${pt.latitude}, ${pt.longitude});",
                    null,
                )
            }
        }
        lastRequestedPointIds = currentIds
    }

    fun syncMode(mode: MapMode, exaggeration: Double) {
        val wv = webView ?: return
        val modeStr = if (mode == MapMode.TERRAIN_3D) "3D" else "2D"
        wv.evaluateJavascript("window.rfSetMode && window.rfSetMode('$modeStr', $exaggeration);", null)
    }

    fun syncProvider(provider: ImageryProvider) {
        val wv = webView ?: return
        val code = if (provider == ImageryProvider.ESRI) "ESRI" else "GOOGLE"
        wv.evaluateJavascript("window.rfSetProvider && window.rfSetProvider('$code');", null)
    }

    fun syncExaggeration(exaggeration: Double) {
        val wv = webView ?: return
        wv.evaluateJavascript("window.rfSetExaggeration && window.rfSetExaggeration($exaggeration);", null)
    }

    fun syncWaterFlow(enabled: Boolean) {
        val wv = webView ?: return
        wv.evaluateJavascript("window.rfSetWaterFlow && window.rfSetWaterFlow($enabled);", null)
    }

    fun syncCloseZoomStyle(style: CloseZoomStyle) {
        val wv = webView ?: return
        wv.evaluateJavascript("window.rfSetCloseZoomStyle && window.rfSetCloseZoomStyle('${style.name}');", null)
    }

    fun enterCloseZoomNow(style: CloseZoomStyle) {
        val wv = webView ?: return
        wv.evaluateJavascript("window.rfEnterCloseZoomNow && window.rfEnterCloseZoomNow('${style.name}');", null)
    }

    fun syncManualSharp(enabled: Boolean) {
        val wv = webView ?: return
        wv.evaluateJavascript("window.rfSetManualSharp && window.rfSetManualSharp($enabled);", null)
    }

    fun captureSnapshot() {
        val wv = webView ?: return
        wv.evaluateJavascript("window.rfCaptureSnapshot && window.rfCaptureSnapshot();", null)
    }

    /**
     * Captures the hardware-accelerated WebView directly via PixelCopy (API 26+), avoiding
     * WebGL CORS tainted-canvas errors and large base64 strings across the JS bridge.
     */
    fun captureNativeBitmap(
        activity: Activity,
        maxSide: Int = 1024,
        onResult: (Bitmap?) -> Unit,
    ) {
        val wv = webView
        if (wv == null || wv.width <= 0 || wv.height <= 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            onResult(null)
            return
        }
        val window = activity.window
        val decor = window.decorView
        val loc = IntArray(2)
        wv.getLocationInWindow(loc)
        val left = loc[0].coerceAtLeast(0)
        val top = loc[1].coerceAtLeast(0)
        val right = (loc[0] + wv.width).coerceAtMost(decor.width)
        val bottom = (loc[1] + wv.height).coerceAtMost(decor.height)
        val rectW = right - left
        val rectH = bottom - top
        if (rectW <= 0 || rectH <= 0) {
            onResult(null)
            return
        }

        val srcRect = Rect(left, top, right, bottom)
        val rawBitmap = try {
            Bitmap.createBitmap(rectW, rectH, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            onResult(null)
            return
        }

        try {
            PixelCopy.request(
                window,
                srcRect,
                rawBitmap,
                { resultCode ->
                    if (resultCode == PixelCopy.SUCCESS) {
                        val scale = min(1f, maxSide.toFloat() / max(rawBitmap.width, rawBitmap.height).toFloat())
                        val finalBitmap = if (scale < 0.99f) {
                            val outW = max(1, (rawBitmap.width * scale).roundToInt())
                            val outH = max(1, (rawBitmap.height * scale).roundToInt())
                            Bitmap.createScaledBitmap(rawBitmap, outW, outH, true).also {
                                if (it !== rawBitmap) rawBitmap.recycle()
                            }
                        } else {
                            rawBitmap
                        }
                        onResult(finalBitmap)
                    } else {
                        rawBitmap.recycle()
                        onResult(null)
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        } catch (e: Exception) {
            rawBitmap.recycle()
            onResult(null)
        }
    }

    fun flyTo(target: CameraTarget) {
        val wv = webView ?: return
        val zoomArg = target.zoom?.toString() ?: "null"
        val pitchArg = target.pitch?.toString() ?: "null"
        val bearingArg = target.bearing?.toString() ?: "null"
        wv.evaluateJavascript(
            "window.rfFlyTo && window.rfFlyTo(${target.latitude}, ${target.longitude}, $zoomArg, $pitchArg, $bearingArg);",
            null,
        )
    }

    fun zoomBy(delta: Double) {
        val wv = webView ?: return
        wv.evaluateJavascript("window.rfZoomBy && window.rfZoomBy($delta);", null)
    }

    fun setBearing(bearingDegrees: Double) {
        val wv = webView ?: return
        wv.evaluateJavascript("window.rfSetBearing && window.rfSetBearing($bearingDegrees);", null)
    }

    /**
     * Queries the exact live camera center directly from MapLibre so dropped points
     * always match the center crosshair (+) pixel without stale Kotlin state.
     */
    fun getLiveCenter(
        fallbackLat: Double,
        fallbackLng: Double,
        onResult: (Double, Double) -> Unit,
    ) {
        val wv = webView
        if (wv == null) {
            onResult(fallbackLat, fallbackLng)
            return
        }
        wv.evaluateJavascript("window.rfGetCenterJson ? window.rfGetCenterJson() : ''") { raw ->
            val parsed = runCatching {
                val cleaned = raw?.trim()?.removeSurrounding("\"")?.replace("\\\"", "\"")
                    ?: return@runCatching null
                if (cleaned.isEmpty() || cleaned == "null") return@runCatching null
                val obj = JSONObject(cleaned)
                val lat = obj.getDouble("lat")
                val lng = obj.getDouble("lng")
                if (lat.isNaN() || lng.isNaN()) null else (lat to lng)
            }.getOrNull()
            if (parsed != null) {
                onResult(parsed.first, parsed.second)
            } else {
                onResult(fallbackLat, fallbackLng)
            }
        }
    }

    fun requestTerrainProfile(points: List<MeasurePoint>) {
        val wv = webView ?: return
        val arr = JSONArray()
        points.forEach { pt ->
            arr.put(
                JSONObject().apply {
                    put("label", pt.label)
                    put("lat", pt.latitude)
                    put("lng", pt.longitude)
                    put("elev", pt.elevationMeters)
                },
            )
        }
        wv.evaluateJavascript(
            "window.rfRequestTerrainProfile && window.rfRequestTerrainProfile($arr);",
            null,
        )
    }
}

private class RangeFinderJsBridge(
    private val onReady: () -> Unit,
    private val onCameraMoved: (Double, Double, Double, Double) -> Unit,
    private val onCenterDemElevation: (Double?) -> Unit,
    private val onPointTapped: (Long) -> Unit,
    private val onPointMoved: (Long, Double, Double) -> Unit,
    private val onDemElevationForPoint: (Long, Double) -> Unit,
    private val onTerrainProfileReady: (List<TerrainProfileSample>) -> Unit,
    private val onSimModeChanged: (Boolean) -> Unit,
    private val onSnapshotCaptured: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onMapReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun onCameraMoved(lat: Double, lng: Double, zoom: Double, bearing: Double) {
        mainHandler.post { onCameraMoved(lat, lng, zoom, bearing) }
    }

    @JavascriptInterface
    fun onCenterDemElevation(elev: Double) {
        mainHandler.post {
            onCenterDemElevation(if (elev.isNaN() || elev.isInfinite()) null else elev)
        }
    }

    @JavascriptInterface
    fun onPointTapped(pointId: Long) {
        mainHandler.post { onPointTapped(pointId) }
    }

    @JavascriptInterface
    fun onPointMoved(pointId: Long, lat: Double, lng: Double) {
        mainHandler.post {
            if (!lat.isNaN() && !lng.isNaN()) {
                onPointMoved(pointId, lat, lng)
            }
        }
    }

    @JavascriptInterface
    fun onDemElevationForPoint(pointId: Long, elev: Double) {
        mainHandler.post {
            if (!elev.isNaN() && !elev.isInfinite()) {
                onDemElevationForPoint(pointId, elev)
            }
        }
    }

    @JavascriptInterface
    fun onSimModeChanged(isActive: Boolean) {
        mainHandler.post { onSimModeChanged(isActive) }
    }

    @JavascriptInterface
    fun onSnapshotCaptured(dataUrl: String) {
        mainHandler.post { onSnapshotCaptured(dataUrl) }
    }

    @JavascriptInterface
    fun onTerrainProfileReady(json: String) {
        val parsed = runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        TerrainProfileSample(
                            cumulativeHorizontalMeters = obj.optDouble("d", 0.0),
                            elevationMeters = obj.optDouble("e", 0.0),
                            isPointVertex = obj.optBoolean("v", false),
                            vertexLabel = if (obj.isNull("l")) null else obj.optString("l"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
        mainHandler.post { onTerrainProfileReady(parsed) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SatelliteMapView(
    controller: MapEngineController,
    points: List<MeasurePoint>,
    mapMode: MapMode,
    imageryProvider: ImageryProvider,
    closeZoomStyle: CloseZoomStyle,
    isManualSharpEnabled: Boolean,
    terrainExaggeration: Double,
    isWaterFlowEnabled: Boolean,
    isMapReady: Boolean,
    pendingCameraTarget: CameraTarget?,
    isFetchingProfile: Boolean,
    onMapReady: () -> Unit,
    onCameraMoved: (Double, Double, Double, Double) -> Unit,
    onCenterDemElevation: (Double?) -> Unit,
    onPointTapped: (Long) -> Unit,
    onPointMoved: (Long, Double, Double) -> Unit,
    onDemElevationForPoint: (Long, Double) -> Unit,
    onTerrainProfileReady: (List<TerrainProfileSample>) -> Unit,
    onSimModeChanged: (Boolean) -> Unit,
    onSnapshotCaptured: (String) -> Unit,
    onCameraTargetConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bridge = remember {
        RangeFinderJsBridge(
            onReady = onMapReady,
            onCameraMoved = onCameraMoved,
            onCenterDemElevation = onCenterDemElevation,
            onPointTapped = onPointTapped,
            onPointMoved = onPointMoved,
            onDemElevationForPoint = onDemElevationForPoint,
            onTerrainProfileReady = onTerrainProfileReady,
            onSimModeChanged = onSimModeChanged,
            onSnapshotCaptured = onSnapshotCaptured,
        )
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(android.graphics.Color.parseColor("#0F172A"))
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportZoom(false)
                }
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                addJavascriptInterface(bridge, "RangeFinderBridge")
                controller.webView = this
                loadUrl("file:///android_asset/map_engine.html")
            }
        },
        update = { webView ->
            controller.webView = webView
        },
    )

    LaunchedEffect(isMapReady, points) {
        if (isMapReady) {
            controller.syncPoints(points)
        }
    }

    LaunchedEffect(isMapReady, mapMode) {
        if (isMapReady) {
            controller.syncMode(mapMode, terrainExaggeration)
        }
    }

    LaunchedEffect(isMapReady, imageryProvider) {
        if (isMapReady) {
            controller.syncProvider(imageryProvider)
        }
    }

    LaunchedEffect(isMapReady, terrainExaggeration) {
        if (isMapReady) {
            controller.syncExaggeration(terrainExaggeration)
        }
    }

    LaunchedEffect(isMapReady, isWaterFlowEnabled) {
        if (isMapReady) {
            controller.syncWaterFlow(isWaterFlowEnabled)
        }
    }

    LaunchedEffect(isMapReady, closeZoomStyle) {
        if (isMapReady) {
            controller.syncCloseZoomStyle(closeZoomStyle)
        }
    }

    LaunchedEffect(isMapReady, isManualSharpEnabled) {
        if (isMapReady) {
            controller.syncManualSharp(isManualSharpEnabled)
        }
    }

    LaunchedEffect(isMapReady, pendingCameraTarget?.requestId) {
        val target = pendingCameraTarget
        if (isMapReady && target != null) {
            controller.flyTo(target)
            onCameraTargetConsumed()
        }
    }

    LaunchedEffect(isMapReady, isFetchingProfile) {
        if (isMapReady && isFetchingProfile && points.size >= 2) {
            controller.requestTerrainProfile(points)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.webView?.apply {
                stopLoading()
                removeJavascriptInterface("RangeFinderBridge")
                destroy()
            }
            controller.webView = null
        }
    }
}

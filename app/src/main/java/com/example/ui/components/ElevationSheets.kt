package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.math.DistanceMath
import com.example.model.ElevationEditorState
import com.example.model.MeasurePoint
import com.example.model.MeasurementSummary
import com.example.model.TerrainProfileSample
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.HydroCyan
import com.example.ui.theme.HydroCyanTint
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.LaserEmeraldTint
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlopeAmber
import com.example.ui.theme.SlopeAmberTint
import java.util.Locale

@Composable
fun ElevationEditorDialog(
    editorState: ElevationEditorState,
    onSave: (Long, String) -> Unit,
    onMoveToCrosshair: (Long) -> Unit,
    onUseDem: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val hasRef = editorState.referenceElevationMeters != null && editorState.referenceLabel != null
    var useRelativeMode by remember(editorState.pointId) { mutableStateOf(hasRef) }
    val initialAbs = remember(editorState.pointId, editorState.initialInput) {
        editorState.initialInput.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    }
    var inputText by remember(editorState.pointId, editorState.initialInput, useRelativeMode) {
        val value = if (useRelativeMode && editorState.referenceElevationMeters != null) {
            initialAbs - editorState.referenceElevationMeters
        } else {
            initialAbs
        }
        mutableStateOf(String.format(Locale.US, "%.1f", value))
    }

    val numericInput = inputText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    val previewDeltaH = if (useRelativeMode) {
        numericInput
    } else if (editorState.referenceElevationMeters != null) {
        numericInput - editorState.referenceElevationMeters
    } else {
        0.0
    }
    val previewAbsElevation = if (useRelativeMode && editorState.referenceElevationMeters != null) {
        editorState.referenceElevationMeters + numericInput
    } else {
        numericInput
    }

    fun stepValue(delta: Double) {
        val current = inputText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
        val next = (current + delta).coerceIn(-500.0, 9500.0)
        inputText = String.format(Locale.US, "%.1f", next)
    }

    fun commitSave() {
        onSave(editorState.pointId, String.format(Locale.US, "%.1f", previewAbsElevation))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(SlopeAmberTint, CircleShape)
                        .border(1.5.dp, SlopeAmber, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = editorState.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = SlopeAmber,
                    )
                }
                Column {
                    Text(
                        text = stringResource(
                            if (editorState.isNewPoint) {
                                R.string.title_add_point_elevation
                            } else {
                                R.string.title_edit_point_elevation
                            },
                            editorState.label,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                    )
                    Text(
                        text = "${DistanceMath.formatCoord(editorState.latitude, true)}, ${DistanceMath.formatCoord(editorState.longitude, false)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Mode tabs: relative building height (+m from prev point) vs absolute mdpl
                if (hasRef) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (useRelativeMode) SlopeAmberTint else ObsidianSurface)
                                .border(
                                    1.dp,
                                    if (useRelativeMode) SlopeAmber.copy(alpha = 0.7f) else GlassStroke,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { useRelativeMode = true }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Tinggi dari ${editorState.referenceLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (useRelativeMode) SlopeAmber else InkSecondary,
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (!useRelativeMode) HydroCyanTint else ObsidianSurface)
                                .border(
                                    1.dp,
                                    if (!useRelativeMode) HydroCyan.copy(alpha = 0.7f) else GlassStroke,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { useRelativeMode = false }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Tinggi mdpl",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!useRelativeMode) HydroCyan else InkSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = {
                        Text(
                            if (useRelativeMode && editorState.referenceLabel != null) {
                                "Beda tinggi / tinggi gedung (m)"
                            } else {
                                stringResource(R.string.hint_elevation_meters)
                            },
                        )
                    },
                    suffix = { Text("m", color = SlopeAmber) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { commitSave() },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SlopeAmber,
                        unfocusedBorderColor = GlassStroke,
                        focusedLabelColor = SlopeAmber,
                        unfocusedLabelColor = InkSecondary,
                        cursorColor = SlopeAmber,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("elevation_input_field"),
                )

                // Live straight-line preview when editing Point B+
                if (editorState.segmentHorizontalMeters != null && editorState.segmentHorizontalMeters > 0.1) {
                    val flat = editorState.segmentHorizontalMeters
                    val slope = DistanceMath.slopeDistanceMeters(flat, previewDeltaH)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LaserEmeraldTint, RoundedCornerShape(12.dp))
                            .border(1.dp, LaserEmerald.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Datar ${String.format(Locale.US, "%.1f", flat)} m",
                            style = MaterialTheme.typography.labelSmall,
                            color = LaserEmerald,
                        )
                        Text(
                            text = "Garis Miring ${String.format(Locale.US, "%.2f", slope)} m",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlopeAmber,
                        )
                    }
                }

                // Quick precision elevation steppers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StepperChip(label = "-10", onClick = { stepValue(-10.0) }, modifier = Modifier.weight(1f))
                    StepperChip(label = "-1", onClick = { stepValue(-1.0) }, modifier = Modifier.weight(1f))
                    StepperChip(label = "+1", onClick = { stepValue(1.0) }, modifier = Modifier.weight(1f))
                    StepperChip(label = "+10", onClick = { stepValue(10.0) }, modifier = Modifier.weight(1f))
                }

                // One-tap move pin to center crosshair (+)
                if (!editorState.isNewPoint) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianSurface)
                            .border(1.dp, GlassStroke, RoundedCornerShape(12.dp))
                            .clickable { onMoveToCrosshair(editorState.pointId) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = LaserEmerald,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pindahkan ${editorState.label} ke tengah bidik (+)",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkPrimary,
                            )
                        }
                    }
                }

                if (editorState.demElevationMeters != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(HydroCyanTint)
                            .border(1.dp, HydroCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .clickable { onUseDem(editorState.pointId) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terrain,
                                contentDescription = null,
                                tint = HydroCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.hint_dem_source,
                                    DistanceMath.formatElevation(editorState.demElevationMeters),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = stringResource(R.string.action_use_dem),
                            style = MaterialTheme.typography.labelSmall,
                            color = HydroCyan,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { commitSave() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LaserEmerald,
                    contentColor = ObsidianSurface,
                ),
                modifier = Modifier.testTag("save_elevation_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!editorState.isNewPoint) {
                    IconButton(
                        onClick = { onDelete(editorState.pointId) },
                        modifier = Modifier.testTag("delete_point_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete_point),
                            tint = DangerCoral,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = InkSecondary)
                }
            }
        },
    )
}

@Composable
private fun StepperChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .border(1.dp, GlassStroke, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (label.startsWith("-")) Icons.Rounded.Remove else Icons.Rounded.Add,
                    contentDescription = null,
                    tint = InkSecondary,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = label.removePrefix("-").removePrefix("+") + "m",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElevationProfileSheet(
    points: List<MeasurePoint>,
    summary: MeasurementSummary,
    samples: List<TerrainProfileSample>,
    isLoadingProfile: Boolean,
    onEditPoint: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianCard,
        contentColor = InkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.title_profile_sheet),
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = InkSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (points.size < 2) {
                Text(
                    text = stringResource(R.string.desc_profile_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                // Comparison cards: Flat Haversine vs 3D Pythagorean Slope Distance
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryMetricCard(
                        title = stringResource(R.string.label_flat_distance),
                        value = DistanceMath.formatDistanceInline(summary.totalHorizontalMeters),
                        accent = LaserEmerald,
                        bgTint = LaserEmeraldTint,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetricCard(
                        title = stringResource(R.string.label_slope_distance),
                        value = DistanceMath.formatDistanceInline(summary.totalSlopeMeters),
                        accent = SlopeAmber,
                        bgTint = SlopeAmberTint,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Real DEM contour & straight-slope Elevation Profile Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .background(ObsidianSurface, RoundedCornerShape(18.dp))
                        .border(1.dp, GlassStroke, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                ) {
                    if (isLoadingProfile) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(
                                color = HydroCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.msg_terrain_loading),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                            )
                        }
                    } else {
                        ElevationProfileChart(
                            samples = samples,
                            points = points,
                            summary = summary,
                            modifier = Modifier.fillMaxWidth().height(148.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Legend row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(color = HydroCyan, label = "Kontur DEM Asli")
                    LegendDot(color = SlopeAmber, label = "Garis Miring 3D (Pythagoras)")
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // Scrollable editable points list
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((points.size * 78).coerceIn(78, 270).dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(points, key = { _, pt -> pt.id }) { idx, pt ->
                    val segInfo = if (idx > 0 && idx - 1 < summary.segments.size) {
                        summary.segments[idx - 1]
                    } else {
                        null
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianSurface)
                            .border(1.dp, GlassStroke, RoundedCornerShape(14.dp))
                            .clickable { onEditPoint(pt.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(
                                    if (pt.isManualElevation) SlopeAmberTint else LaserEmeraldTint,
                                    CircleShape,
                                )
                                .border(
                                    1.5.dp,
                                    if (pt.isManualElevation) SlopeAmber else LaserEmerald,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (pt.isManualElevation) SlopeAmber else LaserEmerald,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${DistanceMath.formatCoord(pt.latitude, true)}  ${DistanceMath.formatCoord(pt.longitude, false)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (segInfo != null) {
                                Text(
                                    text = "Datar ${DistanceMath.formatDistanceInline(segInfo.horizontalMeters)} · Δh ${DistanceMath.formatSignedElevation(segInfo.deltaElevationMeters)}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "3D √(${String.format(Locale.US, "%.1f", segInfo.horizontalMeters)}² + ${String.format(Locale.US, "%.1f", kotlin.math.abs(segInfo.deltaElevationMeters))}²) = ${DistanceMath.formatDistanceInline(segInfo.slopeMeters)} (${String.format(Locale.US, "%.1f°", segInfo.slopeAngleDegrees)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LaserEmerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${DistanceMath.formatElevation(pt.elevationMeters)} m",
                                style = MaterialTheme.typography.labelLarge,
                                color = SlopeAmber,
                            )
                            Text(
                                text = if (pt.isManualElevation) "Manual" else "DEM",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pt.isManualElevation) SlopeAmber.copy(alpha = 0.78f) else HydroCyan,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_point),
                            tint = InkSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    accent: Color,
    bgTint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(bgTint, RoundedCornerShape(14.dp))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.labelSmall, color = accent)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    }
}

@Composable
private fun ElevationProfileChart(
    samples: List<TerrainProfileSample>,
    points: List<MeasurePoint>,
    summary: MeasurementSummary,
    modifier: Modifier = Modifier,
) {
    // Build vertex positions from cumulative horizontal distances
    val vertexData = remember(points, summary) {
        val list = mutableListOf<Pair<Double, Double>>()
        var dist = 0.0
        if (points.isNotEmpty()) {
            list += 0.0 to points.first().elevationMeters
            summary.segments.forEach { seg ->
                dist += seg.horizontalMeters
                list += dist to seg.to.elevationMeters
            }
        }
        list
    }

    val curveSamples = remember(samples, vertexData) {
        if (samples.size >= 2) {
            samples
        } else {
            vertexData.map { (d, e) -> TerrainProfileSample(d, e, isPointVertex = true) }
        }
    }

    val minElev = remember(curveSamples, vertexData) {
        val all = curveSamples.map { it.elevationMeters } + vertexData.map { it.second }
        (all.minOrNull() ?: 0.0) - 2.0
    }
    val maxElev = remember(curveSamples, vertexData) {
        val all = curveSamples.map { it.elevationMeters } + vertexData.map { it.second }
        val mx = all.maxOrNull() ?: 10.0
        if (mx - minElev < 5.0) minElev + 5.0 else mx + 2.0
    }
    val totalDist = remember(vertexData) {
        (vertexData.lastOrNull()?.first ?: 1.0).coerceAtLeast(1.0)
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            val w = size.width
            val h = size.height
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val chartH = (h - padTop - padBottom).coerceAtLeast(1f)

            fun xFor(d: Double) = ((d / totalDist) * w).toFloat()
            fun yFor(e: Double) = (padTop + chartH * (1f - ((e - minElev) / (maxElev - minElev)))).toFloat()

            // Horizontal guide lines
            for (g in 0..3) {
                val gy = padTop + chartH * (g / 3f)
                drawLine(
                    color = GlassStroke,
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            // Filled DEM terrain contour area
            if (curveSamples.size >= 2) {
                val fillPath = Path()
                val strokePath = Path()
                curveSamples.forEachIndexed { idx, s ->
                    val px = xFor(s.cumulativeHorizontalMeters)
                    val py = yFor(s.elevationMeters)
                    if (idx == 0) {
                        fillPath.moveTo(px, h)
                        fillPath.lineTo(px, py)
                        strokePath.moveTo(px, py)
                    } else {
                        fillPath.lineTo(px, py)
                        strokePath.lineTo(px, py)
                    }
                }
                fillPath.lineTo(xFor(curveSamples.last().cumulativeHorizontalMeters), h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            HydroCyan.copy(alpha = 0.42f),
                            HydroCyan.copy(alpha = 0.04f),
                        ),
                    ),
                )
                drawPath(
                    path = strokePath,
                    color = HydroCyan,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Straight 3D Pythagorean slope line connecting points A -> B -> C
            if (vertexData.size >= 2) {
                val slopePath = Path()
                vertexData.forEachIndexed { idx, (d, e) ->
                    val px = xFor(d)
                    val py = yFor(e)
                    if (idx == 0) slopePath.moveTo(px, py) else slopePath.lineTo(px, py)
                }
                drawPath(
                    path = slopePath,
                    color = SlopeAmber,
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    ),
                )
            }

            // Vertex marker circles
            vertexData.forEach { (d, e) ->
                val cx = xFor(d)
                val cy = yFor(e)
                drawCircle(ObsidianSurface, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
                drawCircle(SlopeAmber, radius = 3.6.dp.toPx(), center = Offset(cx, cy))
            }
        }

        // Min / Max elevation annotations
        Text(
            text = "${DistanceMath.formatElevation(maxElev - 2.0)} m",
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Text(
            text = "${DistanceMath.formatElevation(minElev + 2.0)} m",
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            modifier = Modifier.align(Alignment.BottomStart),
        )
        Text(
            text = DistanceMath.formatDistanceInline(totalDist),
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
fun ResetConfirmDialog(
    pointCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        shape = RoundedCornerShape(24.dp),
        title = { Text(stringResource(R.string.title_reset_confirm)) },
        text = { Text(stringResource(R.string.desc_reset_confirm, pointCount)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DangerCoral,
                    contentColor = InkPrimary,
                ),
                modifier = Modifier.testTag("confirm_reset_button"),
            ) {
                Text(stringResource(R.string.action_confirm_reset))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassStroke),
            ) {
                Text(stringResource(R.string.action_cancel), color = InkPrimary)
            }
        },
    )
}

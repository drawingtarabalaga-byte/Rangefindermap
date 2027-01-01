package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.math.DistanceMath
import com.example.model.MapMode
import com.example.model.MeasurePoint
import com.example.model.MeasurementSummary
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GlassStrokeStrong
import com.example.ui.theme.HydroCyan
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

@Composable
fun FloatingDistanceBadge(
    summary: MeasurementSummary,
    pointCount: Int,
    lastPoint: MeasurePoint?,
    centerLatitude: Double,
    centerLongitude: Double,
    centerDemElevationMeters: Double?,
    manualSlopeHeightMeters: Double,
    mapMode: MapMode,
    onBadgeClick: () -> Unit,
    onToggleMapMode: () -> Unit,
    onStepManualHeight: (Double) -> Unit,
    onOpenManualHeightDialog: () -> Unit,
    onOpenCameraSlope: () -> Unit,
    onResetManualHeight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Live preview distance from last placed point to the center crosshair (+)
    val liveFlatMeters = remember(lastPoint, centerLatitude, centerLongitude) {
        if (lastPoint != null) {
            DistanceMath.haversineMeters(
                lastPoint.latitude,
                lastPoint.longitude,
                centerLatitude,
                centerLongitude,
            )
        } else {
            0.0
        }
    }
    val liveDeltaH = remember(lastPoint, centerDemElevationMeters, manualSlopeHeightMeters) {
        val base = if (lastPoint != null && centerDemElevationMeters != null) {
            centerDemElevationMeters - lastPoint.elevationMeters
        } else {
            0.0
        }
        base + manualSlopeHeightMeters
    }
    val liveSlopeMeters = remember(liveFlatMeters, liveDeltaH) {
        DistanceMath.slopeDistanceMeters(liveFlatMeters, liveDeltaH)
    }

    val flatTotal = if (pointCount >= 2) summary.totalHorizontalMeters else liveFlatMeters
    val slopeTotal = if (pointCount >= 2) summary.totalSlopeMeters else liveSlopeMeters
    val (flatNum, flatUnit) = DistanceMath.formatDistanceValue(flatTotal)
    val (slopeNum, slopeUnit) = DistanceMath.formatDistanceValue(slopeTotal)
    val slopeExtraMeters = (slopeTotal - flatTotal).coerceAtLeast(0.0)
    val hasManualHeight = abs(manualSlopeHeightMeters) >= 0.05

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            color = ObsidianGlass,
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (hasManualHeight || (pointCount >= 2 && summary.hasElevationDifference)) {
                        SlopeAmber.copy(alpha = 0.65f)
                    } else {
                        GlassStrokeStrong
                    },
                    shape = RoundedCornerShape(22.dp),
                )
                .clip(RoundedCornerShape(22.dp))
                .testTag("floating_distance_badge"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                // Top tappable readout row (opens Elevation Profile sheet)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onBadgeClick),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (pointCount == 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(LaserEmeraldTint, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Straighten,
                                    contentDescription = null,
                                    tint = LaserEmerald,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.label_total_distance),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "0.00 Meter",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp,
                                    ),
                                    color = InkPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                    } else {
                        DistanceMetricBox(
                            title = if (pointCount == 1) "Datar → +" else "Jarak Datar",
                            valueNum = flatNum,
                            valueUnit = if (flatUnit == "Kilometer") "km" else "m",
                            accent = if (pointCount == 1) HydroCyan else LaserEmerald,
                            bgTint = if (pointCount == 1) HydroCyan.copy(alpha = 0.14f) else LaserEmeraldTint,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("flat_distance_readout"),
                        )

                        DistanceMetricBox(
                            title = if (pointCount == 1) "Miring 3D → +" else "Jarak Miring 3D",
                            valueNum = slopeNum,
                            valueUnit = if (slopeUnit == "Kilometer") "km" else "m",
                            accent = SlopeAmber,
                            bgTint = SlopeAmberTint,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("slope_distance_readout"),
                        )
                    }

                    // Compact 2D / 3D Mode Switcher (48dp touch target)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (mapMode == MapMode.TERRAIN_3D) SlopeAmberTint else ObsidianGlass.copy(alpha = 0.65f),
                            )
                            .border(
                                1.dp,
                                if (mapMode == MapMode.TERRAIN_3D) SlopeAmber.copy(alpha = 0.72f) else GlassStroke,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable(onClick = onToggleMapMode)
                            .padding(horizontal = 11.dp, vertical = 14.dp)
                            .testTag("toggle_map_mode_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Terrain,
                                contentDescription = null,
                                tint = if (mapMode == MapMode.TERRAIN_3D) SlopeAmber else InkPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (mapMode == MapMode.TERRAIN_3D) "3D" else "2D",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (mapMode == MapMode.TERRAIN_3D) SlopeAmber else InkPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Inline Manual Slope Height Control (always visible right on the main screen!)
                Spacer(modifier = Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(GlassStroke),
                )
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Height,
                            contentDescription = null,
                            tint = if (hasManualHeight) SlopeAmber else InkSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Tinggi Kemiringan",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasManualHeight) SlopeAmber else InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (hasManualHeight) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianSurface)
                                    .border(1.dp, GlassStroke, CircleShape)
                                    .clickable(onClick = onResetManualHeight)
                                    .testTag("manual_height_clear_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Reset tinggi manual",
                                    tint = InkSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianSurface)
                                .border(1.dp, GlassStroke, RoundedCornerShape(8.dp))
                                .clickable { onStepManualHeight(-1.0) }
                                .testTag("manual_height_minus_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Kurangi tinggi 1 meter",
                                tint = InkPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }

                        // Tappable value pill opens numeric keypad dialog for exact input (e.g. 30 m)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (hasManualHeight) SlopeAmberTint else ObsidianSurface)
                                .border(
                                    1.dp,
                                    if (hasManualHeight) SlopeAmber.copy(alpha = 0.72f) else GlassStrokeStrong,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable(onClick = onOpenManualHeightDialog)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("manual_height_value_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            val sign = if (manualSlopeHeightMeters > 0.0) "+" else ""
                            Text(
                                text = "$sign${String.format(Locale.US, "%.1f", manualSlopeHeightMeters)} m",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (hasManualHeight) SlopeAmber else InkPrimary,
                                maxLines = 1,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianSurface)
                                .border(1.dp, GlassStroke, RoundedCornerShape(8.dp))
                                .clickable { onStepManualHeight(1.0) }
                                .testTag("manual_height_plus_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah tinggi 1 meter",
                                tint = InkPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LaserEmeraldTint)
                                .border(1.dp, LaserEmerald.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenCameraSlope)
                                .testTag("camera_slope_badge_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = stringResource(R.string.cd_open_camera_slope),
                                tint = LaserEmerald,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                // Compact status / breakdown footer
                AnimatedVisibility(visible = pointCount < 2) {
                    Text(
                        text = if (pointCount == 0) {
                            stringResource(R.string.hint_tap_to_start)
                        } else {
                            stringResource(R.string.hint_add_second_point)
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = InkSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                AnimatedVisibility(visible = pointCount >= 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onBadgeClick)
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (abs(slopeExtraMeters) >= 0.01) {
                                Text(
                                    text = "+${String.format(Locale.US, "%.2f", slopeExtraMeters)}m miring",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlopeAmber,
                                    maxLines = 1,
                                )
                            }
                            if (summary.hasElevationDifference) {
                                Text(
                                    text = String.format(Locale.US, "%.1f%%", summary.averageSlopePercent),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkPrimary.copy(alpha = 0.85f),
                                    maxLines = 1,
                                )
                            } else {
                                Text(
                                    text = "Ketuk untuk profil & edit titik",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = stringResource(R.string.cd_open_profile),
                                tint = LaserEmerald,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = stringResource(R.string.label_points_count, pointCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = LaserEmerald,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DistanceMetricBox(
    title: String,
    valueNum: String,
    valueUnit: String,
    accent: Color,
    bgTint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(bgTint, RoundedCornerShape(14.dp))
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = valueNum,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                ),
                color = InkPrimary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = valueUnit,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier.padding(bottom = 2.dp),
                maxLines = 1,
            )
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.math.DistanceMath
import com.example.model.MapMode
import com.example.model.MeasurementSummary
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GlassStrokeStrong
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.LaserEmeraldTint
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlopeAmber
import com.example.ui.theme.SlopeAmberTint
import java.util.Locale

@Composable
fun FloatingDistanceBadge(
    summary: MeasurementSummary,
    pointCount: Int,
    mapMode: MapMode,
    onBadgeClick: () -> Unit,
    onToggleMapMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showSlopePrimary = summary.hasElevationDifference && pointCount >= 2
    val (primaryNum, primaryUnit) = DistanceMath.formatDistanceValue(
        if (showSlopePrimary) summary.totalSlopeMeters else summary.totalHorizontalMeters,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .padding(horizontal = 16.dp),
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
                    color = if (showSlopePrimary) SlopeAmber.copy(alpha = 0.55f) else GlassStrokeStrong,
                    shape = RoundedCornerShape(22.dp),
                )
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onBadgeClick)
                .testTag("floating_distance_badge"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Main live total distance readout
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    color = if (showSlopePrimary) SlopeAmberTint else LaserEmeraldTint,
                                    shape = RoundedCornerShape(12.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (showSlopePrimary) Icons.Rounded.Terrain else Icons.Rounded.Straighten,
                                contentDescription = null,
                                tint = if (showSlopePrimary) SlopeAmber else LaserEmerald,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = when {
                                    pointCount == 0 -> stringResource(R.string.label_total_distance)
                                    pointCount == 1 -> stringResource(R.string.label_points_count, pointCount)
                                    showSlopePrimary -> stringResource(R.string.label_slope_distance)
                                    else -> stringResource(R.string.label_flat_distance)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showSlopePrimary) SlopeAmber else InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            AnimatedContent(
                                targetState = "$primaryNum $primaryUnit",
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "total_distance_anim",
                            ) { labelText ->
                                Row(verticalAlignment = Alignment.Bottom) {
                                    val parts = labelText.split(" ")
                                    Text(
                                        text = parts.firstOrNull().orEmpty(),
                                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp, lineHeight = 28.sp),
                                        color = InkPrimary,
                                        maxLines = 1,
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = parts.getOrNull(1).orEmpty(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = if (showSlopePrimary) SlopeAmber else LaserEmerald,
                                        modifier = Modifier.padding(bottom = 3.dp),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Compact 2D / 3D Mode Switcher (48dp touch target)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (mapMode == MapMode.TERRAIN_3D) SlopeAmberTint else ObsidianGlass.copy(alpha = 0.6f),
                            )
                            .border(
                                1.dp,
                                if (mapMode == MapMode.TERRAIN_3D) SlopeAmber.copy(alpha = 0.7f) else GlassStroke,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable(onClick = onToggleMapMode)
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("toggle_map_mode_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Terrain,
                                contentDescription = null,
                                tint = if (mapMode == MapMode.TERRAIN_3D) SlopeAmber else InkPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (mapMode == MapMode.TERRAIN_3D) "3D" else "2D",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (mapMode == MapMode.TERRAIN_3D) SlopeAmber else InkPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Helpful micro-hint when 0 or 1 point, OR flat vs slope telemetry breakdown when >= 2 points
                AnimatedVisibility(visible = pointCount < 2) {
                    Text(
                        text = if (pointCount == 0) {
                            stringResource(R.string.hint_tap_to_start)
                        } else {
                            stringResource(R.string.hint_add_second_point)
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                        color = InkSecondary,
                        modifier = Modifier.padding(top = 6.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                AnimatedVisibility(visible = pointCount >= 2) {
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(GlassStroke),
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Datar ${DistanceMath.formatDistanceInline(summary.totalHorizontalMeters)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                )
                                if (summary.totalElevationGainMeters > 0.05) {
                                    Text(
                                        text = "↑${DistanceMath.formatElevation(summary.totalElevationGainMeters)}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LaserEmerald,
                                        maxLines = 1,
                                    )
                                }
                                if (summary.totalElevationLossMeters > 0.05) {
                                    Text(
                                        text = "↓${DistanceMath.formatElevation(summary.totalElevationLossMeters)}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlopeAmber,
                                        maxLines = 1,
                                    )
                                }
                                if (showSlopePrimary) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", summary.averageSlopePercent),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkPrimary.copy(alpha = 0.85f),
                                        maxLines = 1,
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
}

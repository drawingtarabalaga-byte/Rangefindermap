package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChangeHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.math.DistanceMath
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.HydroCyan
import com.example.ui.theme.HydroCyanTint
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlopeAmber
import com.example.ui.theme.SlopeAmberTint
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Interactive right-triangle calculator for line-of-sight / slope distance:
 * e.g. horizontal distance to a building = 80m, building height = 30m -> straight line = 85.44m.
 */
@Composable
fun SlopeCalculatorDialog(
    initialHorizontalMeters: Double,
    initialDeltaHeightMeters: Double,
    canApplyToMap: Boolean,
    applyTargetLabel: String?,
    onApplyToLastPoint: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var flatInput by remember(initialHorizontalMeters) {
        mutableStateOf(
            if (initialHorizontalMeters >= 0.1) {
                String.format(Locale.US, "%.1f", initialHorizontalMeters)
            } else {
                "80"
            },
        )
    }
    var heightInput by remember(initialDeltaHeightMeters) {
        mutableStateOf(
            if (abs(initialDeltaHeightMeters) >= 0.1) {
                String.format(Locale.US, "%.1f", initialDeltaHeightMeters)
            } else {
                "30"
            },
        )
    }

    val flatMeters = flatInput.trim().replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val heightMeters = heightInput.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    val straightLineMeters = DistanceMath.slopeDistanceMeters(flatMeters, heightMeters)
    val extraMeters = (straightLineMeters - flatMeters).coerceAtLeast(0.0)
    val angleDeg = if (flatMeters > 0.001) {
        Math.toDegrees(atan2(abs(heightMeters), flatMeters))
    } else {
        0.0
    }
    val gradePct = if (flatMeters > 0.001) {
        (abs(heightMeters) / flatMeters) * 100.0
    } else {
        0.0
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
                        .background(SlopeAmberTint, RoundedCornerShape(10.dp))
                        .border(1.dp, SlopeAmber.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChangeHistory,
                        contentDescription = null,
                        tint = SlopeAmber,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column {
                    Text(
                        text = "Hitung Garis Miring",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                    )
                    Text(
                        text = "Perangkat ke puncak gedung / lereng",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Visual Right-Triangle Diagram
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                        .background(ObsidianSurface, RoundedCornerShape(16.dp))
                        .border(1.dp, GlassStroke, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                        val left = 18.dp.toPx()
                        val right = size.width - 24.dp.toPx()
                        val bottom = size.height - 10.dp.toPx()
                        val maxRise = size.height - 22.dp.toPx()
                        val ratio = if (flatMeters > 0.01) {
                            (abs(heightMeters) / flatMeters).toFloat().coerceIn(0.22f, 1.0f)
                        } else {
                            0.5f
                        }
                        val top = bottom - (maxRise * ratio)

                        val ptA = Offset(left, bottom)
                        val ptCorner = Offset(right, bottom)
                        val ptTop = Offset(right, top)

                        // Angle arc at device corner A
                        val arcR = 26.dp.toPx()
                        val angleRad = atan2((bottom - top).toDouble(), (right - left).toDouble())
                        val sweepDeg = Math.toDegrees(angleRad).toFloat()
                        drawArc(
                            color = HydroCyan.copy(alpha = 0.7f),
                            startAngle = -sweepDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = Offset(ptA.x - arcR, ptA.y - arcR),
                            size = Size(arcR * 2, arcR * 2),
                            style = Stroke(width = 1.6.dp.toPx()),
                        )

                        // Right-angle square marker
                        val sq = 8.dp.toPx()
                        drawLine(GlassStroke, Offset(right - sq, bottom), Offset(right - sq, bottom - sq), 1.2.dp.toPx())
                        drawLine(GlassStroke, Offset(right - sq, bottom - sq), Offset(right, bottom - sq), 1.2.dp.toPx())

                        // Flat horizontal base (Jarak Datar)
                        drawLine(
                            color = LaserEmerald,
                            start = ptA,
                            end = ptCorner,
                            strokeWidth = 2.8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )

                        // Vertical building / height wall
                        drawLine(
                            color = HydroCyan,
                            start = ptCorner,
                            end = ptTop,
                            strokeWidth = 3.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f),
                            cap = StrokeCap.Round,
                        )

                        // Diagonal straight line (Hypotenuse / Jarak Miring)
                        drawLine(
                            color = SlopeAmber,
                            start = ptA,
                            end = ptTop,
                            strokeWidth = 3.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )

                        // Endpoint dots
                        drawCircle(LaserEmerald, radius = 4.5.dp.toPx(), center = ptA)
                        drawCircle(HydroCyan, radius = 4.dp.toPx(), center = ptCorner)
                        drawCircle(SlopeAmber, radius = 5.dp.toPx(), center = ptTop)
                    }

                    // Diagram numeric labels
                    Text(
                        text = "${String.format(Locale.US, "%.1f", flatMeters)} m",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = LaserEmerald,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", abs(heightMeters))} m",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = HydroCyan,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f°", angleDeg)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HydroCyan,
                        modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 14.dp, start = 2.dp),
                    )
                }

                // Result summary card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SlopeAmberTint, RoundedCornerShape(14.dp))
                        .border(1.dp, SlopeAmber.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Total Garis Lurus (Miring)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlopeAmber,
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = String.format(Locale.US, "%.2f", straightLineMeters),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                            ),
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Meter",
                            style = MaterialTheme.typography.titleSmall,
                            color = SlopeAmber,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                    Text(
                        text = "√(${String.format(Locale.US, "%.1f", flatMeters)}² + ${String.format(Locale.US, "%.1f", abs(heightMeters))}²) · +${String.format(Locale.US, "%.2f", extraMeters)} m (${String.format(Locale.US, "%.1f%%", gradePct)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                    )
                }

                // Two crisp input fields
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = flatInput,
                        onValueChange = { flatInput = it },
                        label = { Text("Datar (m)", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LaserEmerald,
                            unfocusedBorderColor = GlassStroke,
                            focusedLabelColor = LaserEmerald,
                            unfocusedLabelColor = InkSecondary,
                            cursorColor = LaserEmerald,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("slope_calc_flat_input"),
                    )

                    OutlinedTextField(
                        value = heightInput,
                        onValueChange = { heightInput = it },
                        label = { Text("Tinggi (m)", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HydroCyan,
                            unfocusedBorderColor = GlassStroke,
                            focusedLabelColor = HydroCyan,
                            unfocusedLabelColor = InkSecondary,
                            cursorColor = HydroCyan,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("slope_calc_height_input"),
                    )
                }
            }
        },
        confirmButton = {
            if (canApplyToMap && applyTargetLabel != null) {
                Button(
                    onClick = { onApplyToLastPoint(heightMeters) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlopeAmber,
                        contentColor = ObsidianSurface,
                    ),
                    modifier = Modifier.testTag("apply_slope_height_button"),
                ) {
                    Text("Terapkan ke $applyTargetLabel")
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LaserEmerald,
                        contentColor = ObsidianSurface,
                    ),
                ) {
                    Text("Selesai")
                }
            }
        },
        dismissButton = {
            if (canApplyToMap) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, GlassStroke),
                ) {
                    Text("Tutup", color = InkSecondary)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = Color.Transparent)
                }
            }
        },
    )
}

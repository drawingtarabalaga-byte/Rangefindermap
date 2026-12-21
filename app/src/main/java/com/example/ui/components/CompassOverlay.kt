package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.location.CompassReading
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GlassStrokeStrong
import com.example.ui.theme.HydroCyan
import com.example.ui.theme.HydroCyanTint
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.LaserEmeraldTint
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlopeAmber
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Compact live compass pill sitting cleanly over the satellite map showing a rotating North
 * needle and live azimuth degrees + Indonesian cardinal direction.
 */
@Composable
fun CompassPill(
    reading: CompassReading,
    isHeadingUpEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ObsidianGlass,
        shape = RoundedCornerShape(999.dp),
        shadowElevation = 6.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(
                width = 1.dp,
                color = if (isHeadingUpEnabled) HydroCyan.copy(alpha = 0.72f) else GlassStrokeStrong,
                shape = RoundedCornerShape(999.dp),
            )
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag("compass_pill_button"),
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(ObsidianSurface, CircleShape)
                    .border(1.dp, GlassStroke, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val tip = size.height * 0.44f
                    val halfW = size.width * 0.16f

                    rotate(degrees = -reading.azimuthDegrees, pivot = Offset(cx, cy)) {
                        // North needle (coral red)
                        val northPath = Path().apply {
                            moveTo(cx, cy - tip)
                            lineTo(cx - halfW, cy)
                            lineTo(cx + halfW, cy)
                            close()
                        }
                        drawPath(northPath, DangerCoral)

                        // South needle (muted white)
                        val southPath = Path().apply {
                            moveTo(cx, cy + tip)
                            lineTo(cx - halfW, cy)
                            lineTo(cx + halfW, cy)
                            close()
                        }
                        drawPath(southPath, InkPrimary.copy(alpha = 0.75f))
                    }
                    drawCircle(ObsidianSurface, radius = 2.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(SlopeAmber, radius = 1.2.dp.toPx(), center = Offset(cx, cy))
                }
            }

            Spacer(modifier = Modifier.width(7.dp))

            if (reading.isSensorAvailable) {
                Text(
                    text = "${reading.azimuthDegrees.roundToInt().toString().padStart(3, '0')}° ${reading.cardinalShort}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isHeadingUpEnabled) HydroCyan else InkPrimary,
                    maxLines = 1,
                )
            } else {
                Text(
                    text = "Kompas —",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Full precision compass rose card floating above the map controls. Lets users read exact
 * bearing, align the map heading-up to the phone's real orientation, or snap back to North.
 */
@Composable
fun CompassRoseCard(
    visible: Boolean,
    reading: CompassReading,
    isHeadingUpEnabled: Boolean,
    onToggleHeadingUp: () -> Unit,
    onSnapNorth: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
        modifier = modifier,
    ) {
        Surface(
            color = ObsidianCard.copy(alpha = 0.95f),
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .border(1.dp, GlassStrokeStrong, RoundedCornerShape(24.dp))
                .testTag("compass_rose_card"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = null,
                            tint = LaserEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kompas Presisi",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_compass_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup kompas",
                            tint = InkSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                if (!reading.isSensorAvailable) {
                    Text(
                        text = "Sensor kompas (magnetometer) tidak tersedia di perangkat ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    // Rotating 360-degree precision compass dial
                    Box(
                        modifier = Modifier.size(164.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val outerR = (size.minDimension / 2f) - 8.dp.toPx()

                            // Dial background ring
                            drawCircle(
                                color = ObsidianSurface,
                                radius = outerR,
                                center = Offset(cx, cy),
                            )
                            drawCircle(
                                color = GlassStrokeStrong,
                                radius = outerR,
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.6.dp.toPx()),
                            )

                            // Fixed emerald lubber triangle at top (device heading direction)
                            val lubberPath = Path().apply {
                                moveTo(cx, cy - outerR - 6.dp.toPx())
                                lineTo(cx - 5.dp.toPx(), cy - outerR + 3.dp.toPx())
                                lineTo(cx + 5.dp.toPx(), cy - outerR + 3.dp.toPx())
                                close()
                            }
                            drawPath(lubberPath, LaserEmerald)

                            // Rotating compass rose bezel ticks
                            rotate(degrees = -reading.azimuthDegrees, pivot = Offset(cx, cy)) {
                                for (deg in 0 until 360 step 10) {
                                    val rad = Math.toRadians(deg.toDouble() - 90.0)
                                    val isMajor = deg % 90 == 0
                                    val isMedium = deg % 30 == 0
                                    val tickLen = when {
                                        isMajor -> 12.dp.toPx()
                                        isMedium -> 8.dp.toPx()
                                        else -> 4.dp.toPx()
                                    }
                                    val tickColor = when {
                                        deg == 0 -> DangerCoral
                                        isMajor -> InkPrimary
                                        isMedium -> InkSecondary
                                        else -> InkSecondary.copy(alpha = 0.45f)
                                    }
                                    val r1 = outerR - 3.dp.toPx()
                                    val r2 = r1 - tickLen
                                    drawLine(
                                        color = tickColor,
                                        start = Offset(
                                            cx + (r1 * cos(rad)).toFloat(),
                                            cy + (r1 * sin(rad)).toFloat(),
                                        ),
                                        end = Offset(
                                            cx + (r2 * cos(rad)).toFloat(),
                                            cy + (r2 * sin(rad)).toFloat(),
                                        ),
                                        strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.2.dp.toPx(),
                                        cap = StrokeCap.Round,
                                    )
                                }

                                // Bold North/South needle inside dial
                                val needleLen = outerR * 0.48f
                                val nHalfW = 7.dp.toPx()
                                val nPath = Path().apply {
                                    moveTo(cx, cy - needleLen)
                                    lineTo(cx - nHalfW, cy)
                                    lineTo(cx + nHalfW, cy)
                                    close()
                                }
                                drawPath(nPath, DangerCoral)

                                val sPath = Path().apply {
                                    moveTo(cx, cy + needleLen)
                                    lineTo(cx - nHalfW, cy)
                                    lineTo(cx + nHalfW, cy)
                                    close()
                                }
                                drawPath(sPath, InkPrimary.copy(alpha = 0.72f))

                                // Draw crisp U / T / S / B directly on the rotating bezel
                                val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                    textAlign = android.graphics.Paint.Align.CENTER
                                    textSize = 11.5.sp.toPx()
                                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                                }
                                val labelR = outerR - 23.dp.toPx()
                                val cardinals = listOf(
                                    Triple(0.0, "U", android.graphics.Color.parseColor("#EF4444")),
                                    Triple(90.0, "T", android.graphics.Color.parseColor("#F8FAFC")),
                                    Triple(180.0, "S", android.graphics.Color.parseColor("#94A3B8")),
                                    Triple(270.0, "B", android.graphics.Color.parseColor("#94A3B8")),
                                )
                                cardinals.forEach { (deg, txt, colorInt) ->
                                    val rad = Math.toRadians(deg - 90.0)
                                    val lx = cx + (labelR * cos(rad)).toFloat()
                                    val ly = cy + (labelR * sin(rad)).toFloat() + (labelPaint.textSize * 0.35f)
                                    labelPaint.color = colorInt
                                    drawContext.canvas.nativeCanvas.drawText(txt, lx, ly, labelPaint)
                                }
                            }

                            drawCircle(ObsidianSurface, radius = 6.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(SlopeAmber, radius = 3.2.dp.toPx(), center = Offset(cx, cy))
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Azimuth readout
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${reading.azimuthDegrees.roundToInt().toString().padStart(3, '0')}°",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                            ),
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = reading.cardinalFull,
                            style = MaterialTheme.typography.titleMedium,
                            color = LaserEmerald,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Two clean actions: Follow Heading vs Snap North
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isHeadingUpEnabled) HydroCyanTint else ObsidianSurface)
                                .border(
                                    1.dp,
                                    if (isHeadingUpEnabled) HydroCyan else GlassStroke,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable(onClick = onToggleHeadingUp)
                                .padding(vertical = 12.dp)
                                .testTag("compass_follow_heading_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Navigation,
                                    contentDescription = null,
                                    tint = if (isHeadingUpEnabled) HydroCyan else InkPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isHeadingUpEnabled) "Ikuti Arah: ON" else "Putar Peta",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isHeadingUpEnabled) HydroCyan else InkPrimary,
                                    maxLines = 1,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LaserEmeraldTint)
                                .border(1.dp, LaserEmerald.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onSnapNorth)
                                .padding(vertical = 12.dp)
                                .testTag("compass_snap_north_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Kunci Utara (0°)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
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

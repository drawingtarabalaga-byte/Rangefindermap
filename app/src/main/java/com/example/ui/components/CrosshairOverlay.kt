package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.math.DistanceMath
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlopeAmber

/**
 * Optical center crosshair (+) locked at exact viewport center so fingers never cover the target
 * when placing survey points. Dual dark/bright stroke guarantees visibility over any imagery.
 */
@Composable
fun CrosshairOverlay(
    latitude: Double,
    longitude: Double,
    demElevationMeters: Double?,
    modifier: Modifier = Modifier,
) {
    val cdText = stringResource(R.string.cd_crosshair)
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Spacer balances the floating coordinate chip so the reticle itself stays dead-center
            Spacer(modifier = Modifier.height(34.dp))

            Canvas(
                modifier = Modifier
                    .size(56.dp)
                    .semantics { contentDescription = cdText },
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerGap = 7.dp.toPx()
                val armLen = 19.dp.toPx()
                val ringRadius = 15.dp.toPx()

                // Dark outer ring for contrast over bright roofs / clouds
                drawCircle(
                    color = Color.Black.copy(alpha = 0.58f),
                    radius = ringRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 3.6.dp.toPx()),
                )
                drawCircle(
                    color = InkPrimary.copy(alpha = 0.85f),
                    radius = ringRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx()),
                )

                // Dark halo behind crosshair arms
                val haloColor = Color.Black.copy(alpha = 0.72f)
                val haloStroke = 4.2.dp.toPx()
                drawLine(haloColor, Offset(cx - armLen, cy), Offset(cx - outerGap, cy), haloStroke, StrokeCap.Round)
                drawLine(haloColor, Offset(cx + outerGap, cy), Offset(cx + armLen, cy), haloStroke, StrokeCap.Round)
                drawLine(haloColor, Offset(cx, cy - armLen), Offset(cx, cy - outerGap), haloStroke, StrokeCap.Round)
                drawLine(haloColor, Offset(cx, cy + outerGap), Offset(cx, cy + armLen), haloStroke, StrokeCap.Round)

                // Crisp emerald-white reticle arms (+)
                val armStroke = 2.dp.toPx()
                drawLine(LaserEmerald, Offset(cx - armLen, cy), Offset(cx - outerGap, cy), armStroke, StrokeCap.Round)
                drawLine(LaserEmerald, Offset(cx + outerGap, cy), Offset(cx + armLen, cy), armStroke, StrokeCap.Round)
                drawLine(LaserEmerald, Offset(cx, cy - armLen), Offset(cx, cy - outerGap), armStroke, StrokeCap.Round)
                drawLine(LaserEmerald, Offset(cx, cy + outerGap), Offset(cx, cy + armLen), armStroke, StrokeCap.Round)

                // Exact center amber target pixel dot
                drawCircle(color = Color.Black.copy(alpha = 0.85f), radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = SlopeAmber, radius = 2.1.dp.toPx(), center = Offset(cx, cy))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Compact live coordinate + DEM elevation readout beneath crosshair
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(ObsidianGlass.copy(alpha = 0.78f), RoundedCornerShape(999.dp))
                    .border(0.8.dp, GlassStroke, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${DistanceMath.formatCoord(latitude, true)}  ${DistanceMath.formatCoord(longitude, false)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary.copy(alpha = 0.92f),
                    maxLines = 1,
                )
                if (demElevationMeters != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(3.dp)
                            .background(SlopeAmber, RoundedCornerShape(50)),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${DistanceMath.formatElevation(demElevationMeters)} m",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlopeAmber,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

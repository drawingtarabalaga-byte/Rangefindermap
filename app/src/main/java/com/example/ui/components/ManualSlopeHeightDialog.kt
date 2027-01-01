package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.math.DistanceMath
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.LaserEmeraldTint
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlopeAmber
import com.example.ui.theme.SlopeAmberTint
import java.util.Locale

/**
 * Focused numeric dialog for entering extra manual slope height (Δh, in meters)
 * directly from the top FloatingDistanceBadge, with quick building-height presets.
 */
@Composable
fun ManualSlopeHeightDialog(
    currentHeightMeters: Double,
    currentFlatDistanceMeters: Double,
    onOpenCameraSlope: () -> Unit,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var inputText by remember(currentHeightMeters) {
        mutableStateOf(
            if (currentHeightMeters == 0.0) "" else String.format(Locale.US, "%.1f", currentHeightMeters),
        )
    }
    val parsedHeight = inputText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    val previewSlope = DistanceMath.slopeDistanceMeters(currentFlatDistanceMeters, parsedHeight)

    val presets = listOf(0.0, 5.0, 10.0, 20.0, 30.0, 50.0)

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
                        .border(1.dp, SlopeAmber.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Height,
                        contentDescription = null,
                        tint = SlopeAmber,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column {
                    Text(
                        text = "Tambah Tinggi Kemiringan",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                    )
                    Text(
                        text = "Contoh: tinggi gedung 30 m atau lereng +15 m",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Tinggi tambahan Δh (meter)") },
                    placeholder = { Text("Misal: 30", color = InkSecondary.copy(alpha = 0.55f)) },
                    suffix = { Text("m", color = SlopeAmber) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onConfirm(parsedHeight) },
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
                        .testTag("manual_slope_height_input"),
                )

                // Quick presets row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.forEach { preset ->
                        val label = if (preset == 0.0) "0m" else "+${preset.toInt()}m"
                        val selected = parsedHeight == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) SlopeAmberTint else ObsidianSurface)
                                .border(
                                    1.dp,
                                    if (selected) SlopeAmber else GlassStroke,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    inputText = if (preset == 0.0) "0" else preset.toInt().toString()
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) SlopeAmber else InkPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Live straight-line preview when horizontal distance exists
                if (currentFlatDistanceMeters > 0.1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LaserEmeraldTint, RoundedCornerShape(12.dp))
                            .border(1.dp, LaserEmerald.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Jarak Datar", style = MaterialTheme.typography.labelSmall, color = LaserEmerald)
                            Text(
                                "${String.format(Locale.US, "%.2f", currentFlatDistanceMeters)} m",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Jarak Miring (3D)", style = MaterialTheme.typography.labelSmall, color = SlopeAmber)
                            Text(
                                "${String.format(Locale.US, "%.2f", previewSlope)} m",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = SlopeAmber,
                            )
                        }
                    }
                }

                // Quick button to measure slope live using rear camera + telescopic reticle
                OutlinedButton(
                    onClick = onOpenCameraSlope,
                    border = BorderStroke(1.dp, LaserEmerald.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dialog_open_camera_slope_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        tint = LaserEmerald,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_measure_with_camera),
                        color = LaserEmerald,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedHeight) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SlopeAmber,
                    contentColor = ObsidianSurface,
                ),
                modifier = Modifier.testTag("confirm_manual_height_button"),
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, GlassStroke),
            ) {
                Text("Batal", color = InkSecondary)
            }
        },
    )
}

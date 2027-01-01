package com.example.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.CloseZoomStyle
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GlassStrokeStrong
import com.example.ui.theme.HydroCyan
import com.example.ui.theme.HydroCyanTint
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LaserEmerald
import com.example.ui.theme.LaserEmeraldTint
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlopeAmber

@Composable
fun CloseZoomStyleDialog(
    selectedStyle: CloseZoomStyle,
    isManualSharpEnabled: Boolean,
    onSelectStyle: (CloseZoomStyle) -> Unit,
    onToggleManualSharp: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GlassStrokeStrong, RoundedCornerShape(24.dp))
                .testTag("close_zoom_style_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.title_close_zoom_style),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_zoom_style_dismiss_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = InkSecondary,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.desc_close_zoom_style),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )

                Spacer(modifier = Modifier.height(14.dp))

                StyleOptionCard(
                    title = stringResource(R.string.option_sat_3d_title),
                    subtitle = stringResource(R.string.option_sat_3d_desc),
                    icon = Icons.Rounded.Apartment,
                    accent = HydroCyan,
                    accentBg = HydroCyanTint,
                    selected = selectedStyle == CloseZoomStyle.SATELLITE_3D,
                    onClick = { onSelectStyle(CloseZoomStyle.SATELLITE_3D) },
                    testTag = "style_option_satellite_3d",
                )

                Spacer(modifier = Modifier.height(10.dp))

                StyleOptionCard(
                    title = stringResource(R.string.option_sat_only_title),
                    subtitle = stringResource(R.string.option_sat_only_desc),
                    icon = Icons.Rounded.SatelliteAlt,
                    accent = SlopeAmber,
                    accentBg = ObsidianSurface,
                    selected = selectedStyle == CloseZoomStyle.OFF,
                    onClick = { onSelectStyle(CloseZoomStyle.OFF) },
                    testTag = "style_option_off",
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = GlassStroke)
                Spacer(modifier = Modifier.height(12.dp))

                // Manual real-time sharpening toggle applied to BOTH modes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isManualSharpEnabled) LaserEmeraldTint else ObsidianSurface)
                        .border(
                            1.dp,
                            if (isManualSharpEnabled) LaserEmerald.copy(alpha = 0.7f) else GlassStroke,
                            RoundedCornerShape(16.dp),
                        )
                        .clickable { onToggleManualSharp(!isManualSharpEnabled) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("manual_sharpen_toggle_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(LaserEmerald.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = LaserEmerald,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.label_manual_sharpen_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.label_manual_sharpen_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = isManualSharpEnabled,
                        onCheckedChange = onToggleManualSharp,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianSurface,
                            checkedTrackColor = LaserEmerald,
                        ),
                        modifier = Modifier.testTag("manual_sharpen_switch"),
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg = if (selected) accentBg else ObsidianSurface
    val borderColor = if (selected) accent else GlassStroke

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(accent.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(21.dp),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
            )
        }

        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

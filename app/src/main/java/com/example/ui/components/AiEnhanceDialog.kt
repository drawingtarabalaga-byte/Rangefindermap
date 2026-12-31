package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ai.AiEnhanceUiState
import com.example.ai.LocalEnhancePreset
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
import com.example.ui.theme.SlopeAmberTint
import kotlin.math.roundToInt

private enum class CompareTab {
    SPLIT,
    ENHANCED,
    ORIGINAL,
}

@Composable
fun AiEnhanceDialog(
    state: AiEnhanceUiState,
    onSelectPreset: (LocalEnhancePreset) -> Unit,
    onEnhanceWithAiCloud: () -> Unit,
    onEnhanceWithLocalHd: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (state is AiEnhanceUiState.Idle) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .border(1.dp, GlassStrokeStrong, RoundedCornerShape(24.dp))
                .testTag("ai_enhance_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isLocalView = when (state) {
                        is AiEnhanceUiState.Loading -> state.isLocalMode
                        is AiEnhanceUiState.Success -> state.isLocalMode
                        is AiEnhanceUiState.Error -> !state.fromAiCloud
                        else -> true
                    }
                    val headerAccent = if (isLocalView) LaserEmerald else HydroCyan
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isLocalView) Icons.Rounded.AutoFixHigh else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = headerAccent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.title_ai_enhance),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                            )
                            if (state is AiEnhanceUiState.Success || state is AiEnhanceUiState.Loading) {
                                Text(
                                    text = stringResource(
                                        if (isLocalView) R.string.badge_hd_local else R.string.badge_hd_ai_cloud,
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = headerAccent,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("ai_enhance_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = InkSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (state) {
                    is AiEnhanceUiState.Idle -> Unit

                    is AiEnhanceUiState.Capturing -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(ObsidianSurface)
                                .border(1.dp, GlassStroke, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = HydroCyan,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = stringResource(R.string.msg_ai_capturing),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.msg_ai_capturing_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    is AiEnhanceUiState.Loading -> {
                        val origImage = remember(state.originalBitmap) {
                            state.originalBitmap.asImageBitmap()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(
                                    (state.originalBitmap.width.toFloat() /
                                        state.originalBitmap.height.coerceAtLeast(1)).coerceIn(0.7f, 1.45f),
                                )
                                .clip(RoundedCornerShape(18.dp))
                                .background(ObsidianSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = origImage,
                                contentDescription = stringResource(R.string.label_ai_before),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xB8020617)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = if (state.isLocalMode) LaserEmerald else HydroCyan,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = stringResource(
                                            if (state.isLocalMode) R.string.msg_local_enhancing else R.string.msg_ai_enhancing,
                                        ),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = InkPrimary,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(
                                            if (state.isLocalMode) R.string.msg_local_wait_hint else R.string.msg_ai_wait_hint,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }

                    is AiEnhanceUiState.Success -> {
                        var activeTab by remember { mutableStateOf(CompareTab.SPLIT) }
                        var splitFraction by remember { mutableFloatStateOf(0.5f) }
                        val origImage = remember(state.originalBitmap) {
                            state.originalBitmap.asImageBitmap()
                        }
                        val enhancedImage = remember(state.enhancedBitmap) {
                            state.enhancedBitmap.asImageBitmap()
                        }
                        val imgRatio = remember(state.originalBitmap) {
                            (state.originalBitmap.width.toFloat() /
                                state.originalBitmap.height.coerceAtLeast(1)).coerceIn(0.7f, 1.45f)
                        }

                        // Tab selector row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSurface, RoundedCornerShape(14.dp))
                                .border(1.dp, GlassStroke, RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CompareTabChip(
                                label = stringResource(R.string.tab_ai_compare),
                                selected = activeTab == CompareTab.SPLIT,
                                accent = HydroCyan,
                                onClick = { activeTab = CompareTab.SPLIT },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_tab_compare"),
                            )
                            CompareTabChip(
                                label = stringResource(R.string.tab_ai_result),
                                selected = activeTab == CompareTab.ENHANCED,
                                accent = LaserEmerald,
                                onClick = { activeTab = CompareTab.ENHANCED },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_tab_enhanced"),
                            )
                            CompareTabChip(
                                label = stringResource(R.string.tab_ai_original),
                                selected = activeTab == CompareTab.ORIGINAL,
                                accent = SlopeAmber,
                                onClick = { activeTab = CompareTab.ORIGINAL },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_tab_original"),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Interactive Before / After comparison viewport
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(imgRatio)
                                .clip(RoundedCornerShape(18.dp))
                                .background(ObsidianSurface)
                                .border(1.dp, GlassStroke, RoundedCornerShape(18.dp))
                                .pointerInput(activeTab) {
                                    if (activeTab == CompareTab.SPLIT) {
                                        detectHorizontalDragGestures { change, _ ->
                                            change.consume()
                                            splitFraction = (change.position.x / size.width.coerceAtLeast(1))
                                                .coerceIn(0.05f, 0.95f)
                                        }
                                    }
                                },
                        ) {
                            val widthPx = constraints.maxWidth.toFloat()

                            when (activeTab) {
                                CompareTab.ORIGINAL -> {
                                    Image(
                                        bitmap = origImage,
                                        contentDescription = stringResource(R.string.label_ai_before),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                CompareTab.ENHANCED -> {
                                    Image(
                                        bitmap = enhancedImage,
                                        contentDescription = stringResource(R.string.label_ai_after),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                CompareTab.SPLIT -> {
                                    // Enhanced image on full right/bottom base
                                    Image(
                                        bitmap = enhancedImage,
                                        contentDescription = stringResource(R.string.label_ai_after),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    // Original clipped cleanly to the left side of the draggable divider
                                    Image(
                                        bitmap = origImage,
                                        contentDescription = stringResource(R.string.label_ai_before),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .drawWithContent {
                                                clipRect(right = size.width * splitFraction) {
                                                    this@drawWithContent.drawContent()
                                                }
                                            },
                                    )
                                    // Crisp vertical divider line
                                    val lineOffsetX = (widthPx * splitFraction).roundToInt()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .width(2.5.dp)
                                            .offset { IntOffset(lineOffsetX - 2, 0) }
                                            .background(Color.White),
                                    )
                                    // Circular drag handle knob
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .offset { IntOffset(lineOffsetX - 20, 0) }
                                            .size(40.dp)
                                            .background(ObsidianGlass, CircleShape)
                                            .border(2.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CompareArrows,
                                            contentDescription = stringResource(R.string.cd_drag_compare),
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    // Corner labels
                                    Surface(
                                        color = ObsidianGlass,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.label_ai_before),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = SlopeAmber,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        )
                                    }
                                    Surface(
                                        color = ObsidianGlass,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (state.isLocalMode) R.string.label_ai_after else R.string.label_ai_after_cloud,
                                            ),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (state.isLocalMode) LaserEmerald else HydroCyan,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Intensity selector pills for Local HD mode
                        if (state.isLocalMode) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianSurface, RoundedCornerShape(14.dp))
                                    .border(1.dp, GlassStroke, RoundedCornerShape(14.dp))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                LocalEnhancePreset.entries.forEach { preset ->
                                    CompareTabChip(
                                        label = preset.label,
                                        selected = state.preset == preset,
                                        accent = LaserEmerald,
                                        onClick = { onSelectPreset(preset) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hd_preset_${preset.name.lowercase()}"),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Accuracy / mode banner
                        val bannerBg = if (state.isLocalMode) LaserEmeraldTint else SlopeAmberTint
                        val bannerAccent = if (state.isLocalMode) LaserEmerald else SlopeAmber
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bannerBg, RoundedCornerShape(12.dp))
                                .border(1.dp, bannerAccent.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = if (state.isLocalMode) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = bannerAccent,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = stringResource(
                                    if (state.isLocalMode) R.string.disclaimer_local_visual else R.string.disclaimer_ai_visual,
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                                color = InkPrimary,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onRetry,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_retry_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_ai_retake))
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.isLocalMode) LaserEmerald else HydroCyan,
                                    contentColor = ObsidianSurface,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_done_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.cd_close),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        if (state.isLocalMode) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onEnhanceWithAiCloud,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("try_ai_cloud_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = HydroCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_try_ai_cloud),
                                    color = HydroCyan,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }

                    is AiEnhanceUiState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSurface, RoundedCornerShape(16.dp))
                                .border(1.dp, DangerCoral.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = DangerCoral,
                                modifier = Modifier.size(34.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (state.fromAiCloud && state.originalBitmap != null) {
                                    Button(
                                        onClick = onEnhanceWithLocalHd,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = LaserEmerald,
                                            contentColor = ObsidianSurface,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("fallback_local_hd_button"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_use_local_hd),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                    ) {
                                        Text(text = stringResource(R.string.cd_close))
                                    }
                                }
                                Button(
                                    onClick = onRetry,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HydroCyan,
                                        contentColor = ObsidianSurface,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ai_error_retry_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_ai_retry),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareTabChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) HydroCyanTint else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) accent.copy(alpha = 0.7f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) accent else InkSecondary,
            maxLines = 1,
        )
    }
}

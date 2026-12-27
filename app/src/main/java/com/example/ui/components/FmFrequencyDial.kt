package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.LocalExtraStrings
import java.util.Locale
import kotlin.math.roundToInt

private const val FM_MIN = 87.5f
private const val FM_MAX = 108.0f

@Composable
fun FmFrequencyDial(
    frequencyMhz: Float,
    stationMarkers: List<Float>,
    onFrequencyChange: (Float, Boolean) -> Unit,
    onExactFrequencySubmit: (Float) -> Unit = { onFrequencyChange(it, true) },
    automotiveLandscape: Boolean = false,
    inlineLayout: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extra = LocalExtraStrings.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val cyanColor = MaterialTheme.colorScheme.secondary
    val tickColor = MaterialTheme.colorScheme.outline
    val surfaceDeep = MaterialTheme.colorScheme.surfaceContainerLowest
    val clamped = frequencyMhz.coerceIn(FM_MIN, FM_MAX)
    var showFreqDialog by remember { mutableStateOf(false) }

    val stepButtonSize: Dp = if (automotiveLandscape) 64.dp else 56.dp
    val stepIconSize: Dp = if (automotiveLandscape) 34.dp else 28.dp
    val rulerHeight: Dp = when {
        automotiveLandscape && inlineLayout -> 58.dp
        automotiveLandscape -> 72.dp
        else -> 64.dp
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
    ) {
        if (automotiveLandscape && inlineLayout) {
            // Compact 7-inch horizontal layout: [- 64dp] [106.3 MHz] [thick draggable ruler] [+ 64dp]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialStepButton(
                    isStepUp = false,
                    size = stepButtonSize,
                    iconSize = stepIconSize,
                    contentDescription = extra.freqStepDownDesc,
                    testTag = "dial_step_down",
                    onClick = { onExactFrequencySubmit((clamped - 0.1f).coerceAtLeast(FM_MIN)) },
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable { showFreqDialog = true }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("dial_frequency_readout"),
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f", clamped),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = "MHz",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = extra.freqTapToEditHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FmRulerCanvas(
                        clampedFreq = clamped,
                        stationMarkers = stationMarkers,
                        primaryColor = primaryColor,
                        cyanColor = cyanColor,
                        tickColor = tickColor,
                        surfaceDeep = surfaceDeep,
                        thickThumb = true,
                        onFrequencyChange = onFrequencyChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rulerHeight)
                            .testTag("fm_frequency_dial_canvas"),
                    )
                    DialScaleLabels(fontSizeSp = 11f)
                }

                DialStepButton(
                    isStepUp = true,
                    size = stepButtonSize,
                    iconSize = stepIconSize,
                    contentDescription = extra.freqStepUpDesc,
                    testTag = "dial_step_up",
                    onClick = { onExactFrequencySubmit((clamped + 0.1f).coerceAtMost(FM_MAX)) },
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = if (automotiveLandscape) 12.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (automotiveLandscape) 10.dp else 8.dp),
            ) {
                // Top numeric readout (clickable to type exact frequency) + large - / + buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DialStepButton(
                        isStepUp = false,
                        size = stepButtonSize,
                        iconSize = stepIconSize,
                        contentDescription = extra.freqStepDownDesc,
                        testTag = "dial_step_down",
                        onClick = { onExactFrequencySubmit((clamped - 0.1f).coerceAtLeast(FM_MIN)) },
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable { showFreqDialog = true }
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                            .testTag("dial_frequency_readout"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f", clamped),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "MHz",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = extra.freqTapToEditHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    DialStepButton(
                        isStepUp = true,
                        size = stepButtonSize,
                        iconSize = stepIconSize,
                        contentDescription = extra.freqStepUpDesc,
                        testTag = "dial_step_up",
                        onClick = { onExactFrequencySubmit((clamped + 0.1f).coerceAtMost(FM_MAX)) },
                    )
                }

                // Thick interactive Analog-Digital FM Scale
                FmRulerCanvas(
                    clampedFreq = clamped,
                    stationMarkers = stationMarkers,
                    primaryColor = primaryColor,
                    cyanColor = cyanColor,
                    tickColor = tickColor,
                    surfaceDeep = surfaceDeep,
                    thickThumb = automotiveLandscape,
                    onFrequencyChange = onFrequencyChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rulerHeight)
                        .testTag("fm_frequency_dial_canvas"),
                )

                DialScaleLabels(fontSizeSp = if (automotiveLandscape) 12.5f else 11f)
            }
        }
    }

    if (showFreqDialog) {
        FrequencyInputDialog(
            initialFrequencyMhz = clamped,
            onDismiss = { showFreqDialog = false },
            onConfirm = { newFreq ->
                showFreqDialog = false
                onExactFrequencySubmit(newFreq)
            },
        )
    }
}

@Composable
private fun DialStepButton(
    isStepUp: Boolean,
    size: Dp,
    iconSize: Dp,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier
            .size(size)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(
            imageVector = if (isStepUp) Icons.Rounded.Add else Icons.Rounded.Remove,
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun FmRulerCanvas(
    clampedFreq: Float,
    stationMarkers: List<Float>,
    primaryColor: Color,
    cyanColor: Color,
    tickColor: Color,
    surfaceDeep: Color,
    thickThumb: Boolean,
    onFrequencyChange: (Float, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val freq = FM_MIN + ratio * (FM_MAX - FM_MIN)
                    onFrequencyChange(freq, true)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val freq = FM_MIN + ratio * (FM_MAX - FM_MIN)
                    onFrequencyChange(freq, true)
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val padX = 14.dp.toPx()
        val usableW = (w - padX * 2).coerceAtLeast(1f)

        drawRoundRect(
            color = surfaceDeep,
            topLeft = Offset(0f, 2.dp.toPx()),
            size = Size(w, h - 4.dp.toPx()),
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
        )

        stationMarkers.distinct().forEach { markerFreq ->
            val ratio = ((markerFreq - FM_MIN) / (FM_MAX - FM_MIN)).coerceIn(0f, 1f)
            val x = padX + ratio * usableW
            drawCircle(
                color = cyanColor.copy(alpha = 0.7f),
                radius = if (thickThumb) 4.dp.toPx() else 3.dp.toPx(),
                center = Offset(x, 12.dp.toPx()),
            )
        }

        val steps = ((FM_MAX - FM_MIN) * 2).roundToInt()
        for (i in 0..steps) {
            val freq = FM_MIN + i * 0.5f
            val ratio = (freq - FM_MIN) / (FM_MAX - FM_MIN)
            val x = padX + ratio * usableW
            val isMajor = kotlin.math.abs(freq - freq.roundToInt()) < 0.01f && freq.roundToInt() % 2 == 0
            val isMid = kotlin.math.abs(freq - freq.roundToInt()) < 0.01f
            val tickHeight = when {
                isMajor -> (h * 0.42f).coerceAtLeast(18.dp.toPx())
                isMid -> (h * 0.27f).coerceAtLeast(12.dp.toPx())
                else -> (h * 0.16f).coerceAtLeast(7.dp.toPx())
            }
            val distToNeedle = kotlin.math.abs(freq - clampedFreq)
            val alpha = if (distToNeedle < 1.2f) 0.95f else 0.48f
            val color = if (distToNeedle < 0.35f) primaryColor else tickColor.copy(alpha = alpha)

            drawLine(
                color = color,
                start = Offset(x, h - 8.dp.toPx() - tickHeight),
                end = Offset(x, h - 8.dp.toPx()),
                strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.4.dp.toPx(),
            )
        }

        val needleRatio = ((clampedFreq - FM_MIN) / (FM_MAX - FM_MIN)).coerceIn(0f, 1f)
        val needleX = padX + needleRatio * usableW

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    primaryColor.copy(alpha = 0.32f),
                    Color.Transparent,
                ),
                startX = needleX - 28.dp.toPx(),
                endX = needleX + 28.dp.toPx(),
            ),
            topLeft = Offset(needleX - 28.dp.toPx(), 2.dp.toPx()),
            size = Size(56.dp.toPx(), h - 4.dp.toPx()),
        )

        drawLine(
            color = primaryColor,
            start = Offset(needleX, 4.dp.toPx()),
            end = Offset(needleX, h - 4.dp.toPx()),
            strokeWidth = if (thickThumb) 4.dp.toPx() else 3.dp.toPx(),
        )
        if (thickThumb) {
            // Easy-to-grab rounded pill thumb for touch driving
            val thumbW = 14.dp.toPx()
            val thumbH = (h * 0.48f).coerceAtLeast(22.dp.toPx())
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(needleX - thumbW / 2f, (h - thumbH) / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(needleX - 2.dp.toPx(), (h - thumbH * 0.55f) / 2f),
                size = Size(4.dp.toPx(), thumbH * 0.55f),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
        } else {
            drawCircle(
                color = primaryColor,
                radius = 5.dp.toPx(),
                center = Offset(needleX, 10.dp.toPx()),
            )
        }
    }
}

@Composable
private fun DialScaleLabels(fontSizeSp: Float) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf("87.5", "91.6", "95.7", "99.8", "103.9", "108.0").forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = fontSizeSp.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun FrequencyInputDialog(
    initialFrequencyMhz: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    val extra = LocalExtraStrings.current
    var text by remember(initialFrequencyMhz) {
        mutableStateOf(String.format(Locale.US, "%.1f", initialFrequencyMhz.coerceIn(FM_MIN, FM_MAX)))
    }
    var showError by remember { mutableStateOf(false) }

    val trySubmit: () -> Unit = {
        val parsed = text.trim().replace(',', '.').toFloatOrNull()
        if (parsed != null && parsed in FM_MIN..FM_MAX) {
            onConfirm(parsed)
        } else {
            showError = true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = extra.freqInputTitle,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                        text = filtered
                        showError = false
                    },
                    label = { Text(extra.freqInputHint) },
                    suffix = { Text("MHz") },
                    singleLine = true,
                    isError = showError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { trySubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dial_input_field"),
                )
                if (showError) {
                    Text(
                        text = extra.freqInputError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = trySubmit,
                modifier = Modifier.testTag("dial_input_confirm"),
            ) {
                Text(extra.freqInputConfirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(extra.closeLabel)
            }
        },
    )
}

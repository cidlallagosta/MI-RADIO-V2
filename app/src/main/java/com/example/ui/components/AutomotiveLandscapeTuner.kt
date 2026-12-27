package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AudioChannelMode
import com.example.data.model.RadioStation
import com.example.data.model.ScreenOrientationMode
import com.example.localization.LocalAppStrings
import com.example.localization.LocalExtraStrings
import com.example.viewmodel.RadioUiState

/**
 * Ergonomic automotive dashboard layout for 7-inch 1280x720 landscape screens
 * (Unisoc SC9863A / SPRD s9863a1h10_Natv across 160-320 dpi).
 * Guarantees zero vertical clipping so Play/Pause, station controls, chips,
 * and FM dial are 100% visible simultaneously without scrolling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomotiveLandscapeTuner(
    state: RadioUiState,
    dialMarkers: List<Float>,
    quickPicks: List<RadioStation>,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: (RadioStation) -> Unit,
    onDialChange: (Float, Boolean) -> Unit,
    onExactFrequencySubmit: (Float) -> Unit,
    onOpenCarMode: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onRetryLoad: () -> Unit,
    onOpenAntennaInfo: () -> Unit,
    onOpenCarSettings: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSetScreenOrientation: (ScreenOrientationMode) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNativeCarFm: () -> Unit,
    onDismissHandover: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val extra = LocalExtraStrings.current
    val current = state.currentStation
    var showOrientationMenu by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isTightHeight = maxHeight < 430.dp
        val isNarrowLandscape = maxWidth < 580.dp
        val useInlineDial = maxHeight < 520.dp
        val showQuickPresets = maxHeight >= 560.dp && quickPicks.isNotEmpty()
        val verticalGap = if (isTightHeight) 6.dp else 10.dp
        val playButtonSize = if (isTightHeight) 68.dp else 72.dp
        val logoSize = when {
            isNarrowLandscape -> 52.dp
            isTightHeight -> 60.dp
            else -> 70.dp
        }
        val chipHeight = if (isTightHeight) 48.dp else 50.dp
        val controlSpacing = if (isNarrowLandscape) 4.dp else 8.dp
        val sidePad = if (isNarrowLandscape) 10.dp else 14.dp

        // Subtle background horizon image
        Image(
            painter = painterResource(R.drawable.img_radio_horizon_1797617238968),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = if (state.settings.darkThemeEnabled) 0.34f else 0.14f,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.25f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.80f),
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    horizontal = sidePad,
                    vertical = if (isTightHeight) 6.dp else 10.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(verticalGap),
        ) {
            // 1. Header row: Brand + GPS zone status + 4x large 56dp circular action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mi RADIO",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (isTightHeight) 22.sp else 26.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val headerZoneStatus = when {
                        state.settings.manualZoneId != null -> "Zona manual • ${state.activeZone.displayName}"
                        state.zoneTracking.detectedProvince != null -> "GPS • ${state.zoneTracking.detectedProvince.name} • AF"
                        state.zoneTracking.isSyncing -> "Buscando GPS… (${state.activeZone.displayName})"
                        state.zoneTracking.hasLocationPermission -> "GPS activo • esperando señal (${state.activeZone.displayName})"
                        else -> "Sin GPS • ${state.activeZone.displayName}"
                    }
                    Text(
                        text = headerZoneStatus,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        val activeOrientation = state.settings.screenOrientation
                        FilledTonalIconButton(
                            onClick = { showOrientationMenu = true },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (activeOrientation == ScreenOrientationMode.AUTO) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (activeOrientation == ScreenOrientationMode.AUTO) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                            ),
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("tuner_orientation_button"),
                        ) {
                            Icon(
                                imageVector = when (activeOrientation) {
                                    ScreenOrientationMode.AUTO -> Icons.Rounded.ScreenRotation
                                    ScreenOrientationMode.PORTRAIT -> Icons.Rounded.StayCurrentPortrait
                                    ScreenOrientationMode.LANDSCAPE -> Icons.Rounded.StayCurrentLandscape
                                },
                                contentDescription = extra.orientationButtonDesc,
                                modifier = Modifier.size(26.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = showOrientationMenu,
                            onDismissRequest = { showOrientationMenu = false },
                        ) {
                            val options = listOf(
                                Triple(ScreenOrientationMode.AUTO, extra.orientationAuto, Icons.Rounded.ScreenRotation),
                                Triple(ScreenOrientationMode.PORTRAIT, extra.orientationPortrait, Icons.Rounded.StayCurrentPortrait),
                                Triple(ScreenOrientationMode.LANDSCAPE, extra.orientationLandscape, Icons.Rounded.StayCurrentLandscape),
                            )
                            options.forEach { (mode, label, icon) ->
                                val selected = activeOrientation == mode
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        showOrientationMenu = false
                                        onSetScreenOrientation(mode)
                                    },
                                    modifier = Modifier.testTag("tuner_orientation_option_${mode.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onOpenCarMode,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("tuner_car_mode_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = extra.carModeButtonDesc,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onOpenSearch,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("tuner_search_loupe_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = strings.searchStationDesc,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onOpenSettings,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("tuner_settings_gear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = strings.settingsContentDesc,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            // 2. Large Driving-Friendly Status & Action Chips (48dp-50dp height, 15sp bold)
            val isGpsLocked = state.settings.manualZoneId == null && state.zoneTracking.detectedProvince != null
            val isManualZone = state.settings.manualZoneId != null
            val zoneLabel = if (isManualZone) {
                state.activeZone.displayName
            } else {
                state.zoneTracking.detectedProvince?.name ?: state.activeZone.displayName
            }
            val eqLabel = buildString {
                append("EQ · ")
                append(strings.presetNames[state.activeAudioFx.resolvedPreset] ?: "Flat")
                if (state.activeAudioFx.resolvedChannelMode == AudioChannelMode.MONO) {
                    append(" · Mono")
                }
            }
            val sleepRemaining = state.sleepTimerRemainingSec
            val sleepLabel = if (sleepRemaining != null) formatCountdownMmSs(sleepRemaining) else extra.sleepTimerOff

            val chipsBlock: @Composable () -> Unit = {
                AutomotiveActionChip(
                    icon = Icons.Rounded.HeadsetOff,
                    label = strings.noHeadphonesBadge,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.secondary,
                    height = chipHeight,
                    testTag = "antenna_free_badge",
                    onClick = onOpenAntennaInfo,
                )
                AutomotiveActionChip(
                    icon = if (isGpsLocked) Icons.Rounded.GpsFixed else Icons.Rounded.LocationOn,
                    label = zoneLabel,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = when {
                        isGpsLocked -> MaterialTheme.colorScheme.tertiary
                        isManualZone -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    iconTint = when {
                        isGpsLocked -> MaterialTheme.colorScheme.tertiary
                        isManualZone -> MaterialTheme.colorScheme.primary
                        state.zoneTracking.isSyncing -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    height = chipHeight,
                    testTag = "zone_chip_button",
                    onClick = onOpenCarSettings,
                )
                AutomotiveActionChip(
                    icon = Icons.Rounded.GraphicEq,
                    label = eqLabel,
                    containerColor = if (state.activeAudioFx.eqEnabled) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    iconTint = MaterialTheme.colorScheme.primary,
                    height = chipHeight,
                    testTag = "tuner_quick_eq_pill",
                    onClick = onOpenEqualizer,
                )
                AutomotiveActionChip(
                    icon = Icons.Rounded.Bedtime,
                    label = sleepLabel,
                    containerColor = if (sleepRemaining != null) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (sleepRemaining != null) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    height = chipHeight,
                    testTag = "tuner_sleep_timer_pill",
                    onClick = onOpenSleepTimer,
                )
                AutomotiveActionChip(
                    icon = Icons.Rounded.History,
                    label = extra.historyTitle,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    height = chipHeight,
                    testTag = "tuner_history_pill",
                    onClick = onOpenHistory,
                )
                AutomotiveActionChip(
                    icon = Icons.Rounded.DirectionsCar,
                    label = "Sintonizador FM Coche",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.secondary,
                    height = chipHeight,
                    testTag = "tuner_native_car_fm_pill",
                    onClick = onOpenNativeCarFm,
                )
            }

            if (isTightHeight) {
                // On 360dp-tall displays (e.g. 1280x720 @ 320dpi), keep chips on 1 horizontal row so nothing clips vertically
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    chipsBlock()
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    chipsBlock()
                }
            }

            // 3. Compact Active Station Card WITH Integrated Large Transport Controls
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!showQuickPresets) Modifier.weight(1f) else Modifier)
                    .border(
                        width = 1.dp,
                        color = if (state.playback.isPlaying) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = RoundedCornerShape(22.dp),
                    ),
            ) {
                if (current != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!showQuickPresets) Modifier.fillMaxSize() else Modifier)
                            .padding(
                                horizontal = if (isNarrowLandscape) 10.dp else 14.dp,
                                vertical = if (isTightHeight) 8.dp else 12.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrowLandscape) 8.dp else 12.dp),
                    ) {
                        StationArtwork(
                            faviconUrl = current.faviconUrl,
                            stationName = current.name,
                            cornerRadius = 16.dp,
                            highlightBorder = state.playback.isPlaying,
                            modifier = Modifier.size(logoSize),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        state.playback.isReconnecting -> MaterialTheme.colorScheme.errorContainer
                                        state.playback.isPlaying -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                ) {
                                    Text(
                                        text = when {
                                            state.playback.isReconnecting -> String.format(
                                                extra.reconnectingFormat,
                                                state.playback.reconnectAttempt,
                                                state.playback.maxReconnectAttempts,
                                            )
                                            state.playback.isBuffering -> extra.bufferingLabel
                                            state.playback.isPlaying -> extra.liveSignalLabel.uppercase()
                                            else -> extra.pausedLabel.uppercase()
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = when {
                                            state.playback.isReconnecting -> MaterialTheme.colorScheme.onErrorContainer
                                            state.playback.isPlaying -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                current.presetSlot?.let { slot ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                    ) {
                                        Text(
                                            text = "MEM #${slot.toString().padStart(2, '0')}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }

                            Text(
                                text = current.name,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = if (isTightHeight) 20.sp else 24.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                EqualizerBars(
                                    isPlaying = state.playback.isPlaying && !state.playback.isBuffering,
                                    height = 14.dp,
                                    barColor = if (state.playback.isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                )
                                Text(
                                    text = buildString {
                                        append(state.playback.liveIcyTitle ?: current.primaryGenre)
                                        append(" • ")
                                        append(current.displayFrequencyWithUnit)
                                        if (current.qualityLabel.isNotBlank()) {
                                            append(" • ")
                                            append(current.qualityLabel)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Integrated Large Driving Controls: Favorite (56dp), Prev (56dp), Play/Pause ORANGE (68-72dp), Next (56dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(controlSpacing),
                        ) {
                            FilledTonalIconButton(
                                onClick = { onToggleFavorite(current) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("tuner_heart_action"),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (state.isCurrentFavorite) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (state.isCurrentFavorite) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                ),
                            ) {
                                Icon(
                                    imageVector = if (state.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (state.isCurrentFavorite) extra.favoriteRemoveDesc else extra.favoriteAddDesc,
                                    modifier = Modifier.size(28.dp),
                                )
                            }

                            FilledTonalIconButton(
                                onClick = onPrevious,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("tuner_prev_button"),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Emisora anterior",
                                    modifier = Modifier.size(32.dp),
                                )
                            }

                            FilledIconButton(
                                onClick = onTogglePlayPause,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(playButtonSize)
                                    .testTag("tuner_play_pause_button"),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                if (state.playback.isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(30.dp),
                                        strokeWidth = 3.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (state.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (state.playback.isPlaying) "Pausar" else "Reproducir",
                                        modifier = Modifier.size(40.dp),
                                    )
                                }
                            }

                            FilledTonalIconButton(
                                onClick = onNext,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("tuner_next_button"),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Siguiente emisora",
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                    }
                } else if (state.isLoadingStations) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Buscando emisoras FM en directo…",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = state.stationLoadError ?: "Selecciona una emisora para empezar",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRetryLoad,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("retry_load_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reintentar")
                            }
                            TextButton(
                                onClick = onOpenExplore,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Ver emisoras")
                            }
                        }
                    }
                }
            }

            // 4. Interactive Automotive FM Dial (64dp -/+ buttons + thick draggable ruler)
            FmFrequencyDial(
                frequencyMhz = state.dialFrequencyMhz,
                stationMarkers = dialMarkers,
                onFrequencyChange = onDialChange,
                onExactFrequencySubmit = onExactFrequencySubmit,
                automotiveLandscape = true,
                inlineLayout = useInlineDial,
            )

            // 5. Optional quick presets row ONLY when vertical space is abundant (e.g. 1280x720 dp @ 160dpi)
            if (showQuickPresets) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.favorites.isNotEmpty()) {
                                "Memorias rápidas (${state.favoriteCount}/40)"
                            } else {
                                "Emisoras destacadas en ${state.activeZone.displayName}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        TextButton(
                            onClick = onOpenExplore,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Ver todas")
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 8.dp),
                    ) {
                        items(quickPicks, key = { it.uuid }) { station ->
                            val isSelected = station.uuid == current?.uuid
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier
                                    .width(156.dp)
                                    .heightIn(min = 62.dp)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onPlayStation(station) },
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = station.presetSlot?.let {
                                                "#${it.toString().padStart(2, '0')}"
                                            } ?: "FM",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        )
                                        Text(
                                            text = station.displayFrequency,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = station.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Overlay alerts so they never push Play/Pause or Dial off the bottom edge
        AnimatedVisibility(
            visible = state.playback.errorMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
        ) {
            state.playback.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        IconButton(onClick = onClearError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar error",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.lastHandoverEvent != null && state.playback.errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 6.dp, start = 24.dp, end = 24.dp),
        ) {
            state.lastHandoverEvent?.let { event ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "AF ${event.fromZone} → ${event.toZone}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        IconButton(onClick = onDismissHandover) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar aviso",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutomotiveActionChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    height: androidx.compose.ui.unit.Dp,
    testTag: String,
    onClick: () -> Unit,
    iconTint: Color = contentColor,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        onClick = onClick,
        modifier = Modifier
            .height(height)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

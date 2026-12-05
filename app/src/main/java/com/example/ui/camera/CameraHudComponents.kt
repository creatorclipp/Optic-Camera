package com.example.ui.camera

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.HdrOn
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.CameraMode
import com.example.domain.model.FlashModeOption
import com.example.domain.model.HdrModeOption
import com.example.domain.model.ImageResolutionPreset
import com.example.domain.model.TimerOption
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.components.LiquidGlassPill
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.ChampagneGoldGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.GlassBorderWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver
import kotlin.math.abs

@Composable
fun LiquidTopGlassPanel(
    flashMode: FlashModeOption,
    hdrMode: HdrModeOption,
    aiAutoEnhance: Boolean,
    timerOption: TimerOption,
    onFlashClick: () -> Unit,
    onHdrClick: () -> Unit,
    onAiClick: () -> Unit,
    onTimerClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassPanel(
        shape = RoundedCornerShape(30.dp),
        shadowElevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("top_glass_panel")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flash
            IconButton(
                onClick = onFlashClick,
                modifier = Modifier.testTag("flash_button")
            ) {
                val icon = when (flashMode) {
                    FlashModeOption.OFF -> Icons.Filled.FlashOff
                    FlashModeOption.AUTO -> Icons.Filled.FlashAuto
                    FlashModeOption.ON -> Icons.Filled.FlashOn
                    FlashModeOption.TORCH -> Icons.Filled.FlashlightOn
                }
                Icon(
                    imageVector = icon,
                    contentDescription = "Flash ${flashMode.label}",
                    tint = if (flashMode == FlashModeOption.OFF) SecondarySilver else ChampagneGold
                )
            }

            // HDR
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onHdrClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("hdr_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.HdrOn,
                        contentDescription = "HDR ${hdrMode.label}",
                        tint = if (hdrMode == HdrModeOption.OFF) SecondarySilver else ChampagneGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when (hdrMode) {
                            HdrModeOption.AUTO -> "AUTO"
                            HdrModeOption.ON -> "ON"
                            HdrModeOption.OFF -> "OFF"
                        },
                        color = if (hdrMode == HdrModeOption.OFF) SecondarySilver else ChampagneGold,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // AI Enhancement indicator button
            IconButton(
                onClick = onAiClick,
                modifier = Modifier.testTag("top_ai_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = if (aiAutoEnhance) "AI Enhancement Active" else "AI Enhancement Off",
                    tint = if (aiAutoEnhance) ChampagneGold else SecondarySilver
                )
            }

            // Timer
            IconButton(
                onClick = onTimerClick,
                modifier = Modifier.testTag("timer_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = "Timer ${timerOption.label}",
                        tint = if (timerOption == TimerOption.OFF) SecondarySilver else ChampagneGold,
                        modifier = Modifier.size(20.dp)
                    )
                    if (timerOption != TimerOption.OFF) {
                        Text(
                            text = timerOption.label,
                            color = ChampagneGold,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // Settings
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = PrimaryWhite
                )
            }
        }
    }
}

@Composable
fun SecondaryGlassControlsRow(
    aiAutoEnhance: Boolean,
    resolutionPreset: ImageResolutionPreset,
    onToggleAiEnhance: () -> Unit,
    onCycleResolution: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidGlassPill(
            label = if (aiAutoEnhance) "AI Enhance ON" else "AI Enhance OFF",
            selected = aiAutoEnhance,
            leadingIcon = Icons.Filled.AutoAwesome,
            onClick = onToggleAiEnhance,
            modifier = Modifier.testTag("ai_enhance_toggle")
        )

        val resLabel = when (resolutionPreset) {
            ImageResolutionPreset.STANDARD_12MP -> "12MP"
            ImageResolutionPreset.HIGH_RES -> "HIGH RES"
            ImageResolutionPreset.UPSCALED_2X -> "2X AI"
        }
        LiquidGlassPill(
            label = resLabel,
            selected = resolutionPreset != ImageResolutionPreset.STANDARD_12MP,
            leadingIcon = Icons.Filled.HighQuality,
            monospace = true,
            onClick = onCycleResolution,
            modifier = Modifier.testTag("resolution_selector_pill")
        )
    }
}

@Composable
fun MinimalZoomGlassBar(
    currentZoom: Float,
    minZoom: Float,
    maxZoom: Float,
    onZoomSelected: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = buildList {
        if (minZoom <= 0.75f) add(0.6f)
        add(1.0f)
        if (maxZoom >= 2.0f) add(2.0f)
        if (maxZoom >= 5.0f) add(5.0f)
    }

    LiquidGlassPanel(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 10.dp,
        modifier = modifier.testTag("minimal_zoom_bar")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { preset ->
                val isSelected = abs(currentZoom - preset) < 0.22f
                val text = when {
                    preset == 1.0f && isSelected -> String.format("%.1fx", currentZoom)
                    preset < 1f -> ".6x"
                    else -> "${preset.toInt()}x"
                }
                val bg by animateColorAsState(
                    targetValue = if (isSelected) ChampagneGold else Color.Transparent,
                    label = "zoomBg"
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onZoomSelected(preset) }
                        .testTag("zoom_${preset}x"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text,
                        color = if (isSelected) DeepObsidian else PrimaryWhite,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun BottomLiquidGlassDock(
    selectedMode: CameraMode,
    latestPhotoUri: String?,
    isCapturing: Boolean,
    isPortraitControlsOpen: Boolean,
    onModeSelected: (CameraMode) -> Unit,
    onGalleryClick: () -> Unit,
    onShutterClick: () -> Unit,
    onSwitchCameraClick: () -> Unit,
    onTogglePortraitControls: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassPanel(
        shape = RoundedCornerShape(34.dp),
        elevated = true,
        shadowElevation = 20.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("bottom_glass_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Strictly two modes: PHOTO and PORTRAIT
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraMode.entries.forEach { mode ->
                    val selected = mode == selectedMode
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) ChampagneGoldGlow else Color.Transparent,
                        label = "modePillBg"
                    )
                    val borderCol by animateColorAsState(
                        targetValue = if (selected) ChampagneGold else Color.Transparent,
                        label = "modePillBorder"
                    )
                    Surface(
                        color = pillBg,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.9.dp, borderCol),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onModeSelected(mode) }
                            .testTag("mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.displayName,
                            color = if (selected) ChampagneGold else SecondarySilver,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            letterSpacing = 1.4.sp,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Shutter Row: Gallery Thumbnail | Liquid Glass Shutter | Portrait Tune / Camera Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Gallery Thumbnail
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .shadow(8.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x990D0F14))
                        .border(1.dp, GlassBorderWhite, RoundedCornerShape(16.dp))
                        .clickable(onClick = onGalleryClick)
                        .testTag("gallery_shortcut"),
                    contentAlignment = Alignment.Center
                ) {
                    if (latestPhotoUri != null) {
                        AsyncImage(
                            model = latestPhotoUri,
                            contentDescription = "Open Smart Gallery",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = "Open Smart Gallery",
                            tint = PrimaryWhite
                        )
                    }
                }

                // Liquid Glass Shutter Button
                LiquidShutterButton(
                    isPortrait = selectedMode == CameraMode.PORTRAIT,
                    isCapturing = isCapturing,
                    onClick = onShutterClick
                )

                // Right Controls (Portrait tune button in Portrait mode + Switch camera)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedMode == CameraMode.PORTRAIT) {
                        LiquidGlassIconButton(
                            icon = Icons.Filled.Tune,
                            contentDescription = "Portrait Lighting & Bokeh Controls",
                            active = isPortraitControlsOpen,
                            onClick = onTogglePortraitControls,
                            modifier = Modifier.testTag("portrait_controls_button")
                        )
                    }
                    LiquidGlassIconButton(
                        icon = Icons.Filled.Cameraswitch,
                        contentDescription = "Switch Front and Rear Camera",
                        onClick = onSwitchCameraClick,
                        modifier = Modifier.testTag("switch_camera_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidShutterButton(
    isPortrait: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val outerScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "shutterOuterScale"
    )
    val innerSize by animateDpAsState(
        targetValue = when {
            isCapturing -> 50.dp
            pressed -> 56.dp
            else -> 62.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "shutterInnerSize"
    )

    Box(
        modifier = Modifier
            .size(82.dp)
            .graphicsLayer {
                scaleX = outerScale
                scaleY = outerScale
            }
            .shadow(14.dp, CircleShape, ambientColor = ChampagneGold.copy(alpha = 0.35f))
            .clip(CircleShape)
            .background(Color(0x660B0C10))
            .border(
                width = 3.dp,
                brush = Brush.linearGradient(
                    if (isPortrait) {
                        listOf(ChampagneGoldBright, ChampagneGold.copy(alpha = 0.65f), Color.White.copy(alpha = 0.8f))
                    } else {
                        listOf(Color.White.copy(alpha = 0.9f), ChampagneGold.copy(alpha = 0.65f), Color.White.copy(alpha = 0.45f))
                    }
                ),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isCapturing,
                onClick = onClick
            )
            .testTag("shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        if (isPortrait) {
                            listOf(ChampagneGoldBright, ChampagneGold)
                        } else {
                            listOf(PrimaryWhite, Color(0xFFEAECEF))
                        }
                    )
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.7f), CircleShape)
        )
    }
}

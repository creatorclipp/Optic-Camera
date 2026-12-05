package com.example.ui.camera

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.WbIncandescent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.PortraitBackgroundStyle
import com.example.domain.model.PortraitLightingMode
import com.example.domain.model.PortraitParameters
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver

@Composable
fun PortraitControlsPanel(
    params: PortraitParameters,
    onBlurChanged: (Float) -> Unit,
    onBokehChanged: (Float) -> Unit,
    onLightingSelected: (PortraitLightingMode) -> Unit,
    onLightingIntensityChanged: (Float) -> Unit,
    onBackgroundStyleSelected: (PortraitBackgroundStyle) -> Unit,
    onPickCustomBackground: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassPanel(
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        shadowElevation = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("portrait_glass_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val fStop = 1.2f + (1f - params.blurIntensity) * 6.8f
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.BlurOn,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "DEPTH BLUR",
                        color = PrimaryWhite,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Text(
                    text = String.format("f/%.1f  •  %d%%", fStop, (params.blurIntensity * 100).toInt()),
                    color = ChampagneGold,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Slider(
                value = params.blurIntensity,
                onValueChange = onBlurChanged,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = ChampagneGold,
                    activeTrackColor = ChampagneGold,
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                ),
                modifier = Modifier.testTag("portrait_blur_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "OPTICAL BOKEH",
                    color = SecondarySilver,
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = "${(params.bokehStrength * 100).toInt()}%",
                    color = ChampagneGold,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp
                )
            }
            Slider(
                value = params.bokehStrength,
                onValueChange = onBokehChanged,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = ChampagneGold,
                    activeTrackColor = ChampagneGold,
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                ),
                modifier = Modifier.testTag("portrait_bokeh_slider")
            )

            Text(
                text = "BACKGROUND EFFECT",
                color = SecondarySilver,
                style = MaterialTheme.typography.labelSmall
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PortraitBackgroundStyle.entries.forEach { style ->
                    val selected = params.backgroundStyle == style
                    Surface(
                        color = if (selected) ChampagneGold else Color(0x700F1117),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            0.9.dp,
                            if (selected) ChampagneGold else GlassBorderSoft
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (style == PortraitBackgroundStyle.CUSTOM_IMAGE) {
                                    onPickCustomBackground()
                                } else {
                                    onBackgroundStyleSelected(style)
                                }
                            }
                            .testTag("portrait_bg_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (style == PortraitBackgroundStyle.CUSTOM_IMAGE) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = if (selected) DeepObsidian else PrimaryWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = style.label,
                                color = if (selected) DeepObsidian else PrimaryWhite,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.WbIncandescent,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "PORTRAIT LIGHTING",
                        color = SecondarySilver,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (params.lightingMode != PortraitLightingMode.NATURAL) {
                    Text(
                        text = "${(params.lightingIntensity * 100).toInt()}%",
                        color = ChampagneGold,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PortraitLightingMode.entries.forEach { mode ->
                    val selected = params.lightingMode == mode
                    Surface(
                        color = if (selected) ChampagneGoldGlow else Color(0x700F1117),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            0.9.dp,
                            if (selected) ChampagneGold else GlassBorderSoft
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onLightingSelected(mode) }
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) ChampagneGold else PrimaryWhite,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            if (params.lightingMode != PortraitLightingMode.NATURAL) {
                Slider(
                    value = params.lightingIntensity,
                    onValueChange = onLightingIntensityChanged,
                    valueRange = 0.1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = ChampagneGold,
                        activeTrackColor = ChampagneGold,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    )
                )
            }
        }
    }
}

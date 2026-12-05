package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GlassBlackElevated
import com.example.ui.theme.GlassBlackSurface
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.GlassBorderWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver

/**
 * Translucent Liquid Glass container featuring semi-transparent frosted black body,
 * subtle diagonal glass reflection sheen, semi-transparent white refractive border, and soft elevation.
 */
@Composable
fun LiquidGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    isSelected: Boolean = false,
    elevated: Boolean = false,
    shadowElevation: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val borderBrush = if (isSelected) {
        Brush.linearGradient(
            listOf(
                ChampagneGold.copy(alpha = 0.9f),
                ChampagneGold.copy(alpha = 0.35f),
                ChampagneGold.copy(alpha = 0.75f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.22f)
            )
        )
    }

    val baseFill = when {
        isSelected -> Color(0xB818140C)
        elevated -> GlassBlackElevated
        else -> GlassBlackSurface
    }

    val sheenBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isSelected) 0.16f else 0.12f),
            Color.Transparent,
            Color.White.copy(alpha = 0.03f)
        )
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.65f),
                spotColor = Color.Black.copy(alpha = 0.75f)
            )
            .clip(shape)
            .background(baseFill)
            .background(sheenBrush)
            .border(width = 0.9.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    size: Dp = 48.dp,
    iconSize: Dp = 21.dp,
    tint: Color = if (active) ChampagneGold else PrimaryWhite
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassBtnScale"
    )

    LiquidGlassPanel(
        shape = CircleShape,
        isSelected = active,
        shadowElevation = 8.dp,
        modifier = modifier
            .size(size)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .align(Alignment.Center)
        )
    }
}

@Composable
fun LiquidGlassPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    monospace: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pillScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) ChampagneGoldGlow else Color(0x7A0C0D12),
        label = "pillBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) ChampagneGold else PrimaryWhite.copy(alpha = 0.88f),
        label = "pillText"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) ChampagneGold.copy(alpha = 0.85f) else GlassBorderSoft,
        label = "pillBorder"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.9.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.10f), Color.Transparent)
                    )
                )
                .padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                color = textColor,
                fontFamily = if (monospace) JetBrainsMonoFontFamily else null,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) ChampagneGold.copy(alpha = 0.34f) else Color(0x8814161D),
        label = "switchTrack"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) ChampagneGold else GlassBorderWhite,
        label = "switchBorder"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 4.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "switchThumbOffset"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) ChampagneGold else SecondarySilver,
        label = "switchThumbColor"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(54.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(trackColor)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                )
            )
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(thumbColor)
                .border(0.8.dp, Color.White.copy(alpha = 0.55f), CircleShape)
        )
    }
}

/**
 * Rich obsidian atmospheric canvas with subtle diffused champagne & slate glow orbs
 * so frosted Liquid Glass panels visibly layer and refract depth on Gallery & Settings screens.
 */
@Composable
fun AtmosphericGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepObsidian)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ChampagneGold.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.maxDimension * 0.45f
                ),
                center = Offset(size.width * 0.18f, size.height * 0.14f),
                radius = size.maxDimension * 0.45f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x286B7280), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.52f),
                    radius = size.maxDimension * 0.52f
                ),
                center = Offset(size.width * 0.86f, size.height * 0.52f),
                radius = size.maxDimension * 0.52f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ChampagneGold.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.35f, size.height * 0.9f),
                    radius = size.maxDimension * 0.4f
                ),
                center = Offset(size.width * 0.35f, size.height * 0.9f),
                radius = size.maxDimension * 0.4f
            )
        }
        content()
    }
}

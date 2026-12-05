package com.example.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver
import kotlin.math.roundToInt

private class HorizontalFractionClipShape(private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val right = (size.width * fraction.coerceIn(0f, 1f))
        return Outline.Rectangle(Rect(0f, 0f, right, size.height))
    }
}

@Composable
fun BeforeAfterComparisonView(
    originalUri: String?,
    enhancedUri: String,
    compareEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(DeepObsidian)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (zoomScale * zoom).coerceIn(1f, 4f)
                    zoomScale = nextScale
                    if (nextScale > 1f) {
                        panX += pan.x
                        panY += pan.y
                    } else {
                        panX = 0f
                        panY = 0f
                    }
                }
            }
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)

        val zoomModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = zoomScale
                scaleY = zoomScale
                translationX = panX
                translationY = panY
            }

        AsyncImage(
            model = enhancedUri,
            contentDescription = "Enhanced photo",
            contentScale = ContentScale.Fit,
            modifier = zoomModifier.testTag("enhanced_photo_image")
        )

        if (compareEnabled && !originalUri.isNullOrBlank() && originalUri != enhancedUri) {
            AsyncImage(
                model = originalUri,
                contentDescription = "Original photo",
                contentScale = ContentScale.Fit,
                modifier = zoomModifier.clip(HorizontalFractionClipShape(splitFraction))
            )

            LiquidGlassPanel(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = "ORIGINAL",
                    color = SecondarySilver,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            LiquidGlassPanel(
                shape = RoundedCornerShape(14.dp),
                isSelected = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
            ) {
                Text(
                    text = "AI ENHANCED",
                    color = ChampagneGold,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            val lineOffsetX = (widthPx * splitFraction).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(lineOffsetX - 24, 0) }
                    .width(48.dp)
                    .fillMaxHeight()
                    .pointerInput(widthPx) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            splitFraction = (splitFraction + dragAmount / widthPx).coerceIn(0.04f, 0.96f)
                        }
                    }
                    .testTag("before_after_slider"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.45f),
                                    ChampagneGold,
                                    Color.White.copy(alpha = 0.45f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .shadow(10.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(ChampagneGoldBright, ChampagneGold))
                        )
                        .border(1.dp, PrimaryWhite.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CompareArrows,
                        contentDescription = "Drag to compare original and enhanced",
                        tint = DeepObsidian,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

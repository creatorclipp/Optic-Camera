package com.example.ui.processing

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.ProcessingStage
import com.example.ui.camera.ActiveProcessingState
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorderWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver

@Composable
fun ProcessingScreen(
    processingState: ActiveProcessingState,
    onCancelSafely: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "liquidShimmer")
    val shimmerAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )

    val stages = listOf(
        ProcessingStage.PREPARING,
        ProcessingStage.ANALYZING_SCENE,
        ProcessingStage.FACE_RESTORATION,
        ProcessingStage.AI_ENHANCEMENT,
        ProcessingStage.SAVING_RESULT
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian)
            .testTag("processing_screen")
    ) {
        // Frosted blurred full-bleed background from captured photo
        processingState.sourcePreviewUri?.let { uri ->
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.fillMaxSize().blur(28.dp)
            } else {
                Modifier.fillMaxSize()
            }
            AsyncImage(
                model = uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = blurModifier
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xBA06070A),
                                Color(0x9E06070A),
                                Color(0xDA06070A)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar with safe cancel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPanel(shape = RoundedCornerShape(18.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "OPTIC AI ENGINE",
                            color = PrimaryWhite,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (processingState.canCancelSafely) {
                    OutlinedButton(
                        onClick = onCancelSafely,
                        border = BorderStroke(0.9.dp, GlassBorderWhite),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("cancel_processing_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = PrimaryWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Cancel", color = PrimaryWhite, fontSize = 12.sp)
                    }
                }
            }

            // Large Liquid Glass Photo Preview
            LiquidGlassPanel(
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    processingState.sourcePreviewUri?.let { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Captured photo being enhanced",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                                .clip(RoundedCornerShape(22.dp))
                        )
                    }

                    // Specular light sheen pulse
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        ChampagneGold.copy(alpha = shimmerAlpha * 0.14f),
                                        Color.Transparent,
                                        Color.White.copy(alpha = shimmerAlpha * 0.10f)
                                    )
                                )
                            )
                    )

                    // Center floating Champagne Gold progress ring
                    LiquidGlassPanel(
                        shape = RoundedCornerShape(24.dp),
                        isSelected = true,
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                progress = { processingState.progress.progress.coerceIn(0.05f, 1f) },
                                color = ChampagneGold,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                strokeWidth = 3.5.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Column {
                                Text(
                                    text = "${(processingState.progress.progress * 100).toInt()}%",
                                    color = ChampagneGoldBright,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = String.format("%.1fs", processingState.elapsedMs / 1000f),
                                    color = SecondarySilver,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // Translucent Floating Liquid Glass Status Panel
            LiquidGlassPanel(
                shape = RoundedCornerShape(26.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = processingState.progress.stage.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = PrimaryWhite
                    )
                    Text(
                        text = processingState.progress.detail.ifBlank { "Restoring micro-detail on-device" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondarySilver
                    )

                    LinearProgressIndicator(
                        progress = { processingState.progress.progress.coerceIn(0.05f, 1f) },
                        color = ChampagneGold,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    val currentOrdinal = processingState.progress.stage.ordinal
                    stages.forEach { st ->
                        val isDone = currentOrdinal > st.ordinal
                        val isActive = currentOrdinal == st.ordinal
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = when {
                                    isDone -> EmeraldSuccess
                                    isActive -> ChampagneGold
                                    else -> Color.White.copy(alpha = 0.22f)
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = st.label,
                                color = when {
                                    isDone -> PrimaryWhite
                                    isActive -> ChampagneGold
                                    else -> SecondarySilver.copy(alpha = 0.5f)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}

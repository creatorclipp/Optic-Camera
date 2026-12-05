package com.example.ui.viewer

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.MediaStoreRepository
import com.example.domain.model.PortraitBackgroundStyle
import com.example.ui.camera.PortraitControlsPanel
import com.example.ui.components.AtmosphericGlassBackdrop
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonDestructive
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GlassBlackElevated
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhancedViewerScreen(
    viewModel: ViewerViewModel,
    mediaStoreRepository: MediaStoreRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var compareActive by remember { mutableStateOf(true) }
    var showPortraitEditor by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val customBgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.updatePortraitParams {
                it.copy(
                    backgroundStyle = PortraitBackgroundStyle.CUSTOM_IMAGE,
                    customBackgroundUri = uri.toString()
                )
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onBack()
    }

    Scaffold(
        containerColor = DeepObsidian,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        AtmosphericGlassBackdrop {
            val record = uiState.record
            if (record == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading photo...", color = SecondarySilver)
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    BeforeAfterComparisonView(
                        originalUri = record.originalUri,
                        enhancedUri = record.displayUri,
                        compareEnabled = compareActive
                    )

                    // Floating Frosted Top Toolbar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            modifier = Modifier.testTag("viewer_back_button")
                        )

                        record.telemetry?.let { tel ->
                            LiquidGlassPanel(shape = RoundedCornerShape(20.dp)) {
                                Text(
                                    text = "${tel.outputWidth}×${tel.outputHeight}  •  ${tel.processingTimeMs}ms",
                                    color = ChampagneGold,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassIconButton(
                                icon = Icons.Filled.Compare,
                                contentDescription = "Toggle Original Comparison",
                                active = compareActive,
                                onClick = { compareActive = !compareActive },
                                modifier = Modifier.testTag("viewer_compare_toggle")
                            )
                            LiquidGlassIconButton(
                                icon = Icons.Filled.Info,
                                contentDescription = "Photo Information",
                                onClick = { showInfoSheet = true },
                                modifier = Modifier.testTag("viewer_info_button")
                            )
                        }
                    }

                    // Reprocessing Overlay
                    if (uiState.isReprocessing) {
                        Surface(
                            color = Color(0xCC06070A),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                LiquidGlassPanel(
                                    shape = RoundedCornerShape(26.dp),
                                    elevated = true,
                                    modifier = Modifier.padding(28.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = uiState.reprocessProgress.stage.label,
                                            color = PrimaryWhite,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        LinearProgressIndicator(
                                            progress = { uiState.reprocessProgress.progress.coerceIn(0.05f, 1f) },
                                            color = ChampagneGold,
                                            trackColor = Color.White.copy(alpha = 0.14f),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating Bottom Liquid Glass Stack
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(visible = showPortraitEditor) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PortraitControlsPanel(
                                    params = uiState.portraitParams,
                                    onBlurChanged = { v -> viewModel.updatePortraitParams { it.copy(blurIntensity = v) } },
                                    onBokehChanged = { v -> viewModel.updatePortraitParams { it.copy(bokehStrength = v) } },
                                    onLightingSelected = { m -> viewModel.updatePortraitParams { it.copy(lightingMode = m) } },
                                    onLightingIntensityChanged = { v -> viewModel.updatePortraitParams { it.copy(lightingIntensity = v) } },
                                    onBackgroundStyleSelected = { s -> viewModel.updatePortraitParams { it.copy(backgroundStyle = s) } },
                                    onPickCustomBackground = {
                                        customBgPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                )
                                Button(
                                    onClick = {
                                        showPortraitEditor = false
                                        viewModel.reprocessPhoto(forcePortraitMode = true)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChampagneGold,
                                        contentColor = DeepObsidian
                                    ),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .testTag("apply_portrait_edit_button")
                                ) {
                                    Text("Apply Portrait Render", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        LiquidGlassPanel(
                            shape = RoundedCornerShape(30.dp),
                            elevated = true,
                            shadowElevation = 20.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ViewerGlassAction(
                                    icon = Icons.Filled.SaveAlt,
                                    label = "Save",
                                    onClick = viewModel::saveCopyToGallery,
                                    tag = "viewer_save_button"
                                )
                                ViewerGlassAction(
                                    icon = Icons.Filled.Share,
                                    label = "Share",
                                    onClick = {
                                        val shareIntent = mediaStoreRepository.createShareIntent(record.displayUri, false)
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Photo"))
                                    },
                                    tag = "viewer_share_button"
                                )
                                ViewerGlassAction(
                                    icon = Icons.Filled.AutoFixHigh,
                                    label = "Enhance",
                                    tint = ChampagneGold,
                                    onClick = { viewModel.reprocessPhoto(forcePortraitMode = false) },
                                    tag = "viewer_reprocess_button"
                                )
                                ViewerGlassAction(
                                    icon = Icons.Filled.Tune,
                                    label = "Portrait",
                                    tint = if (showPortraitEditor || record.isPortrait) ChampagneGold else PrimaryWhite,
                                    onClick = { showPortraitEditor = !showPortraitEditor },
                                    tag = "viewer_portrait_edit_button"
                                )
                                ViewerGlassAction(
                                    icon = Icons.Filled.Delete,
                                    label = "Delete",
                                    tint = CrimsonDestructive,
                                    onClick = { showDeleteConfirm = true },
                                    tag = "viewer_delete_button"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            containerColor = GlassBlackElevated,
            contentColor = PrimaryWhite
        ) {
            val meta = uiState.exifMetadata
            val tel = uiState.record?.telemetry
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Photo & AI Telemetry", style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                InfoRow("Dimensions", "${meta.width} × ${meta.height} px")
                InfoRow("File Size", "${(meta.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB")
                meta.deviceModel?.let { InfoRow("Camera", it) }
                meta.iso?.let { InfoRow("ISO", it) }
                meta.shutterSpeed?.let { InfoRow("Shutter", it) }
                meta.fNumber?.let { InfoRow("Aperture", it) }
                meta.focalLength?.let { InfoRow("Focal Length", it) }
                meta.dateTaken?.let { InfoRow("Captured", it) }

                if (tel != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("AI Restoration Pipeline", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    InfoRow("Engine", tel.engineSummary)
                    InfoRow("Processing Time", "${tel.processingTimeMs} ms")
                    InfoRow("Faces Detected", "${tel.facesDetected}")
                    InfoRow("Real-ESRGAN ONNX", if (tel.usedOnnxSuperResolution) "Active" else "Optional / Skipped")
                    InfoRow("GFPGAN ONNX", if (tel.usedOnnxFaceRestoration) "Active" else "Landmark fallback")
                    InfoRow("ML Kit Segmentation", if (tel.usedMlKitSegmentation) "Active" else "Off")
                    InfoRow("NNAPI Hardware", if (tel.usedNnapiAcceleration) "Enabled" else "CPU / XNNPACK")
                    if (tel.notes.isNotBlank()) {
                        Text(tel.notes, style = MaterialTheme.typography.bodyMedium, color = SecondarySilver)
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            containerColor = GlassBlackElevated,
            titleContentColor = PrimaryWhite,
            textContentColor = SecondarySilver,
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Photo?") },
            text = { Text("This will remove both the enhanced and original capture from OpticAI.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePhoto()
                    }
                ) {
                    Text("Delete", color = CrimsonDestructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = ChampagneGold)
                }
            }
        )
    }
}

@Composable
private fun ViewerGlassAction(
    icon: ImageVector,
    label: String,
    tint: Color = PrimaryWhite,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = SecondarySilver, fontSize = 13.sp)
        Text(
            text = value,
            color = PrimaryWhite,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

package com.example.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AppThemeMode
import com.example.domain.model.EnhancementQuality
import com.example.domain.model.ImageResolutionPreset
import com.example.domain.model.ProcessingMode
import com.example.ui.components.AtmosphericGlassBackdrop
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSwitch
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenAiModels: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val storage by viewModel.storageSummary.collectAsStateWithLifecycle()
    val models by viewModel.modelStatuses.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshStorage()
    }

    Scaffold(containerColor = DeepObsidian) { _ ->
        AtmosphericGlassBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Frosted Glass Header
                LiquidGlassPanel(
                    shape = RoundedCornerShape(26.dp),
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            modifier = Modifier.testTag("settings_back_button")
                        )
                        Text(
                            text = "Camera & AI Settings",
                            style = MaterialTheme.typography.titleLarge,
                            color = PrimaryWhite
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val installedCount = models.count { it.isInstalled }
                    LiquidGlassPanel(
                        shape = RoundedCornerShape(22.dp),
                        isSelected = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAiModels)
                            .testTag("open_ai_models_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Memory,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ONNX Neural Restoration Models",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryWhite
                                )
                                Text(
                                    text = "Real-ESRGAN & GFPGAN ($installedCount/${models.size} installed) • On-device",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SecondarySilver
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = ChampagneGold
                            )
                        }
                    }

                    SectionHeader("AI Enhancement Engine")
                    GlassSettingSwitchCard(
                        title = "AI Auto Enhance",
                        subtitle = "Automatically enhance every captured photo on-device",
                        checked = settings.aiAutoEnhance,
                        onCheckedChange = viewModel::setAiAutoEnhance,
                        tag = "setting_ai_auto_enhance"
                    )
                    GlassSettingSwitchCard(
                        title = "AI Face Restoration",
                        subtitle = "Recover facial & eye micro-detail while preserving identity",
                        checked = settings.aiFaceRestoration,
                        onCheckedChange = viewModel::setAiFaceRestoration,
                        tag = "setting_ai_face_restoration"
                    )
                    GlassSettingSwitchCard(
                        title = "Face Enhancement",
                        subtitle = "Natural skin texture & iris clarity enhancement",
                        checked = settings.faceEnhancement,
                        onCheckedChange = viewModel::setFaceEnhancement,
                        tag = "setting_face_enhancement"
                    )

                    SectionHeader("AI Portrait Mode")
                    GlassSettingSwitchCard(
                        title = "AI Portrait Mode",
                        subtitle = "Enable ML Kit subject segmentation & depth bokeh",
                        checked = settings.aiPortraitMode,
                        onCheckedChange = viewModel::setAiPortraitMode,
                        tag = "setting_ai_portrait"
                    )
                    GlassSettingSwitchCard(
                        title = "Automatic Background Blur",
                        subtitle = "Apply DSLR-style depth blur automatically in Portrait Mode",
                        checked = settings.automaticBackgroundBlur,
                        onCheckedChange = viewModel::setAutoBackgroundBlur,
                        tag = "setting_auto_bg_blur"
                    )
                    LiquidGlassPanel(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Default Blur Intensity",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryWhite
                                )
                                Text(
                                    text = "${(settings.defaultBlurIntensity * 100).toInt()}%",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = settings.defaultBlurIntensity,
                                onValueChange = viewModel::setDefaultBlur,
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ChampagneGold,
                                    activeTrackColor = ChampagneGold,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                )
                            )
                        }
                    }

                    SectionHeader("Quality & Hardware")
                    GlassChipGroupCard(
                        title = "Enhancement Quality",
                        items = EnhancementQuality.entries,
                        selected = settings.enhancementQuality,
                        label = { it.label },
                        subtitle = settings.enhancementQuality.description,
                        onSelected = viewModel::setEnhancementQuality
                    )
                    GlassChipGroupCard(
                        title = "Image Resolution",
                        items = ImageResolutionPreset.entries,
                        selected = settings.imageResolution,
                        label = { it.label },
                        subtitle = "Maximum resolution cap for memory safety",
                        onSelected = viewModel::setImageResolution
                    )
                    GlassChipGroupCard(
                        title = "Processing Mode",
                        items = ProcessingMode.entries,
                        selected = settings.processingMode,
                        label = { it.label },
                        subtitle = settings.processingMode.description,
                        onSelected = viewModel::setProcessingMode
                    )

                    SectionHeader("Photo Storage & Glass Theme")
                    GlassSettingSwitchCard(
                        title = "Save Original Photo",
                        subtitle = "Keep unedited original photo alongside enhanced photo",
                        checked = settings.saveOriginalPhoto,
                        onCheckedChange = viewModel::setSaveOriginal,
                        tag = "setting_save_original"
                    )
                    GlassSettingSwitchCard(
                        title = "Auto Save Enhanced Photo",
                        subtitle = "Write enhanced photos directly to Pictures/OpticAI",
                        checked = settings.autoSaveEnhancedPhoto,
                        onCheckedChange = viewModel::setAutoSaveEnhanced,
                        tag = "setting_auto_save_enhanced"
                    )
                    GlassChipGroupCard(
                        title = "Liquid Glass Surface Tint",
                        items = AppThemeMode.entries,
                        selected = settings.themeMode,
                        label = { it.label },
                        subtitle = "Adjust dark frosted glass depth across Gallery & Settings",
                        onSelected = viewModel::setThemeMode
                    )

                    LiquidGlassPanel(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("storage_info_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Storage,
                                    contentDescription = null,
                                    tint = ChampagneGold
                                )
                                Text(
                                    "Storage Information",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryWhite
                                )
                            }
                            StorageRow("Captured Photos", "${storage.photoCount} items (${formatBytes(storage.galleryBytes)})")
                            StorageRow("ONNX AI Models", formatBytes(storage.modelsBytes))
                            StorageRow("Device Available Space", formatBytes(storage.availableBytes))
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = ChampagneGold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun GlassSettingSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    LiquidGlassPanel(
        shape = RoundedCornerShape(22.dp),
        isSelected = checked,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = PrimaryWhite)
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = SecondarySilver)
            }
            LiquidGlassSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

@Composable
private fun <T> GlassChipGroupCard(
    title: String,
    items: List<T>,
    selected: T,
    label: (T) -> String,
    subtitle: String,
    onSelected: (T) -> Unit
) {
    LiquidGlassPanel(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = PrimaryWhite)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { item ->
                    LiquidGlassPill(
                        label = label(item),
                        selected = item == selected,
                        onClick = { onSelected(item) }
                    )
                }
            }
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = SecondarySilver)
        }
    }
}

@Composable
private fun StorageRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = SecondarySilver, fontSize = 13.sp)
        Text(
            text = value,
            color = PrimaryWhite,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format("%.2f GB", mb / 1024.0)
    } else {
        String.format("%.1f MB", mb)
    }
}

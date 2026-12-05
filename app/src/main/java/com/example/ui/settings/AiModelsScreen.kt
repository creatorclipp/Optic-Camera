package com.example.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AiModelId
import com.example.ui.components.AtmosphericGlassBackdrop
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonDestructive
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorderWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver

@Composable
fun AiModelsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val models by viewModel.modelStatuses.collectAsStateWithLifecycle()
    var pendingImportTarget by remember { mutableStateOf<AiModelId?>(null) }

    val openOnnxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = pendingImportTarget
        if (uri != null && target != null) {
            viewModel.importLocalModel(target, uri)
        }
        pendingImportTarget = null
    }

    Scaffold(containerColor = DeepObsidian) { _ ->
        AtmosphericGlassBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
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
                            modifier = Modifier.testTag("models_back_button")
                        )
                        Text(
                            text = "ONNX AI Models",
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
                    LiquidGlassPanel(
                        shape = RoundedCornerShape(22.dp),
                        isSelected = true
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = ChampagneGold
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "100% On-Device Inference & Privacy",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryWhite
                                )
                                Text(
                                    text = "User photos are never uploaded to external servers. Downloading ONNX weights uses HTTPS only with your tap, or you can import local .onnx files.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SecondarySilver
                                )
                            }
                        }
                    }

                    models.forEach { status ->
                        LiquidGlassPanel(
                            shape = RoundedCornerShape(22.dp),
                            isSelected = status.isInstalled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("model_card_${status.spec.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            status.spec.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PrimaryWhite
                                        )
                                        Text(
                                            text = "${status.spec.fileName}  •  ~${status.spec.approxSizeMb} MB",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            color = SecondarySilver
                                        )
                                    }
                                    if (status.isInstalled) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Installed",
                                            tint = EmeraldSuccess
                                        )
                                    }
                                }

                                Text(
                                    text = status.spec.purpose,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SecondarySilver
                                )

                                if (status.isDownloading) {
                                    LinearProgressIndicator(
                                        progress = { status.downloadProgress.coerceIn(0.02f, 1f) },
                                        color = ChampagneGold,
                                        trackColor = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (status.statusMessage.isNotBlank()) {
                                    Text(
                                        text = status.statusMessage,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = if (status.isInstalled) EmeraldSuccess else ChampagneGold
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!status.isInstalled) {
                                        Button(
                                            onClick = { viewModel.downloadModel(status.spec) },
                                            enabled = !status.isDownloading,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ChampagneGold,
                                                contentColor = DeepObsidian
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.size(6.dp))
                                            Text("Download", fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { viewModel.deleteModel(status.spec) },
                                            border = BorderStroke(1.dp, CrimsonDestructive.copy(alpha = 0.6f)),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, tint = CrimsonDestructive, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.size(6.dp))
                                            Text("Remove", color = CrimsonDestructive)
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            pendingImportTarget = status.spec
                                            openOnnxLauncher.launch(arrayOf("*/*"))
                                        },
                                        enabled = !status.isDownloading,
                                        border = BorderStroke(1.dp, GlassBorderWhite),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = PrimaryWhite, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Import .onnx", color = PrimaryWhite)
                                    }
                                }
                            }
                        }
                    }

                    LiquidGlassPanel(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "Bundled Always-On Engines",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampagneGold
                            )
                            Text(
                                text = "• Google ML Kit Selfie Segmentation (Subject, hair & shoulder separation)\n" +
                                    "• Google ML Kit Face Detection (Landmarks & eye regions)\n" +
                                    "• ONNX Runtime 1.22 (NNAPI hardware delegate + XNNPACK CPU)\n" +
                                    "• Computational HDR+, Bilateral Denoise & DSLR Bokeh Engine",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SecondarySilver
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

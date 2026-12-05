package com.example.ui.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.CameraMode
import com.example.domain.model.PortraitBackgroundStyle
import com.example.ui.components.AtmosphericGlassBackdrop
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GlassBorderWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val recentPhotos by viewModel.recentPhotos.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val customBgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.updatePortraitBackground(PortraitBackgroundStyle.CUSTOM_IMAGE, uri.toString())
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
        viewModel.events.collect { event ->
            if (event is CameraEvent.ShowMessage) {
                snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(
        hasCameraPermission,
        uiState.cameraMode,
        uiState.isFrontCamera,
        uiState.hdrMode
    ) {
        if (hasCameraPermission) {
            viewModel.bindCamera(lifecycleOwner, previewView)
        }
    }

    Scaffold(
        containerColor = DeepObsidian,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DeepObsidian)
        ) {
            if (!hasCameraPermission) {
                LiquidCameraPermissionGate(
                    onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenAppSettings = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                        )
                    }
                )
            } else {
                // Full-Screen Live CameraX Preview
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(uiState.capabilities.minZoom, uiState.capabilities.maxZoom) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (abs(zoom - 1f) > 0.01f) {
                                    viewModel.setZoom(uiState.zoomRatio * zoom)
                                }
                            }
                        }
                        .also {
                            previewView.setOnTouchListener { v, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    val nx = (event.x / v.width.coerceAtLeast(1))
                                    val ny = (event.y / v.height.coerceAtLeast(1))
                                    viewModel.tapToFocus(previewView, event.x, event.y, nx, ny)
                                }
                                false
                            }
                        }
                )

                // Natural Champagne Gold Focus Indicator
                uiState.focusIndicatorPoint?.let { (fx, fy) ->
                    val sizePx = with(LocalDensity.current) { 68.dp.toPx() }
                    val focusScale by animateFloatAsState(
                        targetValue = 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "focusRingScale"
                    )
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (fx - sizePx / 2f).roundToInt(),
                                    (fy - sizePx / 2f).roundToInt()
                                )
                            }
                            .size(68.dp)
                            .graphicsLayer {
                                scaleX = focusScale
                                scaleY = focusScale
                            }
                            .border(1.5.dp, ChampagneGold, CircleShape)
                            .background(ChampagneGold.copy(alpha = 0.08f), CircleShape)
                    )
                }

                // Top Glass Panel + Secondary Glass Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 10.dp)
                        .align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidTopGlassPanel(
                        flashMode = uiState.flashMode,
                        hdrMode = uiState.hdrMode,
                        aiAutoEnhance = settings.aiAutoEnhance,
                        timerOption = uiState.timerOption,
                        onFlashClick = viewModel::cycleFlashMode,
                        onHdrClick = viewModel::cycleHdrMode,
                        onAiClick = viewModel::toggleAiAutoEnhance,
                        onTimerClick = viewModel::cycleTimer,
                        onSettingsClick = onOpenSettings
                    )

                    SecondaryGlassControlsRow(
                        aiAutoEnhance = settings.aiAutoEnhance,
                        resolutionPreset = settings.imageResolution,
                        onToggleAiEnhance = viewModel::toggleAiAutoEnhance,
                        onCycleResolution = viewModel::cycleResolutionPreset
                    )

                    AnimatedVisibility(
                        visible = uiState.cameraMode == CameraMode.PORTRAIT,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        LiquidGlassPanel(
                            shape = RoundedCornerShape(18.dp),
                            isSelected = true,
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = "AI SUBJECT DETECTION  •  ${uiState.portraitParams.backgroundStyle.label.uppercase()}",
                                color = ChampagneGold,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    uiState.cameraError?.let { errorMsg ->
                        LiquidGlassPanel(
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = errorMsg,
                                    color = PrimaryWhite,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { viewModel.bindCamera(lifecycleOwner, previewView) },
                                    border = BorderStroke(1.dp, ChampagneGold)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Retry camera",
                                        tint = ChampagneGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Timer Countdown
                if (uiState.countdownSecondsLeft > 0) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LiquidGlassPanel(
                            shape = RoundedCornerShape(28.dp),
                            isSelected = true,
                            elevated = true
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 34.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = uiState.countdownSecondsLeft.toString(),
                                    color = ChampagneGold,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 72.sp
                                )
                                OutlinedButton(
                                    onClick = viewModel::cancelTimer,
                                    border = BorderStroke(1.dp, GlassBorderWhite)
                                ) {
                                    Text("Cancel", color = PrimaryWhite)
                                }
                            }
                        }
                    }
                }

                // Bottom Floating Liquid Glass Stack
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedVisibility(
                        visible = uiState.cameraMode == CameraMode.PORTRAIT && uiState.isPortraitSheetOpen,
                        enter = fadeIn() + slideInVertically { it / 3 },
                        exit = fadeOut() + slideOutVertically { it / 3 }
                    ) {
                        PortraitControlsPanel(
                            params = uiState.portraitParams,
                            onBlurChanged = viewModel::updatePortraitBlur,
                            onBokehChanged = viewModel::updatePortraitBokeh,
                            onLightingSelected = viewModel::updatePortraitLighting,
                            onLightingIntensityChanged = viewModel::updatePortraitLightingIntensity,
                            onBackgroundStyleSelected = { viewModel.updatePortraitBackground(it) },
                            onPickCustomBackground = {
                                customBgPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                    }

                    MinimalZoomGlassBar(
                        currentZoom = uiState.zoomRatio,
                        minZoom = uiState.capabilities.minZoom,
                        maxZoom = uiState.capabilities.maxZoom,
                        onZoomSelected = viewModel::setZoom
                    )

                    BottomLiquidGlassDock(
                        selectedMode = uiState.cameraMode,
                        latestPhotoUri = recentPhotos.firstOrNull()?.displayUri,
                        isCapturing = uiState.isCapturing,
                        isPortraitControlsOpen = uiState.isPortraitSheetOpen,
                        onModeSelected = viewModel::selectMode,
                        onGalleryClick = onOpenGallery,
                        onShutterClick = viewModel::onShutterClicked,
                        onSwitchCameraClick = viewModel::toggleFrontBackCamera,
                        onTogglePortraitControls = viewModel::togglePortraitSheet
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidCameraPermissionGate(
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    AtmosphericGlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassPanel(
                shape = RoundedCornerShape(30.dp),
                elevated = true
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .clip(CircleShape)
                            .background(ChampagneGold.copy(alpha = 0.16f))
                            .border(1.2.dp, ChampagneGold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.camera_permission_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = PrimaryWhite,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.camera_permission_rationale),
                        style = MaterialTheme.typography.bodyLarge,
                        color = SecondarySilver,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneGold,
                            contentColor = DeepObsidian
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_camera_permission_button")
                    ) {
                        Text(
                            text = stringResource(R.string.grant_permission),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        border = BorderStroke(1.dp, GlassBorderWhite),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.open_settings),
                            color = PrimaryWhite
                        )
                    }
                }
            }
        }
    }
}

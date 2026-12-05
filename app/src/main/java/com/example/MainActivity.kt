package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.camera.CameraController
import com.example.ui.camera.CameraEvent
import com.example.ui.camera.CameraScreen
import com.example.ui.camera.CameraViewModel
import com.example.ui.gallery.GalleryScreen
import com.example.ui.gallery.GalleryViewModel
import com.example.ui.navigation.AiModelsRoute
import com.example.ui.navigation.CameraRoute
import com.example.ui.navigation.GalleryRoute
import com.example.ui.navigation.ProcessingRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.ViewerRoute
import com.example.ui.processing.ProcessingScreen
import com.example.ui.settings.AiModelsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.OpticAiTheme
import com.example.ui.viewer.EnhancedViewerScreen
import com.example.ui.viewer.ViewerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as OpticAiApplication
        val cameraController = CameraController(applicationContext)

        setContent {
            val settings by app.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.domain.model.AppSettings()
            )

            OpticAiTheme(themeMode = settings.themeMode) {
                val navController = rememberNavController()

                val cameraViewModel: CameraViewModel = viewModel(
                    factory = remember {
                        CameraViewModel.Factory(
                            cameraController = cameraController,
                            settingsRepository = app.settingsRepository,
                            photoHistoryRepository = app.photoHistoryRepository,
                            mediaStoreRepository = app.mediaStoreRepository,
                            aiPhotoProcessor = app.aiPhotoProcessor
                        )
                    }
                )

                LaunchedEffect(cameraViewModel) {
                    cameraViewModel.events.collect { event ->
                        when (event) {
                            CameraEvent.NavigateToProcessing -> {
                                navController.navigate(ProcessingRoute) {
                                    launchSingleTop = true
                                }
                            }
                            CameraEvent.ProcessingCancelled -> {
                                navController.popBackStack(CameraRoute, inclusive = false)
                            }
                            is CameraEvent.ProcessingComplete -> {
                                navController.navigate(ViewerRoute(event.recordId)) {
                                    popUpTo(ProcessingRoute) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                            is CameraEvent.ShowMessage -> Unit
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = CameraRoute
                ) {
                    composable<CameraRoute> {
                        CameraScreen(
                            viewModel = cameraViewModel,
                            onOpenGallery = { navController.navigate(GalleryRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) }
                        )
                    }

                    composable<ProcessingRoute> {
                        val procState by cameraViewModel.processingState.collectAsStateWithLifecycle()
                        ProcessingScreen(
                            processingState = procState,
                            onCancelSafely = cameraViewModel::cancelProcessing
                        )
                    }

                    composable<ViewerRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<ViewerRoute>()
                        val viewerViewModel: ViewerViewModel = viewModel(
                            key = "viewer_${route.recordId}",
                            factory = ViewerViewModel.Factory(
                                recordId = route.recordId,
                                photoHistoryRepository = app.photoHistoryRepository,
                                mediaStoreRepository = app.mediaStoreRepository,
                                settingsRepository = app.settingsRepository,
                                aiPhotoProcessor = app.aiPhotoProcessor
                            )
                        )
                        EnhancedViewerScreen(
                            viewModel = viewerViewModel,
                            mediaStoreRepository = app.mediaStoreRepository,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<GalleryRoute> {
                        val galleryViewModel: GalleryViewModel = viewModel(
                            factory = remember {
                                GalleryViewModel.Factory(
                                    photoHistoryRepository = app.photoHistoryRepository,
                                    mediaStoreRepository = app.mediaStoreRepository
                                )
                            }
                        )
                        GalleryScreen(
                            viewModel = galleryViewModel,
                            onBack = { navController.popBackStack() },
                            onPhotoSelected = { recordId ->
                                navController.navigate(ViewerRoute(recordId))
                            },
                            onImportPhotoToEnhance = { uri ->
                                cameraViewModel.processExternalPickedPhoto(uri)
                            }
                        )
                    }

                    composable<SettingsRoute> {
                        val settingsViewModel: SettingsViewModel = viewModel(
                            factory = remember {
                                SettingsViewModel.Factory(
                                    settingsRepository = app.settingsRepository,
                                    mediaStoreRepository = app.mediaStoreRepository,
                                    photoHistoryRepository = app.photoHistoryRepository,
                                    onnxModelManager = app.onnxModelManager
                                )
                            }
                        )
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenAiModels = { navController.navigate(AiModelsRoute) }
                        )
                    }

                    composable<AiModelsRoute> {
                        val settingsViewModel: SettingsViewModel = viewModel(
                            factory = remember {
                                SettingsViewModel.Factory(
                                    settingsRepository = app.settingsRepository,
                                    mediaStoreRepository = app.mediaStoreRepository,
                                    photoHistoryRepository = app.photoHistoryRepository,
                                    onnxModelManager = app.onnxModelManager
                                )
                            }
                        )
                        AiModelsScreen(
                            viewModel = settingsViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

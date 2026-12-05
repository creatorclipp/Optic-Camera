package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object CameraRoute

@Serializable
object ProcessingRoute

@Serializable
data class ViewerRoute(val recordId: Long)

@Serializable
object GalleryRoute

@Serializable
object SettingsRoute

@Serializable
object AiModelsRoute

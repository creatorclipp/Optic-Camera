package com.example.ui.gallery

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.GalleryCategory
import com.example.domain.model.PhotoRecord
import com.example.ui.components.AtmosphericGlassBackdrop
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPanel
import com.example.ui.components.LiquidGlassPill
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondarySilver

@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onBack: () -> Unit,
    onPhotoSelected: (Long) -> Unit,
    onImportPhotoToEnhance: (Uri) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportPhotoToEnhance(uri)
    }

    Scaffold(
        containerColor = DeepObsidian,
        floatingActionButton = {
            LiquidGlassPanel(
                shape = RoundedCornerShape(24.dp),
                isSelected = true,
                elevated = true,
                shadowElevation = 18.dp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .clickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("enhance_any_photo_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = ChampagneGold)
                    Text(
                        text = "Enhance Photo",
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    ) { _ ->
        AtmosphericGlassBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Frosted Glass Navigation Header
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
                            contentDescription = "Back to Camera",
                            onClick = onBack,
                            modifier = Modifier.testTag("gallery_back_button")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smart Gallery",
                                style = MaterialTheme.typography.titleLarge,
                                color = PrimaryWhite
                            )
                            Text(
                                text = "${uiState.totalCount} photos",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = SecondarySilver
                            )
                        }
                    }
                }

                // Glass Category Filter Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GalleryCategory.entries.forEach { category ->
                        LiquidGlassPill(
                            label = category.label,
                            selected = category == uiState.selectedCategory,
                            onClick = { viewModel.selectCategory(category) },
                            modifier = Modifier.testTag("gallery_cat_${category.name.lowercase()}")
                        )
                    }
                }

                if (uiState.photos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LiquidGlassPanel(shape = RoundedCornerShape(28.dp)) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoLibrary,
                                    contentDescription = null,
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "No ${uiState.selectedCategory.label} yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryWhite
                                )
                                Text(
                                    text = "Capture in Photo or Portrait mode, or tap Enhance Photo to restore any image on-device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SecondarySilver,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 116.dp),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.photos, key = { it.id }) { item ->
                            LiquidGalleryTile(
                                record = item,
                                onClick = { onPhotoSelected(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGalleryTile(
    record: PhotoRecord,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(0.84f)
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x88101218))
            .border(0.9.dp, GlassBorderSoft, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("gallery_item_${record.id}")
    ) {
        AsyncImage(
            model = record.displayUri,
            contentDescription = record.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                    )
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(7.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (record.isEnhanced) {
                LiquidGlassPanel(
                    shape = RoundedCornerShape(8.dp),
                    isSelected = true,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = "AI",
                            color = ChampagneGold,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (record.isPortrait) {
                LiquidGlassPanel(
                    shape = RoundedCornerShape(8.dp),
                    isSelected = true,
                    shadowElevation = 2.dp
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = "Portrait",
                        tint = ChampagneGold,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(10.dp)
                    )
                }
            }
        }
    }
}

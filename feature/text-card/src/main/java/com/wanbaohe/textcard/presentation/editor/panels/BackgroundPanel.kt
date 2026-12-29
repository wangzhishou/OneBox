/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.textcard.presentation.editor.panels

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSync
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.widget.editor.LocalEditorPanelCollapse
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.meshGradient
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.EditorialPreset
import com.wanbaohe.textcard.domain.model.EditorialPresets
import com.wanbaohe.textcard.domain.model.GradientPresets
import com.wanbaohe.textcard.domain.model.PaperKind
import com.wanbaohe.textcard.domain.model.StationeryPaper
import com.wanbaohe.textcard.domain.model.isDarkSurface
import com.wanbaohe.textcard.domain.render.MESH_RESOLUTION
import com.wanbaohe.textcard.domain.render.toPointPairs
import com.wanbaohe.textcard.presentation.editor.drawCardArchetypeOrnaments
import com.wanbaohe.textcard.presentation.editor.drawFilmGrain
import com.wanbaohe.textcard.presentation.editor.drawPaperTexture
import com.wanbaohe.textcard.presentation.screenLogic.TextCardComponent
import kotlin.math.roundToInt

private data class StationeryCategory(val key: String, val label: String)

@Composable
fun StationeryPanel(component: TextCardComponent) {
    val background = component.background
    val imagePicker = rememberImagePicker { uri: Uri ->
        component.updateBackground(BackgroundSpec.Image(uri.toString()))
    }
    var selectedCategory by rememberSaveable { mutableStateOf(CategoryFeatured) }
    val featuredLabel = stringResource(R.string.textcard_category_featured)
    val papersLabel = stringResource(R.string.textcard_category_papers)
    val basicLabel = stringResource(R.string.textcard_basic_papers)
    val gradientLabel = stringResource(R.string.textcard_gradient)
    val galleryLabel = stringResource(R.string.textcard_gallery_image)
    val categories = remember(
        component.stationeryPapers,
        featuredLabel,
        papersLabel,
        basicLabel,
        gradientLabel,
        galleryLabel,
    ) {
        buildList {
            add(StationeryCategory(CategoryFeatured, featuredLabel))
            component.stationeryPapers.forEach { paper ->
                val key = "remote:${paper.category}"
                if (none { it.key == key }) {
                    val label = paper.categoryLabel.ifBlank {
                        if (paper.category == CategoryPapers) papersLabel else paper.category
                    }
                    add(StationeryCategory(key, label))
                }
            }
            add(StationeryCategory(CategoryBasic, basicLabel))
            add(StationeryCategory(CategoryGradient, gradientLabel))
            add(StationeryCategory(CategoryGallery, galleryLabel))
        }
    }
    LaunchedEffect(categories) {
        if (categories.none { it.key == selectedCategory }) selectedCategory = CategoryFeatured
    }

    val onCollapse = LocalEditorPanelCollapse.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
            ) {
                categories.forEach { category ->
                    TextCardOptionPill(
                        label = category.label,
                        selected = selectedCategory == category.key,
                        onClick = { selectedCategory = category.key },
                        onCollapse = onCollapse,
                    )
                }
            }
            EnhancedIconButton(
                onClick = component::refreshStationeryPapers,
                enabled = !component.stationeryRefreshing,
                modifier = Modifier.size(36.dp),
            ) {
                if (component.stationeryRefreshing) {
                    EnhancedLoadingIndicator(
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.LineSync,
                        contentDescription = stringResource(R.string.textcard_refresh_papers),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        when {
            selectedCategory == CategoryFeatured -> FeaturedStationeryRow(component)
            selectedCategory == CategoryBasic -> BasicPaperRow(component)
            selectedCategory == CategoryGradient -> GradientRow(component)
            selectedCategory == CategoryGallery -> GalleryRow(
                component = component,
                onPick = { imagePicker.pickImage() },
            )
            else -> RemoteStationeryRow(
                component = component,
                papers = component.stationeryPapers.filter { paper ->
                    selectedCategory == "remote:${paper.category}"
                },
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            Text(
                text = stringResource(R.string.textcard_opacity),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 52.dp),
            )
            EnhancedSlider(
                value = component.backgroundOpacity,
                onValueChange = component::updateBackgroundOpacity,
                onValueChangeFinished = { component.endContinuousEdit() },
                valueRange = 0f..1f,
                enabled = background !is BackgroundSpec.None,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
            )
            Text(
                text = "${(component.backgroundOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 40.dp),
            )
        }
    }
}

@Composable
private fun FeaturedStationeryRow(component: TextCardComponent) {
    StationeryRow {
        items(
            items = EditorialPresets.all,
            key = { "preset:${it.id}" },
            contentType = { "preset" },
        ) { preset ->
            val selected = component.document.archetype == preset.archetype &&
                component.background == preset.background
            StationeryCell(
                label = stringResource(preset.labelRes),
                selected = selected,
                onClick = { component.applyEditorialPreset(preset) },
            ) {
                PresetMiniCardPreview(preset = preset)
            }
        }
        remoteStationeryItems(component, component.stationeryPapers)
    }
}

@Composable
private fun RemoteStationeryRow(
    component: TextCardComponent,
    papers: List<StationeryPaper>,
) {
    StationeryRow {
        remoteStationeryItems(component, papers)
    }
}

@Composable
private fun BasicPaperRow(component: TextCardComponent) {
    StationeryRow { basicPaperItems(component, includeNone = true) }
}

@Composable
private fun GradientRow(component: TextCardComponent) {
    StationeryRow { gradientItems(component) }
}

@Composable
private fun StationeryRow(content: LazyListScope.() -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun PresetMiniCardPreview(preset: EditorialPreset) {
    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxSize()) {
        when (val bg = preset.background) {
            is BackgroundSpec.Paper -> Canvas(modifier = Modifier.fillMaxSize()) {
                drawPaperTexture(bg.kind, context)
            }
            is BackgroundSpec.Gradient -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .meshGradient(
                        points = bg.toPointPairs(),
                        resolutionX = MESH_RESOLUTION,
                        resolutionY = MESH_RESOLUTION,
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawFilmGrain(context, isDark = bg.isDarkSurface())
                }
            }
            else -> Unit
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCardArchetypeOrnaments(
                archetype = preset.archetype,
                insets = preset.archetype.defaultInsets,
                accentColor = preset.accentColor,
                isDark = preset.isDark,
                textBlocks = emptyList(),
            )
            // 极简排版示意微线，一眼辨识版式重心与墨色气质
            val ink = Color(preset.bodyColor).copy(alpha = 0.62f)
            val titleInk = Color(preset.titleColor).copy(alpha = 0.82f)
            val startX = size.width * (preset.archetype.defaultInsets.left + preset.archetype.bodyLeftExtraInset)
            val endX = size.width * (1f - preset.archetype.defaultInsets.right)
            val contentW = (endX - startX).coerceAtLeast(8f)
            val baseY = if (preset.archetype.opticalVerticalCenter) size.height * 0.42f else size.height * 0.25f
            val isCentered = preset.archetype.defaultAlignment ==
                com.wanbaohe.textcard.domain.model.CardTextAlignment.Center
            fun lineStart(fraction: Float) = if (isCentered) {
                (size.width - contentW * fraction) / 2f
            } else startX
            drawLine(
                color = titleInk,
                start = Offset(lineStart(0.56f), baseY),
                end = Offset(lineStart(0.56f) + contentW * 0.56f, baseY),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            listOf(0.88f, 0.72f, 0.50f).forEachIndexed { idx, frac ->
                val y = baseY + (8 + idx * 5).dp.toPx()
                val x = lineStart(frac)
                drawLine(
                    color = ink,
                    start = Offset(x, y),
                    end = Offset(x + contentW * frac, y),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

private fun LazyListScope.remoteStationeryItems(
    component: TextCardComponent,
    papers: List<StationeryPaper>,
) {
    items(
        items = papers,
        key = { "stationery:${it.documentId}" },
        contentType = { "stationery" },
    ) { paper ->
        val displayTitle = localizedStationeryTitle(paper.title)
        StationeryCell(
            label = displayTitle,
            selected = (component.background as? BackgroundSpec.Stationery)?.paperId ==
                paper.documentId,
            loading = paper.documentId in component.downloadingStationeryIds,
            onClick = { component.selectStationery(paper) },
        ) {
            Picture(
                model = paper.thumbnailUrl,
                contentDescription = displayTitle,
                contentScale = ContentScale.Crop,
                showTransparencyChecker = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun LazyListScope.basicPaperItems(
    component: TextCardComponent,
    includeNone: Boolean,
) {
    if (includeNone) {
        item(key = "none", contentType = "paper") {
            StationeryCell(
                label = stringResource(R.string.textcard_paper_none),
                selected = component.background is BackgroundSpec.None,
                onClick = { component.updateBackground(BackgroundSpec.None) },
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineClose,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    items(
        items = PaperKind.entries,
        key = { "paper:${it.name}" },
        contentType = { "paper" },
    ) { kind ->
        val context = LocalContext.current
        StationeryCell(
            label = stringResource(kind.labelRes),
            selected = component.background == BackgroundSpec.Paper(kind),
            onClick = { component.updateBackground(BackgroundSpec.Paper(kind)) },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) { drawPaperTexture(kind, context) }
        }
    }
}

private fun LazyListScope.gradientItems(
    component: TextCardComponent,
) {
    itemsIndexed(
        items = GradientPresets.all,
        key = { index, _ -> "gradient:$index" },
        contentType = { _, _ -> "gradient" },
    ) { index, preset ->
        val context = LocalContext.current
        val labelRes = GradientPresets.labelResList.getOrNull(index) ?: R.string.textcard_gradient
        StationeryCell(
            label = stringResource(labelRes),
            selected = component.background == preset,
            onClick = { component.updateBackground(preset) },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .meshGradient(
                        points = preset.toPointPairs(),
                        resolutionX = MESH_RESOLUTION,
                        resolutionY = MESH_RESOLUTION,
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawFilmGrain(context, isDark = preset.isDarkSurface())
                }
            }
        }
    }
}

@Composable
private fun GalleryRow(component: TextCardComponent, onPick: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        StationeryCell(
            label = stringResource(R.string.textcard_pick_from_gallery),
            selected = component.background is BackgroundSpec.Image,
            onClick = onPick,
        ) {
            val image = component.background as? BackgroundSpec.Image
            if (image != null) {
                Picture(
                    model = image.uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    showTransparencyChecker = false,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.LineAddCircleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        StationeryCell(
            label = stringResource(R.string.textcard_edit_background_advanced),
            selected = false,
            onClick = component::startBackgroundHandoff,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineMagic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 3:4 竖版真比例信纸缩略图（64×86dp），完整展现纸张纹理、边距与情绪气质，
 * 移除无意义的 1200×1600 工程像素噪音。
 */
@Composable
private fun StationeryCell(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    loading: Boolean = false,
    content: @Composable () -> Unit,
) {
    val cardShape = ThemeCorners(10.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(66.dp),
    ) {
        GlassCard(
            onClick = onClick,
            shape = cardShape,
            style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
            colors = if (selected) {
                tintedGlassCardColors(MaterialTheme.colorScheme.primaryContainer)
            } else null,
            modifier = Modifier
                .width(64.dp)
                .height(84.dp)
                .then(
                    if (selected) {
                        Modifier.border(
                            1.5.dp,
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                            cardShape,
                        )
                    } else Modifier
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cardShape),
                contentAlignment = Alignment.Center,
            ) {
                content()
                if (selected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineCheckCircleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
                if (loading) {
                    EnhancedLoadingIndicator(
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun localizedStationeryTitle(rawTitle: String): String = when (rawTitle.trim().lowercase()) {
    "cream paper" -> stringResource(R.string.textcard_remote_cream_paper)
    "kraft paper" -> stringResource(R.string.textcard_remote_kraft_paper)
    "ruled paper" -> stringResource(R.string.textcard_remote_ruled_paper)
    "grid paper" -> stringResource(R.string.textcard_remote_grid_paper)
    "sakura washi" -> stringResource(R.string.textcard_remote_sakura_washi)
    "sage linen" -> stringResource(R.string.textcard_remote_sage_linen)
    else -> rawTitle
}

private const val CategoryFeatured = "featured"
private const val CategoryBasic = "basic"
private const val CategoryGradient = "gradient"
private const val CategoryGallery = "gallery"
private const val CategoryPapers = "paper"

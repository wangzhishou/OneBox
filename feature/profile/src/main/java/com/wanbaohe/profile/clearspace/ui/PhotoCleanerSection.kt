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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.profile.clearspace.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.domain.utils.humanFileSize
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckBoxBlank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeselect
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoSizeLarge
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScreenshot
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.profile.clearspace.model.DuplicatePhotoGroup
import com.wanbaohe.profile.clearspace.model.GalleryPhotoItem
import com.wanbaohe.profile.clearspace.model.PhotoCategory
import com.wanbaohe.profile.clearspace.model.PhotoScanSummary

internal fun LazyListScope.photoCleanerItems(
    hasPermission: Boolean,
    isScanning: Boolean,
    scanProgress: Float,
    summary: PhotoScanSummary?,
    selectedCategory: PhotoCategory,
    selectedIds: Set<Long>,
    onRequestPermission: () -> Unit,
    onStartScan: () -> Unit,
    onSelectCategory: (PhotoCategory) -> Unit,
    onTogglePhoto: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
) {
    if (!hasPermission) {
        item(key = "photo_perm_gate", contentType = "perm_gate") {
            PhotoPermissionGateCard(onRequestPermission = onRequestPermission)
        }
        return
    }

    if (isScanning) {
        item(key = "photo_scanning", contentType = "scan_progress") {
            PhotoScanProgressCard(progress = scanProgress)
        }
        return
    }

    if (summary == null) {
        item(key = "photo_start_scan", contentType = "perm_gate") {
            PhotoStartScanCard(onStartScan = onStartScan)
        }
        return
    }

    item(key = "photo_categories", contentType = "category_chips") {
        PhotoCategoryBar(
            summary = summary,
            selectedCategory = selectedCategory,
            hasSelection = selectedIds.isNotEmpty(),
            onSelectCategory = onSelectCategory,
            onRescan = onStartScan,
            onSelectAll = onSelectAll,
            onClearSelection = onClearSelection,
        )
    }

    when (selectedCategory) {
        PhotoCategory.DUPLICATES -> {
            if (summary.duplicateGroups.isEmpty()) {
                item(key = "empty_dup", contentType = "empty") {
                    PhotoEmptyCard()
                }
            } else {
                items(
                    items = summary.duplicateGroups,
                    key = { it.groupId },
                    contentType = { "duplicate_group" },
                ) { group ->
                    DuplicatePhotoGroupCard(
                        group = group,
                        selectedIds = selectedIds,
                        onTogglePhoto = onTogglePhoto,
                    )
                }
            }
        }

        PhotoCategory.LARGE_PHOTOS -> {
            if (summary.largePhotos.isEmpty()) {
                item(key = "empty_large", contentType = "empty") {
                    PhotoEmptyCard()
                }
            } else {
                items(
                    items = summary.largePhotos,
                    key = { "large_${it.id}" },
                    contentType = { "photo_row" },
                ) { photo ->
                    PhotoListRowCard(
                        photo = photo,
                        selected = photo.id in selectedIds,
                        onToggle = { onTogglePhoto(photo.id) },
                    )
                }
            }
        }

        PhotoCategory.SCREENSHOTS -> {
            if (summary.screenshots.isEmpty()) {
                item(key = "empty_shot", contentType = "empty") {
                    PhotoEmptyCard()
                }
            } else {
                items(
                    items = summary.screenshots,
                    key = { "shot_${it.id}" },
                    contentType = { "photo_row" },
                ) { photo ->
                    PhotoListRowCard(
                        photo = photo,
                        selected = photo.id in selectedIds,
                        onToggle = { onTogglePhoto(photo.id) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PhotoPermissionGateCard(onRequestPermission: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.clear_space_photo_permission_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Text(
                text = stringResource(R.string.clear_space_photo_permission_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GlassButton(
                onClick = onRequestPermission,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineImageSearch,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.clear_space_photo_action_scan),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun PhotoStartScanCard(onStartScan: () -> Unit) {
    PhotoPermissionGateCard(onRequestPermission = onStartScan)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PhotoScanProgressCard(progress: Float) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.clear_space_photo_scanning),
                    style = MaterialTheme.typography.bodyMediumEmphasized,
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlassLinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
            )
        }
    }
}

@Composable
private fun PhotoCategoryBar(
    summary: PhotoScanSummary,
    selectedCategory: PhotoCategory,
    hasSelection: Boolean,
    onSelectCategory: (PhotoCategory) -> Unit,
    onRescan: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            item(key = "chip_dup") {
                GlassFilterChip(
                    selected = selectedCategory == PhotoCategory.DUPLICATES,
                    onClick = { onSelectCategory(PhotoCategory.DUPLICATES) },
                    glassBorderWidth = 0.dp,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.LineCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            stringResource(
                                R.string.clear_space_photo_cat_duplicates,
                                summary.duplicateGroups.size,
                            )
                        )
                    },
                )
            }
            item(key = "chip_large") {
                GlassFilterChip(
                    selected = selectedCategory == PhotoCategory.LARGE_PHOTOS,
                    onClick = { onSelectCategory(PhotoCategory.LARGE_PHOTOS) },
                    glassBorderWidth = 0.dp,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.LinePhotoSizeLarge,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            stringResource(
                                R.string.clear_space_photo_cat_large,
                                summary.largePhotos.size,
                            )
                        )
                    },
                )
            }
            item(key = "chip_shot") {
                GlassFilterChip(
                    selected = selectedCategory == PhotoCategory.SCREENSHOTS,
                    onClick = { onSelectCategory(PhotoCategory.SCREENSHOTS) },
                    glassBorderWidth = 0.dp,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.LineScreenshot,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            stringResource(
                                R.string.clear_space_photo_cat_screenshots,
                                summary.screenshots.size,
                            )
                        )
                    },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassTonalButton(
                onClick = onSelectAll,
                borderWidth = 0.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDoneAll,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.clear_space_photo_select_all),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            if (hasSelection) {
                GlassTonalButton(
                    onClick = onClearSelection,
                    borderWidth = 0.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineDeselect,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.clear_space_photo_clear_selection),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            GlassTonalButton(
                onClick = onRescan,
                borderWidth = 0.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineRestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.clear_space_photo_action_rescan),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun DuplicatePhotoGroupCard(
    group: DuplicatePhotoGroup,
    selectedIds: Set<Long>,
    onTogglePhoto: (Long) -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(
                    R.string.clear_space_photo_group_header,
                    group.photos.size,
                    humanFileSize(group.reclaimableBytes),
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(
                    items = group.photos,
                    key = { it.id },
                    contentType = { "dup_thumb" },
                ) { photo ->
                    DuplicateThumbTile(
                        photo = photo,
                        isBest = photo.id == group.bestPhotoId,
                        selected = photo.id in selectedIds,
                        onToggle = { onTogglePhoto(photo.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DuplicateThumbTile(
    photo: GalleryPhotoItem,
    isBest: Boolean,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    val context = LocalContext.current
    val request = remember(photo.uri) {
        ImageRequest.Builder(context)
            .data(photo.uri)
            .size(240)
            .build()
    }
    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onToggle),
    ) {
        AsyncImage(
            model = request,
            contentDescription = photo.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (isBest) {
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
                style = GlassStyle.Thick,
                borderWidth = 0.dp,
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = stringResource(R.string.clear_space_photo_best_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        PhotoSelectCheck(
            selected = selected,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
        )
    }
}

@Composable
private fun PhotoListRowCard(
    photo: GalleryPhotoItem,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    val context = LocalContext.current
    val request = remember(photo.uri) {
        ImageRequest.Builder(context)
            .data(photo.uri)
            .size(160)
            .build()
    }
    GlassCard(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        style = if (selected) GlassStyle.Medium else GlassStyle.Regular,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            contentColor = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = request,
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(MaterialTheme.shapes.small),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = photo.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${humanFileSize(photo.sizeBytes)} · ${photo.width}×${photo.height}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            PhotoSelectCheck(
                selected = selected,
                selectedTint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/**
 * 与待办任务行同一套勾选图标：未选 [LineCheckBoxBlank]，选中 [CheckCircle]。
 * 点击由外层卡片处理，这里只负责样子。
 */
@Composable
private fun PhotoSelectCheck(
    selected: Boolean,
    modifier: Modifier = Modifier,
    selectedTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Icon(
        imageVector = if (selected) {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.CheckCircle
        } else {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckBoxBlank
        },
        contentDescription = null,
        tint = if (selected) selectedTint else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.size(20.dp),
    )
}

@Composable
private fun PhotoEmptyCard() {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.clear_space_photo_empty),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun PhotoSelectionActionBar(
    selectedCount: Int,
    selectedBytes: Long,
    showSlimAction: Boolean,
    isSlimming: Boolean,
    slimProgress: Float,
    onTrashClick: () -> Unit,
    onSlimClick: () -> Unit,
) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp),
        style = GlassStyle.Thick,
        borderWidth = 0.dp,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isSlimming) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.clear_space_photo_slimming),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "${(slimProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                GlassLinearProgressIndicator(
                    progress = { slimProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                )
            } else {
                Text(
                    text = stringResource(
                        R.string.clear_space_photo_selected_summary,
                        selectedCount,
                        humanFileSize(selectedBytes),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showSlimAction) {
                    GlassTonalButton(
                        onClick = onSlimClick,
                        enabled = !isSlimming,
                        borderWidth = 0.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isSlimming) {
                            GlassCircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.LineCompress,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.clear_space_photo_action_slim),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                GlassButton(
                    onClick = onTrashClick,
                    enabled = !isSlimming,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineDeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.clear_space_photo_action_trash),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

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

package com.wanbaohe.idphoto.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.Close
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.domain.IdPhotoSize

/**
 * 尺寸管理器（符合项目 Glass 扁平规范，含严格边界校验与 300DPI 自动换算）
 */
@Composable
fun SizeCustomizer(
    sizes: List<IdPhotoSize>,
    onSaveSize: (IdPhotoSize) -> Unit,
    onDeleteSize: (Long) -> Unit,
    onBatchDeleteSizes: (List<Long>) -> Unit,
    onResetPresets: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isEditMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingSize by remember { mutableStateOf<IdPhotoSize?>(null) }
    var showEditSheet by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isEditMode) {
                GlassTonalButton(
                    onClick = {
                        onResetPresets()
                        isEditMode = false
                        selectedIds = emptySet()
                    },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.id_photo_reset_default))
                }

                Spacer(modifier = Modifier.width(8.dp))

                GlassTonalButton(
                    onClick = {
                        onBatchDeleteSizes(selectedIds.toList())
                        isEditMode = false
                        selectedIds = emptySet()
                    },
                    enabled = selectedIds.isNotEmpty(),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.id_photo_delete_count, selectedIds.size))
                }

                Spacer(modifier = Modifier.width(8.dp))

                GlassTonalButton(
                    onClick = {
                        isEditMode = false
                        selectedIds = emptySet()
                    },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Icon(
                        imageVector = CoreIcons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.id_photo_cancel))
                }
            } else {
                GlassTonalButton(
                    onClick = { isEditMode = true },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.id_photo_edit))
                }

                Spacer(modifier = Modifier.width(8.dp))

                GlassTonalButton(
                    onClick = { showAddSheet = true },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineAddCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.id_photo_add))
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = sizes,
                key = { it.id },
                contentType = { "id_photo_manage_size" },
            ) { size ->
                SizeListItem(
                    size = size,
                    isEditMode = isEditMode,
                    isSelected = selectedIds.contains(size.id),
                    onSelect = { selected ->
                        selectedIds = if (selected) selectedIds + size.id else selectedIds - size.id
                    },
                    onEdit = {
                        editingSize = size
                        showEditSheet = true
                    },
                    onDelete = { onDeleteSize(size.id) }
                )
            }
        }
    }

    if (showAddSheet) {
        EnhancedModalBottomSheet(
            visible = showAddSheet,
            onDismiss = { showAddSheet = false },
            title = {
                Text(
                    text = stringResource(R.string.id_photo_add_size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            enableBackHandler = true,
            enableBottomContentWeight = false
        ) {
            SizeEditor(
                size = IdPhotoSize(
                    name = "",
                    widthMm = 25f,
                    heightMm = 35f,
                    widthPx = 295,
                    heightPx = 413,
                    description = ""
                ),
                isNew = true,
                onSave = { newSize ->
                    onSaveSize(newSize)
                    showAddSheet = false
                },
                onCancel = { showAddSheet = false }
            )
        }
    }

    editingSize?.let { size ->
        if (showEditSheet) {
            EnhancedModalBottomSheet(
                visible = showEditSheet,
                onDismiss = {
                    showEditSheet = false
                    editingSize = null
                },
                title = {
                    Text(
                        text = stringResource(R.string.id_photo_edit_size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                enableBackHandler = true,
                enableBottomContentWeight = false
            ) {
                SizeEditor(
                    size = size,
                    isNew = false,
                    onSave = { updatedSize ->
                        onSaveSize(updatedSize)
                        showEditSheet = false
                        editingSize = null
                    },
                    onCancel = {
                        showEditSheet = false
                        editingSize = null
                    }
                )
            }
        }
    }
}

@Composable
private fun SizeListItem(
    size: IdPhotoSize,
    isEditMode: Boolean,
    isSelected: Boolean,
    onSelect: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val shape = MaterialTheme.shapes.medium

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassBackground(
                style = GlassStyle.Regular,
                shape = shape,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            )
            .clickable {
                if (isEditMode) {
                    onSelect(!isSelected)
                } else {
                    onEdit()
                }
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SizePreviewBox(
            aspectRatio = size.aspectRatio,
            isSelected = isSelected
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = size.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${size.formatSize()} / ${size.formatPixels()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (size.description.isNotEmpty()) {
                Text(
                    text = size.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isEditMode) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EnhancedIconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.Delete,
                        contentDescription = stringResource(R.string.id_photo_delete),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (isSelected) {
                    Icon(
                        imageVector = CoreIcons.Outlined.Check,
                        contentDescription = stringResource(R.string.id_photo_selected),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        } else {
            EnhancedIconButton(
                onClick = onEdit,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.Edit,
                    contentDescription = stringResource(R.string.id_photo_edit_size),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SizePreviewBox(
    aspectRatio: Float,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val containerSize = 44.dp
    val maxPreviewSize = 36.dp
    val safeRatio = aspectRatio.coerceIn(0.4f, 2.5f)
    val (previewWidth, previewHeight) = if (safeRatio >= 1f) {
        maxPreviewSize to (maxPreviewSize / safeRatio)
    } else {
        (maxPreviewSize * safeRatio) to maxPreviewSize
    }

    Box(
        modifier = modifier
            .size(containerSize)
            .clip(ShapeDefaults.small)
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = previewWidth, height = previewHeight)
                .clip(ShapeDefaults.extraSmall)
                .background(
                    if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                )
        )
    }
}

/**
 * 尺寸编辑器（含有效范围强校验与 300DPI mm ↔ px 自动联动换算）
 */
@Composable
fun SizeEditor(
    size: IdPhotoSize,
    isNew: Boolean = false,
    onSave: (IdPhotoSize) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember(size.id) { mutableStateOf(size.name) }
    var widthMm by remember(size.id) { mutableStateOf(size.widthMm.toString()) }
    var heightMm by remember(size.id) { mutableStateOf(size.heightMm.toString()) }
    var widthPx by remember(size.id) { mutableStateOf(size.widthPx.toString()) }
    var heightPx by remember(size.id) { mutableStateOf(size.heightPx.toString()) }
    var description by remember(size.id) { mutableStateOf(size.description) }

    val parsedWidthMm = widthMm.toFloatOrNull()
    val parsedHeightMm = heightMm.toFloatOrNull()
    val parsedWidthPx = widthPx.toIntOrNull()
    val parsedHeightPx = heightPx.toIntOrNull()

    val isWidthMmValid = IdPhotoSize.isValidMm(parsedWidthMm)
    val isHeightMmValid = IdPhotoSize.isValidMm(parsedHeightMm)
    val isWidthPxValid = IdPhotoSize.isValidPx(parsedWidthPx)
    val isHeightPxValid = IdPhotoSize.isValidPx(parsedHeightPx)

    val canSave = name.isNotBlank() &&
        isWidthMmValid && isHeightMmValid &&
        isWidthPxValid && isHeightPxValid

    val shape = MaterialTheme.shapes.medium
    val colors = AppTheme.colors.getOutlinedTextFieldColors()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = AppTheme.dimens.spaceNormal)
    ) {
        GlassOutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.id_photo_field_name)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = shape,
            colors = colors
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassOutlinedTextField(
                value = widthMm,
                onValueChange = { input ->
                    widthMm = input
                    input.toFloatOrNull()?.takeIf { IdPhotoSize.isValidMm(it) }?.let { mm ->
                        widthPx = IdPhotoSize.mmToPx(mm).toString()
                    }
                },
                label = { Text(stringResource(R.string.id_photo_field_width_mm)) },
                isError = !isWidthMmValid,
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = shape,
                colors = colors
            )
            GlassOutlinedTextField(
                value = heightMm,
                onValueChange = { input ->
                    heightMm = input
                    input.toFloatOrNull()?.takeIf { IdPhotoSize.isValidMm(it) }?.let { mm ->
                        heightPx = IdPhotoSize.mmToPx(mm).toString()
                    }
                },
                label = { Text(stringResource(R.string.id_photo_field_height_mm)) },
                isError = !isHeightMmValid,
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = shape,
                colors = colors
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassOutlinedTextField(
                value = widthPx,
                onValueChange = { input ->
                    widthPx = input
                    input.toIntOrNull()?.takeIf { IdPhotoSize.isValidPx(it) }?.let { px ->
                        widthMm = IdPhotoSize.pxToMm(px).toString()
                    }
                },
                label = { Text(stringResource(R.string.id_photo_field_width_px)) },
                isError = !isWidthPxValid,
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = shape,
                colors = colors
            )
            GlassOutlinedTextField(
                value = heightPx,
                onValueChange = { input ->
                    heightPx = input
                    input.toIntOrNull()?.takeIf { IdPhotoSize.isValidPx(it) }?.let { px ->
                        heightMm = IdPhotoSize.pxToMm(px).toString()
                    }
                },
                label = { Text(stringResource(R.string.id_photo_field_height_px)) },
                isError = !isHeightPxValid,
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = shape,
                colors = colors
            )
        }

        if (!isWidthMmValid || !isHeightMmValid || !isWidthPxValid || !isHeightPxValid) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.id_photo_size_range_error),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        GlassOutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(stringResource(R.string.id_photo_field_description_optional)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = shape,
            colors = colors
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            GlassTonalButton(
                onClick = onCancel,
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Text(stringResource(R.string.id_photo_cancel))
            }

            Spacer(modifier = Modifier.width(8.dp))

            GlassTonalButton(
                onClick = {
                    val wMm = parsedWidthMm ?: return@GlassTonalButton
                    val hMm = parsedHeightMm ?: return@GlassTonalButton
                    val wPx = parsedWidthPx ?: return@GlassTonalButton
                    val hPx = parsedHeightPx ?: return@GlassTonalButton
                    onSave(
                        size.copy(
                            name = name.trim(),
                            widthMm = wMm,
                            heightMm = hMm,
                            widthPx = wPx,
                            heightPx = hPx,
                            description = description.trim()
                        )
                    )
                },
                enabled = canSave,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(if (isNew) R.string.id_photo_create else R.string.id_photo_save))
            }
        }
    }
}

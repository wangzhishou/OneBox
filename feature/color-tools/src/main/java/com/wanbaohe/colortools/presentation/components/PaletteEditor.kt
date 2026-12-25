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

package com.wanbaohe.colortools.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.colordetector.parser.ColorNameParser
import com.t8rin.imagetoolbox.core.domain.model.ColorPalette
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPasteGo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteForever
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRename
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.colortools.R
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.domain.PaletteAddColorResult
import com.wanbaohe.colortools.domain.PaletteCreateResult
import com.wanbaohe.colortools.domain.PaletteDeleteResult
import com.wanbaohe.colortools.domain.PaletteRenameResult
import com.wanbaohe.colortools.presentation.screenLogic.ColorToolsComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.color_picker.ColorPickerSheet
import com.wanbaohe.core.ui.widget.color_picker.contentColor
import com.wanbaohe.core.ui.widget.color_picker.newPaletteName
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.core.ui.widget.system.SelectorField
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose

/**
 * 「调色板」页：采用自适应 [LazyVerticalGrid]（手机 2 列，平板自动扩展多列），
 * 所有增删改统一经 [ColorToolsComponent] 委托 [com.wanbaohe.colortools.domain.ColorPaletteService]。
 */
@Composable
internal fun PaletteEditor(
    component: ColorToolsComponent,
    selectedColor: Color,
    onColorChange: (Color) -> Unit,
    selectedPaletteId: String?,
    onSelectPalette: (String?) -> Unit,
    onOpenImagePaletteTools: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalSettingsState.current
    val gridState = rememberLazyGridState()
    val palettes = settings.customPalettes

    var nameEditTarget by remember { mutableStateOf<PaletteNameEdit?>(null) }
    var deleteTarget by remember { mutableStateOf<ColorPalette?>(null) }
    var showColorPicker by remember { mutableStateOf(false) }

    val currentPalette = palettes.firstOrNull { it.id == selectedPaletteId }
        ?: palettes.firstOrNull()

    val paletteFullToast = stringResource(CoreR.string.palette_full, ColorPalette.MAX_COLORS)
    val paletteMaxReachedToast = stringResource(CoreR.string.palette_max_reached, ColorPalette.MAX_PALETTES)
    val defaultName = newPaletteName(palettes)

    val gridCells = remember(currentPalette?.colors) {
        val colors = currentPalette?.colors.orEmpty()
        val canAdd = currentPalette != null && colors.size < ColorPalette.MAX_COLORS
        buildList {
            if (canAdd) add(PaletteGridCell.Add)
            colors.forEach { add(PaletteGridCell.Swatch(it)) }
        }
    }

    val firstColor = currentPalette?.colors?.firstOrNull()
    var lastPaletteId by remember { mutableStateOf<String?>(null) }
    var lastFirstColor by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(currentPalette?.id, firstColor) {
        val palette = currentPalette ?: return@LaunchedEffect
        when {
            lastPaletteId != palette.id -> {
                lastPaletteId = palette.id
                lastFirstColor = firstColor
                gridState.animateScrollToItem(0)
            }

            firstColor != lastFirstColor -> {
                lastFirstColor = firstColor
                if (firstColor != null) gridState.animateScrollToItem(2)
            }
        }
    }

    fun addColorToPalette(color: Color) {
        val palette = currentPalette
        if (palette != null) {
            component.addColorToPalette(
                paletteId = palette.id,
                argb = color.toArgb()
            ) { result ->
                when (result) {
                    is PaletteAddColorResult.Success ->
                        AppToastHost.showToast(CoreR.string.palette_added)

                    PaletteAddColorResult.AlreadyExists ->
                        AppToastHost.showToast(CoreR.string.palette_already_exists)

                    PaletteAddColorResult.PaletteFull ->
                        AppToastHost.showToast(paletteFullToast)

                    PaletteAddColorResult.NotFound -> Unit
                }
            }
        }
        onColorChange(color)
        showColorPicker = false
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 120.dp),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (palettes.isEmpty()) {
            item(
                key = "empty",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "empty"
            ) {
                PaletteEmptyContent(
                    onCreate = {
                        nameEditTarget = PaletteNameEdit(
                            palette = null,
                            initialName = defaultName
                        )
                    }
                )
            }
        } else {
            val palette = currentPalette
            if (palette != null) {
                item(
                    key = "selector",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "selector"
                ) {
                    PaletteSelector(
                        selected = palette,
                        palettes = palettes,
                        onSelect = { onSelectPalette(it.id) },
                        onCreate = {
                            nameEditTarget = PaletteNameEdit(
                                palette = null,
                                initialName = defaultName
                            )
                        },
                        onExtractFromImage = onOpenImagePaletteTools
                    )
                }

                item(
                    key = "header",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "header"
                ) {
                    PaletteHeader(
                        palette = palette,
                        onRename = {
                            nameEditTarget = PaletteNameEdit(
                                palette = palette,
                                initialName = palette.name
                            )
                        },
                        onCopyAll = {
                            if (palette.colors.isNotEmpty()) {
                                Clipboard.copy(
                                    text = palette.colors.joinToString(", ") {
                                        ColorSpaceConverter.formatHexWithAlpha(it)
                                    },
                                    message = CoreR.string.palette_copied
                                )
                            }
                        },
                        onDelete = { deleteTarget = palette }
                    )
                }

                items(
                    items = gridCells,
                    key = { it.key },
                    contentType = { it.contentType }
                ) { cell ->
                    when (cell) {
                        PaletteGridCell.Add -> AddColorBlock(
                            onClick = { showColorPicker = true },
                            modifier = Modifier.animateItem()
                        )

                        is PaletteGridCell.Swatch -> PaletteColorBlock(
                            argb = cell.argb,
                            selected = cell.argb == selectedColor.toArgb(),
                            onSelect = { onColorChange(Color(cell.argb)) },
                            onCopy = {
                                Clipboard.copy(
                                    text = ColorSpaceConverter.formatHexWithAlpha(cell.argb),
                                    message = CoreR.string.color_copied
                                )
                            },
                            onRemove = {
                                component.removeColorFromPalette(
                                    paletteId = palette.id,
                                    argb = cell.argb
                                ) {
                                    AppToastHost.showToast(CoreR.string.palette_color_removed)
                                }
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                if (palette.colors.isEmpty()) {
                    item(
                        key = "empty_colors",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "empty_colors"
                    ) {
                        PaletteEmptyColors()
                    }
                }
            }
        }
    }

    ColorPickerSheet(
        visible = showColorPicker,
        onDismiss = { showColorPicker = false },
        color = selectedColor,
        onColorSelected = ::addColorToPalette,
        allowAlpha = true
    )

    nameEditTarget?.let { target ->
        PaletteNameDialog(
            title = stringResource(
                if (target.palette == null) CoreR.string.palette_new else CoreR.string.palette_rename
            ),
            initialName = target.initialName,
            onDismiss = { nameEditTarget = null },
            onConfirm = { name ->
                nameEditTarget = null
                val palette = target.palette
                if (palette == null) {
                    component.createPalette(name = name) { result ->
                        when (result) {
                            is PaletteCreateResult.Success -> {
                                onSelectPalette(result.palette.id)
                                AppToastHost.showToast(CoreR.string.palette_created)
                            }

                            PaletteCreateResult.DuplicateName ->
                                AppToastHost.showToast(R.string.palette_name_exists)

                            PaletteCreateResult.PaletteLimitReached ->
                                AppToastHost.showToast(paletteMaxReachedToast)

                            PaletteCreateResult.InvalidName -> Unit
                        }
                    }
                } else {
                    component.renamePalette(paletteId = palette.id, newName = name) { result ->
                        when (result) {
                            is PaletteRenameResult.Success -> onSelectPalette(result.palette.id)
                            PaletteRenameResult.DuplicateName ->
                                AppToastHost.showToast(R.string.palette_name_exists)
                            PaletteRenameResult.InvalidName,
                            PaletteRenameResult.NotFound -> Unit
                        }
                    }
                }
            }
        )
    }

    deleteTarget?.let { target ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { deleteTarget = null },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.LineDeleteForever,
                    contentDescription = null
                )
            },
            title = { Text(stringResource(CoreR.string.palette_delete)) },
            text = {
                Text(
                    stringResource(
                        CoreR.string.palette_delete_confirm,
                        target.name
                    )
                )
            },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(CoreR.string.delete),
                    onClick = {
                        deleteTarget = null
                        val fallbackId = palettes.firstOrNull { it.id != target.id }?.id
                        onSelectPalette(fallbackId)
                        component.deletePalette(target.id) { result ->
                            if (result is PaletteDeleteResult.Success) {
                                // 已在 Service 层同步更新 selectedPaletteId 与 ActivityLog
                            }
                        }
                    }
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(CoreR.string.cancel),
                    onClick = { deleteTarget = null }
                )
            }
        )
    }
}

private sealed interface PaletteGridCell {
    val key: String
    val contentType: String

    data object Add : PaletteGridCell {
        override val key: String = "add"
        override val contentType: String = "add_cell"
    }

    data class Swatch(val argb: Int) : PaletteGridCell {
        override val key: String = "swatch_$argb"
        override val contentType: String = "swatch_cell"
    }
}

private data class PaletteNameEdit(
    val palette: ColorPalette?,
    val initialName: String
)

@Composable
private fun PaletteSelector(
    selected: ColorPalette,
    palettes: List<ColorPalette>,
    onSelect: (ColorPalette) -> Unit,
    onCreate: () -> Unit,
    onExtractFromImage: () -> Unit
) {
    SelectorField(
        label = stringResource(CoreR.string.my_palettes),
        selected = selected,
        options = palettes,
        optionLabel = { it.name },
        onSelect = onSelect,
        menuFooter = { dismiss ->
            MenuActionRow(
                icon = Icons.Rounded.Add,
                text = stringResource(CoreR.string.palette_new),
                enabled = palettes.size < ColorPalette.MAX_PALETTES,
                onClick = {
                    dismiss()
                    onCreate()
                }
            )
            MenuActionRow(
                icon = Icons.Outlined.LineImage,
                text = stringResource(R.string.color_tools_extract_from_image),
                enabled = true,
                onClick = {
                    dismiss()
                    onExtractFromImage()
                }
            )
        }
    )
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null
            )
        },
        enabled = enabled,
        onClick = onClick
    )
}

@Composable
private fun PaletteHeader(
    palette: ColorPalette,
    onRename: () -> Unit,
    onCopyAll: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = palette.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(
                    CoreR.plurals.color_count,
                    palette.colors.size,
                    palette.colors.size
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        EnhancedIconButton(
            onClick = onCopyAll,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ) {
            Icon(
                imageVector = Icons.Outlined.LineContentPasteGo,
                contentDescription = stringResource(CoreR.string.palette_copy_all)
            )
        }
        EnhancedIconButton(
            onClick = onRename,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ) {
            Icon(
                imageVector = Icons.Outlined.LineRename,
                contentDescription = stringResource(CoreR.string.rename)
            )
        }
        EnhancedIconButton(
            onClick = onDelete,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.error
        ) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = stringResource(CoreR.string.palette_delete)
            )
        }
    }
}

@Composable
private fun AddColorBlock(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = MaterialTheme.shapes.large
    Column(
        modifier = modifier
            .heightIn(min = 96.dp)
            .clip(shape)
            .glassRegular(shape = shape)
            .hapticsClickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(CoreR.string.add_color),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PaletteColorBlock(
    argb: Int,
    selected: Boolean,
    onSelect: () -> Unit,
    onCopy: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = Color(argb)
    val colorName = remember(color) {
        if (color.alpha == 0f) null else ColorNameParser.parseColorName(color)
    }
    val badgeBg = color.copy(alpha = 1f)
    val badgeContent = color.contentColor()

    val shape = MaterialTheme.shapes.large
    val needsChecker = color.alpha < 1f
    val labelContentColor = if (needsChecker) {
        MaterialTheme.colorScheme.onSurface
    } else {
        badgeContent
    }
    val hexText = remember(argb) { ColorSpaceConverter.formatHexWithAlpha(argb) }
    val nameText = colorName ?: stringResource(CoreR.string.color_transparent)

    Box(
        modifier = modifier
            .heightIn(min = 108.dp)
            .clip(shape)
            .then(if (needsChecker) Modifier.transparencyChecker() else Modifier)
            .background(color)
            .hapticsClickable(onClick = onSelect)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = nameText,
                style = MaterialTheme.typography.labelSmall,
                color = labelContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = hexText,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = labelContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .size(22.dp),
                tint = labelContentColor
            )
        }
        // 左上角移除按钮
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(badgeBg)
                .hapticsClickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LineClose,
                contentDescription = stringResource(CoreR.string.palette_remove_color),
                modifier = Modifier.size(16.dp),
                tint = badgeContent
            )
        }
        // 右上角独立复制按钮：点色块=选中，点复制图标=复制色值，语义完全分离
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(badgeBg)
                .hapticsClickable(onClick = onCopy),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = stringResource(CoreR.string.copy),
                modifier = Modifier.size(14.dp),
                tint = badgeContent
            )
        }
    }
}

@Composable
private fun PaletteEmptyContent(
    onCreate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LinePaletteTools,
                contentDescription = null,
                modifier = Modifier.size(34.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(CoreR.string.palette_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(CoreR.string.palette_empty_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        OnePrimaryButton(
            text = stringResource(CoreR.string.palette_new),
            onClick = onCreate,
            modifier = Modifier.heightIn(min = 48.dp),
            leadingIcon = Icons.Rounded.Add
        )
    }
}

@Composable
private fun PaletteEmptyColors() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(CoreR.string.palette_no_colors),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(CoreR.string.palette_no_colors_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PaletteNameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val trimmed = name.trim()

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.LinePaletteTools,
                contentDescription = null
            )
        },
        title = { Text(title) },
        text = {
            OneBoxOutlinedTextField(
                value = name,
                onValueChange = {
                    if (it.length <= ColorPalette.MAX_NAME_LENGTH) name = it
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(CoreR.string.palette_name)) },
                singleLine = true
            )
        },
        confirmButton = {
            OnePrimaryButton(
                text = stringResource(CoreR.string.ok),
                onClick = { onConfirm(trimmed) },
                enabled = trimmed.isNotEmpty()
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(CoreR.string.cancel),
                onClick = onDismiss
            )
        }
    )
}

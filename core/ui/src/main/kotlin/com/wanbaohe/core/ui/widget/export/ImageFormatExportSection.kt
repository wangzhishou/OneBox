/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.ui.widget.export

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCompressionControl
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.isSmallRangeCompression
import com.t8rin.imagetoolbox.core.domain.image.export.withFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormatGroup
import com.t8rin.imagetoolbox.core.domain.image.model.TiffCompressionScheme
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.FileReplace
import com.t8rin.imagetoolbox.core.settings.domain.model.FilenameBehavior
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.enhanced.enhancedFlingBehavior
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.modifier.Disableable
import kotlin.math.roundToInt

/**
 * 单次导出目录选择状态，封装 OpenDocumentTree 启动器与可读路径格式化，
 * 避免各功能页重复编写相同的保存位置胶水代码。
 */
@Stable
class ExportSaveLocationState(
    val uri: String?,
    val displayName: String?,
    val choose: () -> Unit,
)

@Composable
fun rememberExportSaveLocationState(): ExportSaveLocationState {
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }
    val displayName = remember(saveLocationUri) {
        saveLocationUri?.let { uriString ->
            runCatching { Uri.decode(Uri.parse(uriString).lastPathSegment.orEmpty()) }
                .getOrDefault("")
                .substringAfterLast(':')
                .trim('/')
                .takeIf { it.isNotBlank() }
        }
    }
    return remember(saveLocationUri, displayName) {
        ExportSaveLocationState(
            uri = saveLocationUri,
            displayName = displayName,
            choose = { launcher.launch(null) },
        )
    }
}

/**
 * 统一的图片格式与质量配置卡片：
 * - 供 [ImageExportSheet] 导出弹窗与格式转换 / Base64 等页内实时场景共同复用；
 * - 可用格式族 <= 3 时等宽排布，> 3 时支持横向滑动直接选择全部格式，无需二级折叠跳转；
 * - 当所选格式族含多个子编码/压缩类型（如 PNG Lossless / Lossy、JPG / MozJPEG / Jpegli）时按需展开；
 * - 选中 PNG Lossy 或 TIFF/TIF 时按需展开对应的最大颜色数或压缩算法子参数。
 */
@Composable
fun ImageFormatExportSection(
    config: ImageExportConfig,
    formats: List<ImageFormat>,
    onConfigChange: (ImageExportConfig) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = stringResource(R.string.image_export_format),
    respectOverwriteLock: Boolean = false,
    rememberedPercentageQuality: Int? = null,
) {
    val settingsState = LocalSettingsState.current
    val availableFormats = remember(formats) {
        if (formats.isEmpty()) listOf(ImageFormat.Jpg, ImageFormat.Png.Lossless, ImageFormat.Webp.Lossy)
        else formats
    }
    val formatGroups = remember(availableFormats) {
        ImageFormatGroup.entries.mapNotNull { group ->
            val groupFormats = group.formats.filter { it in availableFormats }
            if (groupFormats.isEmpty()) null else group to groupFormats
        }
    }
    val activeGroupPair = remember(config.format, formatGroups) {
        formatGroups.firstOrNull { (_, list) -> config.format in list } ?: formatGroups.firstOrNull()
    }

    var localLastPercentageQuality by rememberSaveable {
        mutableIntStateOf(
            if (!config.format.isSmallRangeCompression() && config.format.canChangeCompressionValue) {
                config.quality.coerceIn(0..100)
            } else {
                rememberedPercentageQuality ?: 90
            }
        )
    }

    LaunchedEffect(config.format, config.quality) {
        if (!config.format.isSmallRangeCompression() && config.format.canChangeCompressionValue) {
            localLastPercentageQuality = config.quality.coerceIn(0..100)
        }
    }

    val lastPercentageQuality = rememberedPercentageQuality ?: localLastPercentageQuality

    LaunchedEffect(config.format, availableFormats) {
        if (config.format !in availableFormats && availableFormats.isNotEmpty()) {
            val fallback = if (ImageFormat.Png.Lossless in availableFormats) {
                ImageFormat.Png.Lossless
            } else {
                availableFormats.first()
            }
            onConfigChange(config.withFormat(fallback, lastPercentageQuality))
        }
    }

    val formatLocked = respectOverwriteLock &&
        settingsState.filenameBehavior is FilenameBehavior.Overwrite

    ImageExportSection(
        title = title,
        modifier = modifier,
    ) {
        Disableable(
            enabled = !formatLocked,
            onDisabledClick = {
                AppToastHost.showToast(
                    message = getString(R.string.cannot_change_image_format),
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.FileReplace,
                )
            },
        ) {
            Column {
                FormatGroupRow(
                    formatGroups = formatGroups,
                    selectedGroup = activeGroupPair?.first,
                    onSelectGroup = { group, groupFormats ->
                        if (config.format !in groupFormats) {
                            onConfigChange(
                                config.withFormat(
                                    newFormat = group.preferredFormat(groupFormats),
                                    fallbackPercentageQuality = lastPercentageQuality,
                                )
                            )
                        }
                    },
                )

                val subFormats = activeGroupPair?.second.orEmpty()
                AnimatedVisibility(
                    visible = subFormats.size > 1,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        Text(
                            text = stringResource(R.string.compression_type),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        val subListState = rememberLazyListState()
                        LazyRow(
                            state = subListState,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            flingBehavior = enhancedFlingBehavior(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .fadingEdges(subListState),
                        ) {
                            items(
                                items = subFormats,
                                key = { it.title },
                                contentType = { "format_variant" },
                            ) { variant ->
                                EnhancedChip(
                                    selected = config.format == variant,
                                    onClick = {
                                        if (config.format != variant) {
                                            onConfigChange(
                                                config.withFormat(
                                                    newFormat = variant,
                                                    fallbackPercentageQuality = lastPercentageQuality,
                                                )
                                            )
                                        }
                                    },
                                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    label = { Text(variant.title) },
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        FormatQualityAndSubParams(
            config = config,
            onConfigChange = onConfigChange,
        )
    }
}

@Composable
private fun FormatGroupRow(
    formatGroups: List<Pair<ImageFormatGroup, List<ImageFormat>>>,
    selectedGroup: ImageFormatGroup?,
    onSelectGroup: (ImageFormatGroup, List<ImageFormat>) -> Unit,
) {
    if (formatGroups.size <= 3) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            formatGroups.forEach { (group, groupFormats) ->
                FormatGroupCard(
                    group = group,
                    selected = selectedGroup == group,
                    onClick = { onSelectGroup(group, groupFormats) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        val listState = rememberLazyListState()
        val selectedIndex = remember(formatGroups, selectedGroup) {
            formatGroups.indexOfFirst { it.first == selectedGroup }
        }
        LaunchedEffect(selectedIndex) {
            if (selectedIndex > 2) {
                listState.animateScrollToItem(index = (selectedIndex - 1).coerceAtLeast(0))
            }
        }
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            flingBehavior = enhancedFlingBehavior(),
            modifier = Modifier
                .fillMaxWidth()
                .fadingEdges(listState),
        ) {
            items(
                items = formatGroups,
                key = { it.first.title },
                contentType = { "format_group" },
            ) { (group, groupFormats) ->
                FormatGroupCard(
                    group = group,
                    selected = selectedGroup == group,
                    onClick = { onSelectGroup(group, groupFormats) },
                    modifier = Modifier.width(102.dp),
                )
            }
        }
    }
}

@Composable
private fun FormatGroupCard(
    group: ImageFormatGroup,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .heightIn(min = 68.dp)
            .glassBackground(
                style = if (selected) GlassStyle.Medium else GlassStyle.Regular,
                shape = ShapeDefaults.large,
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
            )
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = group.displayTitle(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = group.subtitleText(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FormatQualityAndSubParams(
    config: ImageExportConfig,
    onConfigChange: (ImageExportConfig) -> Unit,
) {
    if (config.compressionControl == ImageExportCompressionControl.TargetFileSize) {
        Text(
            text = stringResource(R.string.image_export_target_size_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val isTiff = config.format is ImageFormat.Tiff || config.format is ImageFormat.Tif
    if (isTiff) {
        TiffCompressionControl(
            selectedScheme = config.tiffCompressionScheme,
            onSchemeSelected = { schemeOrdinal ->
                onConfigChange(
                    config.copy(
                        quality = schemeOrdinal,
                        tiffCompressionScheme = schemeOrdinal,
                    )
                )
            },
        )
        return
    }

    val compression = config.format.compressionTypes.firstOrNull()
    if (!config.format.canChangeCompressionValue || compression == null) {
        Text(
            text = stringResource(R.string.image_export_lossless),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val range = compression.compressionRange
    val isQuality = compression is ImageFormat.CompressionType.Quality
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(if (isQuality) R.string.image_export_quality else R.string.effort),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (isQuality) "${config.quality}%" else config.quality.toString(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
    EnhancedSlider(
        value = config.quality.coerceIn(range).toFloat(),
        onValueChange = {
            onConfigChange(config.copy(quality = it.roundToInt().coerceIn(range)))
        },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = if (isQuality) {
            stringResource(R.string.image_export_quality_hint)
        } else {
            stringResource(R.string.effort_sub, range.first, range.last)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    AnimatedVisibility(
        visible = config.format is ImageFormat.Png.Lossy,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Column(modifier = Modifier.padding(top = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.max_colors_count),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = config.pngLossyMaxColors.coerceIn(2..1024).toString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            EnhancedSlider(
                value = config.pngLossyMaxColors.coerceIn(2..1024).toFloat(),
                onValueChange = {
                    onConfigChange(
                        config.copy(pngLossyMaxColors = it.roundToInt().coerceIn(2..1024))
                    )
                },
                valueRange = 2f..1024f,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TiffCompressionControl(
    selectedScheme: Int,
    onSchemeSelected: (Int) -> Unit,
) {
    val schemes = remember { TiffCompressionScheme.safeEntries }
    val listState = rememberLazyListState()
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.tiff_compression_scheme),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            flingBehavior = enhancedFlingBehavior(),
            modifier = Modifier
                .fillMaxWidth()
                .fadingEdges(listState),
        ) {
            items(
                items = schemes,
                key = { it.ordinal },
                contentType = { "tiff_scheme" },
            ) { scheme ->
                EnhancedChip(
                    selected = selectedScheme == scheme.ordinal,
                    onClick = { onSchemeSelected(scheme.ordinal) },
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    label = { Text(scheme.displayTitle()) },
                )
            }
        }
    }
}

private fun ImageFormatGroup.preferredFormat(available: List<ImageFormat>): ImageFormat = when (this) {
    ImageFormatGroup.Jpg -> available.firstOrNull { it == ImageFormat.Jpg } ?: available.first()
    ImageFormatGroup.Png -> available.firstOrNull { it == ImageFormat.Png.Lossless } ?: available.first()
    ImageFormatGroup.Webp -> available.firstOrNull { it == ImageFormat.Webp.Lossy } ?: available.first()
    else -> available.first()
}

internal fun ImageFormatGroup.displayTitle(): String = when (this) {
    ImageFormatGroup.Jpeg2000 -> "JPEG 2000"
    else -> title
}

@Composable
private fun ImageFormatGroup.subtitleText(): String = when (this) {
    ImageFormatGroup.Jpg -> stringResource(R.string.image_export_jpg_sub)
    ImageFormatGroup.Png -> stringResource(R.string.image_export_png_sub)
    ImageFormatGroup.Webp -> stringResource(R.string.image_export_webp_sub)
    ImageFormatGroup.Bmp -> ".bmp"
    ImageFormatGroup.Jpeg2000 -> ".jp2 · .j2k"
    ImageFormatGroup.Tiff -> ".tif · .tiff"
    ImageFormatGroup.Qoi -> ".qoi"
    ImageFormatGroup.Ico -> ".ico"
    ImageFormatGroup.Gif -> ".gif"
    is ImageFormatGroup.Custom -> formats.firstOrNull()?.extension?.let { ".$it" }.orEmpty()
}

private fun TiffCompressionScheme.displayTitle(): String = when (this) {
    TiffCompressionScheme.CCITTRLE -> "RLE"
    TiffCompressionScheme.CCITTFAX3 -> "FAX 3"
    TiffCompressionScheme.CCITTFAX4 -> "FAX 4"
    TiffCompressionScheme.ADOBE_DEFLATE -> "ADOBE DEFLATE"
    else -> name
}

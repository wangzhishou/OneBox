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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.domain.IdPhotoSize

/**
 * 证件照尺寸选择器：
 * - 左侧固定管理/新增入口，右侧横向滚动自适应宽度的规格卡片；
 * - 每张卡片按文字实际宽度展开，任何语言都不截断标题、物理尺寸（mm）与像素（px）；
 * - 选中态在卡片右侧提供轻巧的编辑按钮，不遮挡文字与比例图示。
 */
@Composable
fun SizeSelector(
    sizes: List<IdPhotoSize>,
    selectedSize: IdPhotoSize,
    onSizeSelected: (IdPhotoSize) -> Unit,
    onSizeCustomize: () -> Unit,
    onEditSize: (IdPhotoSize) -> Unit = {},
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AddSizeItem(
            onClick = onSizeCustomize,
            modifier = Modifier.padding(start = 2.dp, end = 8.dp),
        )

        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(
                items = sizes,
                key = { it.id },
                contentType = { "id_photo_size_preset" },
            ) { size ->
                SizePresetItem(
                    size = size,
                    isSelected = size.id == selectedSize.id,
                    onClick = { onSizeSelected(size) },
                    onEdit = { onEditSize(size) },
                )
            }
        }
    }
}

@Composable
private fun AddSizeItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 60.dp)
            .clip(ShapeDefaults.default)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = CoreIcons.Outlined.LineAddCircleOutline,
            contentDescription = stringResource(R.string.id_photo_manage_size),
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SizePresetItem(
    size: IdPhotoSize,
    isSelected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val titleColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .defaultMinSize(minWidth = 112.dp, minHeight = 60.dp)
            .clip(ShapeDefaults.default)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        SizeRatioGlyph(
            aspectRatio = size.aspectRatio,
            isSelected = isSelected,
        )

        Spacer(modifier = Modifier.width(8.dp))

        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = size.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                color = titleColor,
            )
            Text(
                text = "${size.formatSize()} · ${size.widthPx}×${size.heightPx}",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                color = subtitleColor,
            )
        }

        if (isSelected) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(ShapeDefaults.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.Edit,
                    contentDescription = stringResource(R.string.id_photo_edit_size),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/**
 * 清晰的比例轮廓图示，便于一眼区分竖版/方版规格
 */
@Composable
private fun SizeRatioGlyph(
    aspectRatio: Float,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    val maxSide = 22.dp
    val safeRatio = aspectRatio.coerceIn(0.45f, 2.2f)
    val (w, h) = if (safeRatio >= 1f) {
        maxSide to (maxSide / safeRatio)
    } else {
        (maxSide * safeRatio) to maxSide
    }

    Box(
        modifier = modifier.size(26.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = w, height = h)
                .clip(ShapeDefaults.extraSmall)
                .background(
                    if (isSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = ShapeDefaults.extraSmall,
                )
        )
    }
}

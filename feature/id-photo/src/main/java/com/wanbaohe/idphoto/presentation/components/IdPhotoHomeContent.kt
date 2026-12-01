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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineIdPhoto
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.domain.IdPhotoSize
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 证件照任务型入口首页（对齐参考原型与手机/Pad 响应式多列排版）：
 * - 顶部快速导入卡片：相册选图 / 拍照制作 / 剪贴板粘贴；
 * - 下方按屏宽自适应等宽多列卡片（手机 2 列、宽屏 Pad 3 列，满宽无右侧空洞）；
 * - 卡片采用「顶部虚线比例框 + 标题/说明，中部分割线，底部左侧毫米 + 右侧像素」原型排版，
 *   选中态整体切至 `primaryContainer` / `onPrimaryContainer` 高亮配色。
 */
@Composable
fun IdPhotoHomeContent(
    sizes: List<IdPhotoSize>,
    selectedSize: IdPhotoSize,
    onPickGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onPasteClipboard: () -> Unit,
    onSelectSizeAndPick: (IdPhotoSize) -> Unit,
    onManageSizes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        GlassCard(
            onClick = onPickGallery,
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineIdPhoto,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.id_photo_select_image_hint),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    HomeImportActionTile(
                        icon = CoreIcons.Outlined.LineImage,
                        label = stringResource(R.string.id_photo_home_pick_gallery),
                        onClick = onPickGallery,
                        modifier = Modifier.weight(1f),
                    )
                    HomeImportActionTile(
                        icon = CoreIcons.Outlined.LineCameraAlt,
                        label = stringResource(R.string.id_photo_home_take_photo),
                        onClick = onTakePhoto,
                        modifier = Modifier.weight(1f),
                    )
                    HomeImportActionTile(
                        icon = CoreIcons.Outlined.LineContentPaste,
                        label = stringResource(R.string.id_photo_home_paste),
                        onClick = onPasteClipboard,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.id_photo_home_quick_sizes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            GlassTextButton(onClick = onManageSizes) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineAddCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.id_photo_manage_size),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = when {
                maxWidth >= 760.dp -> 3
                maxWidth >= 320.dp -> 2
                else -> 1
            }
            val rows = sizes.chunked(columns)
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                rows.forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rowItems.forEach { size ->
                            HomeSizePresetCard(
                                size = size,
                                isSelected = size.id == selectedSize.id,
                                onClick = { onSelectSizeAndPick(size) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun HomeImportActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .glassBackground(
                style = GlassStyle.Medium,
                shape = ShapeDefaults.default,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun HomeSizePresetCard(
    size: IdPhotoSize,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
    val secondaryColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val dividerColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Column(
        modifier = modifier
            .glassBackground(
                style = if (isSelected) GlassStyle.Medium else GlassStyle.Regular,
                shape = ShapeDefaults.large,
                color = containerColor,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            DashedRatioBox(
                size = size,
                isSelected = isSelected,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = size.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (size.description.isNotBlank()) {
                    Text(
                        text = size.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = size.formatSize(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = size.formatPixels(),
                style = MaterialTheme.typography.labelMedium,
                color = secondaryColor,
            )
        }
    }
}

/**
 * 原型风格虚线比例框：按真实宽高比绘制圆角虚线框，居中标注简洁比例（如 1:1、3:4、3.5:4.5）。
 */
@Composable
private fun DashedRatioBox(
    size: IdPhotoSize,
    isSelected: Boolean,
) {
    val maxSide = 40.dp
    val safeRatio = size.aspectRatio.coerceIn(0.55f, 1.8f)
    val (boxW, boxH) = if (safeRatio >= 1f) {
        maxSide to (maxSide / safeRatio)
    } else {
        (maxSide * safeRatio) to maxSide
    }

    val strokeColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.outline
    }
    val textColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier.size(maxSide),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(width = boxW, height = boxH),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 1.5.dp.toPx()
                val dashPx = 4.dp.toPx()
                val gapPx = 3.dp.toPx()
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                    size = Size(this.size.width - strokePx, this.size.height - strokePx),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(
                        width = strokePx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, gapPx), 0f),
                    ),
                )
            }
            Text(
                text = formatRatioBadge(size),
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

private fun formatRatioBadge(size: IdPhotoSize): String {
    val w = size.widthMm
    val h = size.heightMm
    if (w <= 0f || h <= 0f) return ""
    if (abs(w - h) < 0.5f) return "1:1"
    val wCm = w / 10f
    val hCm = h / 10f
    fun clean(v: Float): String {
        val rounded = (v * 10f).roundToInt() / 10f
        return if (rounded == rounded.toInt().toFloat()) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }
    val wInt = w.roundToInt()
    val hInt = h.roundToInt()
    val g = gcd(wInt, hInt)
    val rw = wInt / g
    val rh = hInt / g
    return if (rw <= 9 && rh <= 9) {
        "$rw:$rh"
    } else {
        "${clean(wCm)}:${clean(hCm)}"
    }
}

private fun gcd(a: Int, b: Int): Int {
    var x = abs(a)
    var y = abs(b)
    while (y != 0) {
        val t = x % y
        x = y
        y = t
    }
    return x.coerceAtLeast(1)
}

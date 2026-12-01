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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.domain.IdPhotoBackground

/**
 * 背景选择面板：
 * - 首位内置「本地抠图」快捷入口（复用项目端侧 ONNX/OpenCV 免费离线抠图模型）；
 * - 后续为 原图 / 透明（棋盘格） / 白色 / 蓝色 / 红色 / 线性渐变蓝。
 */
@Composable
fun BackgroundPanel(
    currentBackground: IdPhotoBackground,
    onBackgroundSelected: (IdPhotoBackground) -> Unit,
    onLocalCutout: () -> Unit,
    isProcessing: Boolean = false,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(
            key = "id_photo_local_cutout",
            contentType = "id_photo_bg_action",
        ) {
            LocalCutoutActionItem(
                enabled = !isProcessing,
                onClick = onLocalCutout,
            )
        }
        items(
            items = IdPhotoBackground.PRESETS,
            key = { it.nameRes },
            contentType = { "id_photo_bg_preset" },
        ) { background ->
            BackgroundColorItem(
                background = background,
                isSelected = background == currentBackground,
                onClick = { onBackgroundSelected(background) }
            )
        }
    }
}

@Composable
private fun LocalCutoutActionItem(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(ShapeDefaults.default)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineAutoFix,
                contentDescription = stringResource(R.string.id_photo_local_cutout),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.id_photo_local_cutout),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun BackgroundColorItem(
    background: IdPhotoBackground,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val labelColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(ShapeDefaults.default)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        val swatchModifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .then(
                when {
                    background.isOriginal || background.isTransparent ->
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                    background.isGradient -> {
                        val endColor = background.getGradientEndColor() ?: background.getColor()
                        Modifier.background(
                            Brush.verticalGradient(listOf(background.getColor(), endColor)),
                            CircleShape,
                        )
                    }
                    else -> Modifier.background(background.getColor(), CircleShape)
                }
            )

        Box(
            modifier = swatchModifier,
            contentAlignment = Alignment.Center,
        ) {
            when {
                background.isOriginal -> {
                    val slashColor = MaterialTheme.colorScheme.onSurfaceVariant
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLine(
                            color = slashColor,
                            start = Offset(size.width * 0.22f, size.height * 0.78f),
                            end = Offset(size.width * 0.78f, size.height * 0.22f),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }
                background.isTransparent -> {
                    val darkCell = MaterialTheme.colorScheme.surfaceContainerHighest
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell = size.width / 6f
                        for (row in 0 until 6) {
                            for (col in 0 until 6) {
                                if ((row + col) % 2 == 0) {
                                    drawRect(
                                        color = darkCell,
                                        topLeft = Offset(col * cell, row * cell),
                                        size = Size(cell, cell),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (isSelected) {
                Icon(
                    imageVector = CoreIcons.Outlined.Check,
                    contentDescription = stringResource(R.string.id_photo_selected),
                    tint = when {
                        background.isOriginal || background.isTransparent -> MaterialTheme.colorScheme.onSurface
                        background.color == 0xFFFFFFFF -> Color.Black
                        else -> Color.White
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(background.nameRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = labelColor,
        )
    }
}

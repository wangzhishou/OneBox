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

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.utils.humanFileSize
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.domain.IdPhotoExportConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val ESTIMATE_DEBOUNCE_MS = 250L
private const val ESTIMATE_MAX_EDGE = 512

/**
 * 证件照导出配置面板：
 * - 分辨率提示 + 格式 + 质量（PNG 无损格式自动隐藏无效的质量滑块）+ 打印尺寸说明；
 * - 体积估算增加 250ms 防抖并在 512px 缩略图上采样编码，拖动滑块零卡顿。
 */
@Composable
fun IdPhotoExportConfigPanel(
    config: IdPhotoExportConfig,
    onConfigChanged: (IdPhotoExportConfig) -> Unit,
    resolutionTip: String = "",
    isResolutionSufficient: Boolean? = null,
    modifier: Modifier = Modifier
) {
    val supportsQuality = config.format !is ImageFormat.Png

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        if (resolutionTip.isNotEmpty()) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = if (isResolutionSufficient == true) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
            ) {
                Text(
                    text = resolutionTip,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    color = if (isResolutionSufficient == true) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Text(
            text = stringResource(R.string.id_photo_export_format),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(8.dp))

        FormatSelector(
            selectedFormat = config.format,
            onFormatSelected = { onConfigChanged(config.copy(format = it)) }
        )

        if (supportsQuality) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.id_photo_quality),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    GlassCustomSlider(
                        value = config.quality.toFloat(),
                        onValueChange = { onConfigChanged(config.copy(quality = it.toInt())) },
                        valueRange = 50f..100f,
                        steps = 9,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${config.quality}%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    text = stringResource(R.string.id_photo_quality_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.id_photo_print_info),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.id_photo_print_info_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Spacer(modifier = Modifier.height(AppTheme.dimens.paddingSmall))
}

@Composable
private fun FormatSelector(
    selectedFormat: ImageFormat,
    onFormatSelected: (ImageFormat) -> Unit
) {
    val formats = remember {
        listOf(
            "JPG" to ImageFormat.Jpg,
            "PNG" to ImageFormat.Png.Lossy,
            "WebP" to ImageFormat.Webp.Lossy
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        formats.forEach { (name, format) ->
            val isSelected = selectedFormat::class == format::class
            FormatChip(
                text = name,
                isSelected = isSelected,
                onClick = { onFormatSelected(format) }
            )
        }
    }
}

@Composable
private fun FormatChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    GlassTonalButton(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(text = text)
    }
}

/**
 * 导出信息行：导出尺寸 / 源图尺寸 / 预估导出大小（带 250ms 防抖与缩略图采样估算）。
 */
@Composable
fun IdPhotoExportInfoRow(
    targetWidth: Int,
    targetHeight: Int,
    sourceSize: Pair<Int, Int>?,
    estimateBitmap: Bitmap?,
    format: ImageFormat,
    quality: Int,
    modifier: Modifier = Modifier
) {
    val unavailable = stringResource(R.string.id_photo_export_size_unavailable)
    val dimensionsText = stringResource(R.string.id_photo_export_dimensions, targetWidth, targetHeight)
    val sourceSizeText = sourceSize?.let {
        stringResource(R.string.id_photo_export_dimensions, it.first, it.second)
    } ?: unavailable

    val estimatedBytes by produceState<Long?>(
        initialValue = null,
        estimateBitmap, format, quality, targetWidth, targetHeight
    ) {
        val bitmap = estimateBitmap
        if (bitmap == null) {
            value = null
            return@produceState
        }
        delay(ESTIMATE_DEBOUNCE_MS)
        value = withContext(Dispatchers.Default) {
            estimateEncodedSize(bitmap, format, quality, targetWidth, targetHeight)
        }
    }
    val estimatedText = estimatedBytes?.let {
        stringResource(R.string.id_photo_export_size_approx, humanFileSize(it))
    } ?: unavailable

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .glassBackground(
                style = GlassStyle.Regular,
                shape = ShapeDefaults.large,
                color = MaterialTheme.colorScheme.surfaceContainer
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        ExportInfoItem(
            label = stringResource(R.string.id_photo_export_target_size),
            value = dimensionsText,
            modifier = Modifier.weight(1f)
        )
        ExportInfoItem(
            label = stringResource(R.string.id_photo_export_source_size),
            value = sourceSizeText,
            modifier = Modifier.weight(1f)
        )
        ExportInfoItem(
            label = stringResource(R.string.id_photo_export_estimated_size),
            value = estimatedText,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ExportInfoItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1
        )
    }
}

/** 在限边缩略图上编码求 bytesPerPixel 后外推到目标分辨率，避免全图同步压缩卡顿 */
private fun estimateEncodedSize(
    bitmap: Bitmap,
    format: ImageFormat,
    quality: Int,
    targetWidth: Int,
    targetHeight: Int
): Long? = runCatching {
    val maxDim = max(bitmap.width, bitmap.height)
    val sample = if (maxDim > ESTIMATE_MAX_EDGE) {
        val scale = ESTIMATE_MAX_EDGE.toFloat() / maxDim.toFloat()
        Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).roundToInt().coerceAtLeast(1),
            (bitmap.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
    } else {
        bitmap
    }
    try {
        val output = ByteArrayOutputStream()
        sample.compress(format.toCompressFormat(), quality, output)
        val pixels = sample.width.toLong() * sample.height
        if (pixels <= 0) return null
        val bytesPerPixel = output.size().toDouble() / pixels
        (bytesPerPixel * targetWidth * targetHeight).toLong()
    } finally {
        if (sample !== bitmap) {
            sample.recycle()
        }
    }
}.getOrNull()

@Suppress("DEPRECATION")
private fun ImageFormat.toCompressFormat(): Bitmap.CompressFormat = when (this) {
    is ImageFormat.Png -> Bitmap.CompressFormat.PNG
    is ImageFormat.Webp -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        Bitmap.CompressFormat.WEBP
    }
    else -> Bitmap.CompressFormat.JPEG
}

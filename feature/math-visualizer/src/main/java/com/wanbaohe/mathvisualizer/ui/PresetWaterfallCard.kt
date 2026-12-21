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

package com.wanbaohe.mathvisualizer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.mathvisualizer.model.MathCategory
import com.wanbaohe.mathvisualizer.model.MathPreset

/**
 * 瀑布流数学示例卡片：标题 + 公式 + 定义域说明 + 主题色实时线框预览图。
 */
@Composable
internal fun PresetWaterfallCard(
    preset: MathPreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val containerColor = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer
    val titleColor = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface
    val subColor = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        style = if (selected) GlassStyle.Medium else GlassStyle.Regular,
        shape = shape,
        color = containerColor,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(preset.nameRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                preset.formulaLines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Text(
                text = "${preset.domainNote} · ${stringResource(preset.descRes)}",
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val previewAspect = when (preset.category) {
                MathCategory.PLANE_CURVE -> 1.32f
                MathCategory.SPACE_CURVE -> 1.12f
                MathCategory.SPACE_SURFACE -> 1.05f
            }
            PresetPreviewCanvas(
                preset = preset,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(previewAspect)
                    .padding(top = 4.dp),
            )
        }
    }
}

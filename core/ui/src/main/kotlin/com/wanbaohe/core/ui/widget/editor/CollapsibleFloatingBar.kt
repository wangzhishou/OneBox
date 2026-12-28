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

package com.wanbaohe.core.ui.widget.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune

/**
 * 可折叠的编辑器浮动胶囊操作条（跨编辑器通用）。
 * 展开时展示 [content] 并在末尾附带收起按钮；折叠后收拢为单个极小圆形图标按钮，
 * 最大化所见即所得的画布可视区域。
 */
@Composable
fun CollapsibleFloatingBar(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    expandContentDescription: String,
    collapseContentDescription: String,
    modifier: Modifier = Modifier,
    collapsedIcon: ImageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTune,
    collapseIcon: ImageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowUp,
    collapseIconSize: Dp = 18.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .glassBackground(
                style = GlassStyle.Regular,
                shape = ShapeDefaults.circle,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(horizontal = 2.dp),
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = expandHorizontally(
                animationSpec = spatialSpec,
                expandFrom = Alignment.End,
            ) + fadeIn(effectsSpec),
            exit = shrinkHorizontally(
                animationSpec = spatialSpec,
                shrinkTowards = Alignment.End,
            ) + fadeOut(effectsSpec),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                content()
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .size(width = 1.dp, height = 18.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
        EnhancedIconButton(
            onClick = { onExpandedChange(!expanded) },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = if (expanded) collapseIcon else collapsedIcon,
                contentDescription = if (expanded) collapseContentDescription else expandContentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(if (expanded) collapseIconSize else 18.dp),
            )
        }
    }
}

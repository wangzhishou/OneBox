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

package com.wanbaohe.markuplayers.presentation.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons as MaterialIcons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCenterFocusStrong
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer

/**
 * 选中图层后的上下文快捷浮条：根据图层类型动态展示高频动作，减少反复进出图层面板的操作路径。
 */
@Composable
internal fun SelectedLayerActionBar(
    layer: MarkupLayer,
    onEditText: () -> Unit,
    onOpenTextStyle: () -> Unit,
    onReplaceImage: () -> Unit,
    onOpenMask: () -> Unit,
    onCenterAlign: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locked = layer.transform.locked
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .glassBackground(
                style = GlassStyle.None,
                shape = ShapeDefaults.circle,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            )
            .padding(horizontal = 8.dp)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        when (layer.type) {
            is LayerType.Text -> {
                if (!locked) {
                    QuickActionPill(
                        icon = MaterialIcons.Outlined.Edit,
                        label = stringResource(R.string.markup_edit_text),
                        onClick = onEditText
                    )
                    QuickActionPill(
                        icon = MaterialIcons.Outlined.Tune,
                        label = stringResource(R.string.markup_quick_style),
                        onClick = onOpenTextStyle
                    )
                }
            }
            is LayerType.Image -> {
                if (!locked) {
                    QuickActionPill(
                        icon = MaterialIcons.Outlined.Image,
                        label = stringResource(R.string.markup_quick_replace_image),
                        onClick = onReplaceImage
                    )
                    QuickActionPill(
                        icon = MaterialIcons.Outlined.Gradient,
                        label = stringResource(R.string.studio_mask),
                        onClick = onOpenMask
                    )
                }
            }
            else -> Unit
        }
        if (!locked) {
            QuickActionPill(
                icon = Icons.Outlined.LineCenterFocusStrong,
                label = stringResource(R.string.markup_quick_center),
                onClick = onCenterAlign
            )
            if (layer.type !is LayerType.Text) {
                QuickActionPill(
                    icon = MaterialIcons.Outlined.Flip,
                    label = stringResource(R.string.markup_quick_flip),
                    onClick = onFlipHorizontal
                )
            }
            QuickActionPill(
                icon = MaterialIcons.Outlined.ContentCopy,
                label = stringResource(R.string.markup_duplicate_layer),
                onClick = onDuplicate
            )
        }
        QuickActionPill(
            icon = if (locked) MaterialIcons.Outlined.Lock else MaterialIcons.Outlined.LockOpen,
            label = stringResource(R.string.markup_layer_toggle_lock),
            onClick = onToggleLock
        )
        if (!locked) {
            QuickActionPill(
                icon = Icons.Outlined.LineDeleteOutline,
                label = stringResource(R.string.markup_delete),
                onClick = onDelete,
                destructive = true
            )
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val tint = if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(ShapeDefaults.circle)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}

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

package com.wanbaohe.core.ui.widget.system

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore

@Composable
fun OneBoxExpandableSectionHeader(
    title: String,
    expanded: Boolean,
    modifier: Modifier,
    onToggle: () -> Unit,
    topPadding: Dp = 16.dp,
    minHeight: Dp = 44.dp,
    showActionLabel: Boolean = true,
) {
    val rotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "SectionArrow",
    )
    val action = stringResource(if (expanded) R.string.home_catalog_collapse else R.string.expand)
    val trailingColor = if (showActionLabel) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    OneBoxSectionHeader(
        title = title,
        modifier = modifier
            .padding(top = topPadding)
            .heightIn(min = minHeight)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClickLabel = action, onClick = onToggle)
            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)
            .semantics { heading() },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showActionLabel) {
                Text(
                    action,
                    style = MaterialTheme.typography.labelMedium,
                    color = trailingColor,
                )
            }
            Icon(
                Icons.Outlined.LineExpandMore,
                contentDescription = null,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize).graphicsLayer { rotationZ = rotation.value },
                tint = trailingColor,
            )
        }
    }
}

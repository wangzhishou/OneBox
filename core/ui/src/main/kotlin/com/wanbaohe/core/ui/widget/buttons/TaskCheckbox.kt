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

package com.wanbaohe.core.ui.widget.buttons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckBoxBlank

/** 勾选框统一尺寸，与待办任务行、照片清理选择态保持一致。 */
val TaskCheckboxSize: Dp = 18.dp

/**
 * 待办任务同款勾选框：未选 LineCheckBoxBlank，选中 CheckCircle。
 *
 * 与 Material3 Checkbox 的核心参数对齐，供全工程统一替换描边方块勾选框。
 * onCheckedChange 为 null 时只渲染状态、不接管点击，交给外层 Row 的 toggleable 处理；
 * 独立可点时通过 minimumInteractiveComponentSize 保障 48×48dp 无障碍热区。
 */
@Composable
fun TaskCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier.then(
            if (onCheckedChange != null && enabled) {
                Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
            } else {
                Modifier
            }
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (checked) {
                com.t8rin.imagetoolbox.core.resources.Icons.Outlined.CheckCircle
            } else {
                com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckBoxBlank
            },
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(TaskCheckboxSize),
        )
    }
}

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

package com.shifenmiao.ai.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSheetHeader
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


internal object AiBottomSheetDefaults {
    val HorizontalPadding = 16.dp
    val ChipShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    val ContentMinHeight = 420.dp
    val ContentMaxHeight = 720.dp
}

@Composable
internal fun AiBottomSheetHeader(
    title: String,
    onClose: () -> Unit
) {
    // 统一头部:DragHandle + 居中标题 + 右上角关闭(对齐「编辑文字」面板)
    EnhancedSheetHeader(
        title = title,
        onClose = onClose
    )
}

@Composable
internal fun AiBottomSheetSearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    GlassOutlinedTextField(
        state = state,
        modifier = modifier,
        lineLimits = TextFieldLineLimits.SingleLine,
        leadingIcon = {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch,
                contentDescription = null,
            )
        },
        trailingIcon = {
            if (state.text.isNotEmpty()) {
                GlassIconButton(
                    onClick = { state.clearText() },
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.clear),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        label = {
            Text(text = placeholder)
        },
    )
}

@Composable
internal fun AiBottomSheetSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    GlassOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        leadingIcon = {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch,
                contentDescription = null,
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                GlassIconButton(
                    onClick = { onValueChange("") },
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.clear),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        label = {
            Text(text = placeholder)
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AiBottomSheetFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    GlassFilterChip(
        selected = selected,
        onClick = onClick,
        shape = AiBottomSheetDefaults.ChipShape,
        glassContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        glassBorderWidth = 0.dp,
        label = {
            Text(
                text = text,
                style = if (selected) {
                    MaterialTheme.typography.labelMediumEmphasized
                } else {
                    MaterialTheme.typography.labelMedium
                }
            )
        }
    )
}

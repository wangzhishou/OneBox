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

package com.wanbaohe.core.ui.widget.glass

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.shifenmiao.core.R as CoreR

/**
 * 毛玻璃风格搜索输入框（[TextFieldState] 状态驱动重载）。
 *
 * - 默认单行 + 搜索图标 + 清除图标（仅在输入非空时显示）
 * - placeholder 默认走字符串资源 [CoreR.string.search]
 * - 圆角、底色、内边距走 [GlassOutlinedTextField] 的统一规格
 */
@Composable
fun GlassSearchTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    onSubmit: (() -> Unit)? = null,
    style: GlassStyle = GlassStyle.Medium,
) {
    val resolvedPlaceholder = placeholder ?: stringResource(CoreR.string.search)
    GlassOutlinedTextField(
        state = state,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        lineLimits = TextFieldLineLimits.SingleLine,
        placeholder = { Text(text = resolvedPlaceholder) },
        leadingIcon = {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            if (state.text.isNotEmpty()) {
                GlassIconButton(
                    onClick = { state.clearText() },
                    enabled = enabled,
                    showBackground = false,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Transparent,
                    ),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                        contentDescription = stringResource(CoreR.string.clear),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = if (onSubmit != null) {
            KeyboardActionHandler { onSubmit() }
        } else {
            null
        },
        style = style,
    )
}

/**
 * 毛玻璃风格搜索输入框（旧 String 签名，保留兼容，新代码请使用 [TextFieldState] 重载）。
 */
@Deprecated(
    message = "请优先迁移到基于 TextFieldState 的 GlassSearchTextField 重载",
)
@Composable
fun GlassSearchTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    onSubmit: (() -> Unit)? = null,
    style: GlassStyle = GlassStyle.Medium,
) {
    val resolvedPlaceholder = placeholder ?: stringResource(CoreR.string.search)
    GlassOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        placeholder = { Text(text = resolvedPlaceholder) },
        leadingIcon = {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                GlassIconButton(
                    onClick = { onValueChange("") },
                    enabled = enabled,
                    showBackground = false,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Transparent,
                    ),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                        contentDescription = stringResource(CoreR.string.clear),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = if (onSubmit != null) {
            androidx.compose.foundation.text.KeyboardActions(onSearch = { onSubmit() })
        } else {
            androidx.compose.foundation.text.KeyboardActions.Default
        },
        style = style,
    )
}

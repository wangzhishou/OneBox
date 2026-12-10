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

package com.wanbaohe.base.ui.button

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.system.LocalPillButtonGlassStyle
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQuestionMark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose

@Composable
fun CancelButton(
    text: String = stringResource(id = R.string.button_cancel),
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit = {}
) {
    OneBoxPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = {
            Icon(
                modifier = Modifier.width(16.dp),
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline
            )
        }
    )
}

@Composable
fun ConfirmButton(
    text: String = stringResource(id = R.string.button_confirm),
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    glassStyle: GlassStyle = LocalPillButtonGlassStyle.current,
    onClick: () -> Unit = {},
) {
    OneBoxPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        glassStyle = glassStyle,
        leadingIcon = {
            Icon(
                modifier = Modifier.width(16.dp),
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    )
}

@Deprecated(
    message = "请统一使用 OneBoxDesignSystem 的 OneSecondaryButton 或 OneBoxPillButton",
)
@Composable
fun SecondaryButton(
    text: String = "",
    modifier: Modifier = Modifier,
    enable: Boolean = true,
    icon: @Composable (() -> Unit)? = null,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    onClick: () -> Unit = {},
) {
    OneBoxPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enable,
        leadingIcon = icon,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        textStyle = style,
    )
}

@Deprecated(
    message = "请统一使用 OneBoxDesignSystem 的 OnePrimaryButton 或 OneBoxPillButton",
)
@Composable
fun PrimaryButton(
    modifier: Modifier = Modifier,
    text: String,
    enable: Boolean = true,
    icon: @Composable (() -> Unit)? = null,
    /** 非默认主色场景（如第三方登录的品牌色）用，形状/玻璃质感保持一致 */
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    glassStyle: GlassStyle = LocalPillButtonGlassStyle.current,
    onClick: () -> Unit,
) {
    OneBoxPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enable,
        leadingIcon = icon,
        containerColor = containerColor,
        contentColor = contentColor,
        textStyle = textStyle,
        glassStyle = glassStyle,
    )
}

@Composable
fun SecondarySmallButton(
    modifier: Modifier = Modifier,
    text: String,
    enable: Boolean = true,
    icon: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    OneBoxPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enable,
        leadingIcon = icon,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        textStyle = MaterialTheme.typography.labelSmall,
        contentPadding = PaddingValues(
            horizontal = AppTheme.dimens.paddingSmall,
            vertical = AppTheme.dimens.paddingExtraSmall,
        ),
    )
}

@Composable
fun SmallClickableWithIconAndText(
    modifier: Modifier = Modifier,
    iconVector: ImageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQuestionMark,
    iconContentDescription: String = "",
    text: String = "",
    onClick: () -> Unit
) {
    Row(
        modifier = modifier.clickable {
            onClick.invoke()
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = iconVector,
            contentDescription = iconContentDescription,
            tint = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            modifier = Modifier.padding(start = AppTheme.dimens.paddingSmall),
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}




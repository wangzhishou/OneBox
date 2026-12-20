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

package com.wanbaohe.base.ui


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff

private val PasswordMaskTransformation = OutputTransformation {
    if (length > 0) {
        replace(0, length, "•".repeat(length))
    }
}

/**
 * 基于 Compose 1.13 [TextFieldState] 的密码输入框。
 */
@Composable
fun PasswordTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    errorText: String = "",
    showClearButton: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onKeyboardAction: KeyboardActionHandler? = null,
    inputTransformation: InputTransformation? = null,
) {
    val localFocusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var isPasswordVisible by remember { mutableStateOf(false) }

    GlassOutlinedTextField(
        state = state,
        modifier = modifier
            .clearFocusOnKeyboardDismiss()
            .focusRequester(focusRequester),
        label = { LabelText(text = label) },
        leadingIcon = leadingIcon,
        trailingIcon = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showClearButton && state.text.isNotEmpty()) {
                    ClearTextFieldTrailingIcon(
                        value = state.text.toString(),
                        onClear = { state.clearText() },
                    )
                }
                GlassIconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                    val icon = if (isPasswordVisible) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff
                    }
                    val desc = stringResource(
                        id = if (isPasswordVisible) R.string.icon_password_visible else R.string.icon_password_hidden
                    )
                    Icon(imageVector = icon, contentDescription = desc)
                }
            }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = inputTransformation,
        outputTransformation = if (isPasswordVisible) null else PasswordMaskTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
        ),
        onKeyboardAction = onKeyboardAction ?: KeyboardActionHandler {
            localFocusManager.clearFocus()
        },
        isError = isError,
        supportingText = {
            if (isError) {
                ErrorTextInputField(text = errorText)
            }
        },
    )
}

/**
 * 基于 Compose 1.13 [TextFieldState] 的邮箱/账号输入框。
 */
@Composable
fun EmailTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorText: String = "",
    imeAction: ImeAction = ImeAction.Next,
    onKeyboardAction: KeyboardActionHandler? = null,
    inputTransformation: InputTransformation? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    GlassOutlinedTextField(
        state = state,
        modifier = modifier
            .clearFocusOnKeyboardDismiss()
            .focusRequester(focusRequester),
        label = { LabelText(text = label) },
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = inputTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = imeAction,
        ),
        onKeyboardAction = onKeyboardAction ?: KeyboardActionHandler {
            focusManager.clearFocus()
        },
        isError = isError,
        supportingText = {
            if (isError) {
                ErrorTextInputField(text = errorText)
            }
        },
    )
}

/**
 * Password Text Field (legacy value/onValueChange overload)
 */
@Deprecated("请迁移到基于 TextFieldState 的 PasswordTextField 重载")
@Composable
fun PasswordTextField(
    modifier: Modifier = Modifier,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean = false,
    errorText: String = "",
    onClearValue: (() -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Done
) {
    val localFocusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var isPasswordVisible by remember {
        mutableStateOf(false)
    }
    GlassOutlinedTextField(
        modifier = modifier
            .clearFocusOnKeyboardDismiss()
            .focusRequester(focusRequester),
        value = value,
        onValueChange = onValueChange,
        label = {
            LabelText(text = label)
        },
        trailingIcon = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (value.isNotEmpty() && onClearValue != null) {
                    ClearTextFieldTrailingIcon(
                        value = value,
                        onClear = onClearValue,
                    )
                }
                GlassIconButton(onClick = {
                    isPasswordVisible = !isPasswordVisible
                }) {

                    val visibleIconAndText = Pair(
                        first = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility,
                        second = stringResource(id = R.string.icon_password_visible)
                    )

                    val hiddenIconAndText = Pair(
                        first = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff,
                        second = stringResource(id = R.string.icon_password_hidden)
                    )

                    val passwordVisibilityIconAndText =
                        if (isPasswordVisible) visibleIconAndText else hiddenIconAndText

                    Icon(
                        imageVector = passwordVisibilityIconAndText.first,
                        contentDescription = passwordVisibilityIconAndText.second
                    )
                }
            }
        },
        singleLine = true,
        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = {
            localFocusManager.clearFocus()
        }),
        isError = isError,
        supportingText = {
            if (isError) {
                ErrorTextInputField(text = errorText)
            }
        },
    )
}

/**
 * Email Text Field (legacy value/onValueChange overload)
 */
@Deprecated("请迁移到基于 TextFieldState 的 EmailTextField 重载")
@Composable
fun EmailTextField(
    modifier: Modifier = Modifier,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean = false,
    errorText: String = "",
    imeAction: ImeAction = ImeAction.Next
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    GlassOutlinedTextField(
        modifier = modifier
            .clearFocusOnKeyboardDismiss()
            .focusRequester(focusRequester),
        value = value,
        onValueChange = onValueChange,
        label = {
            LabelText(text = label)
        },
        maxLines = 1,
        keyboardOptions = KeyboardOptions(
            imeAction = imeAction
        ),
        isError = isError,
        supportingText = {
            if (isError) {
                ErrorTextInputField(text = errorText)
            }
        },
        keyboardActions = KeyboardActions(
            onDone = { focusManager.clearFocus() }
        )
    )

}

/**
 * Mobile Number Text Field
 */
@Deprecated("请迁移到基于 TextFieldState 的输入框")
@Composable
fun UsernameTextField(
    modifier: Modifier = Modifier,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean = false,
    errorText: String = "",
    imeAction: ImeAction = ImeAction.Next
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    GlassOutlinedTextField(
        modifier = modifier
            .clearFocusOnKeyboardDismiss()
            .focusRequester(focusRequester),
        value = value,
        onValueChange = onValueChange,
        label = {
            LabelText(text = label)
        },
        maxLines = 1,
        keyboardOptions = KeyboardOptions(
            imeAction = imeAction
        ),
        isError = isError,
        supportingText = {
            if (isError) {
                ErrorTextInputField(text = errorText)
            }
        },
        keyboardActions = KeyboardActions(
            onDone = { focusManager.clearFocus() }
        ),
    )

}

@Composable
fun LabelText(text: String) {
    Text(text = text)
}
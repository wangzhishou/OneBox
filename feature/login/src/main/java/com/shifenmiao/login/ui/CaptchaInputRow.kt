/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.shifenmiao.login.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSync
import com.wanbaohe.base.ui.ErrorTextInputField
import com.wanbaohe.core.ui.theme.blend
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CaptchaInputRow(
    captchaCode: String,
    captchaImageBase64: String?,
    isLoading: Boolean,
    isError: Boolean,
    errorText: String,
    onCodeChange: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inputState = rememberTextFieldState(initialText = captchaCode)
    val latestCode by rememberUpdatedState(captchaCode)
    val latestOnCodeChange by rememberUpdatedState(onCodeChange)
    val digitsOnly = remember {
        InputTransformation {
            val raw = asCharSequence().toString()
            val filtered = raw.filter(Char::isDigit).take(6)
            if (filtered != raw) replace(0, length, filtered)
        }
    }
    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }.collect { value ->
            if (value != latestCode) latestOnCodeChange(value)
        }
    }
    LaunchedEffect(captchaCode) {
        if (captchaCode != inputState.text.toString()) {
            inputState.setTextAndPlaceCursorAtEnd(captchaCode)
        }
    }
    val captchaBitmap by produceState<ImageBitmap?>(null, captchaImageBase64) {
        value = captchaImageBase64?.let { encoded ->
            withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.decode(encoded.substringAfter(",", encoded), Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val focusManager = LocalFocusManager.current
    val colorScheme = MaterialTheme.colorScheme
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f
    val captchaCanvasColor = if (isDarkTheme) {
        colorScheme.surface.blend(colorScheme.onSurface, 0.94f)
    } else {
        colorScheme.surface
    }
    val captchaForegroundColor = if (isDarkTheme) {
        colorScheme.surface
    } else {
        colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        GlassOutlinedTextField(
            state = inputState,
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.captcha_code_label)) },
            isError = isError,
            supportingText = {
                if (isError) ErrorTextInputField(text = errorText)
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = { focusManager.clearFocus() },
            inputTransformation = digitsOnly,
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        GlassSurface(
            onClick = onRefresh,
            enabled = !isLoading,
            modifier = Modifier
                .padding(start = 8.dp, top = 8.dp)
                .width(132.dp)
                .height(56.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            style = GlassStyle.Medium,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.large)
                    .background(captchaCanvasColor),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isLoading -> GlassCircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = captchaForegroundColor,
                    )
                    captchaBitmap != null -> Image(
                        bitmap = captchaBitmap!!,
                        contentDescription = stringResource(R.string.captcha_image),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(end = 20.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                if (!isLoading) {
                    Icon(
                        imageVector = Icons.Outlined.LineSync,
                        contentDescription = stringResource(R.string.captcha_refresh),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(18.dp),
                        tint = captchaForegroundColor,
                    )
                }
            }
        }
    }
}

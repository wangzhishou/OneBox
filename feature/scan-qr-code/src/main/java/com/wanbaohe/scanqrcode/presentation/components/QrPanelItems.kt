/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.scanqrcode.presentation.components

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import com.shifenmiao.core.R as AppR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrCode
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.widget.color_picker.ColorPickerSheet
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.dialogs.OneTimeImagePickingDialog
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.core.ui.widget.other.BarcodeType
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

internal const val QR_TEXT_LIMIT = 2500

@Composable
internal fun QrTextField(
    value: String,
    hint: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onPaste: (() -> Unit)? = null,
) {
    val state = remember { TextFieldState(value) }
    val sync = remember {
        object {
            var lastObserved = value
            val pendingEchoes = ArrayDeque<String>()
        }
    }
    val update by rememberUpdatedState(onChange)
    LaunchedEffect(value) {
        val echoIndex = sync.pendingEchoes.indexOf(value)
        if (echoIndex >= 0) {
            repeat(echoIndex + 1) { sync.pendingEchoes.removeFirst() }
        } else {
            sync.pendingEchoes.clear()
            sync.lastObserved = value
            if (state.text.toString() != value) {
                state.setTextAndPlaceCursorAtEnd(value)
            }
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != sync.lastObserved) {
                sync.lastObserved = text
                sync.pendingEchoes.addLast(text)
                update(text)
            }
        }
    }
    GlassOutlinedTextField(
        state = state,
        modifier = modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyLarge,
        placeholder = { Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingIcon = onPaste?.let { paste ->
            {
                GlassIconButton(onClick = paste, showBackground = false) {
                    Icon(Icons.Outlined.LineContentPaste, stringResource(AppR.string.draw_import_paste), Modifier.size(20.dp))
                }
            }
        },
        inputTransformation = if (onPaste == null) null else InputTransformation {
            if (length > QR_TEXT_LIMIT) replace(QR_TEXT_LIMIT, length, "")
        },
        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = if (onPaste == null) 3 else 4),
        glassBorderWidth = 0.dp,
        shape = OneBoxDesignSystem.sectionCardShape,
    )
}

@Composable
internal fun QrAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    showLabel: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
            .clip(OneBoxDesignSystem.pillShape).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, if (showLabel) null else label, Modifier.size(19.dp), tint = tint)
        if (showLabel) Text(label, style = MaterialTheme.typography.labelLarge, color = tint)
    }
}

@Composable
internal fun QrOptionPair(
    first: (@Composable (Modifier) -> Unit)?,
    second: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (first == null) {
            second(Modifier.fillMaxWidth())
        } else if (maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Modifier.optionSurface() = glassBackground(
    style = GlassStyle.Medium,
    shape = OneBoxDesignSystem.sectionCardShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderWidth = 0.dp,
).clip(OneBoxDesignSystem.sectionCardShape)

@Composable
internal fun QrImageSlot(
    modifier: Modifier,
    label: String,
    icon: ImageVector,
    value: Any?,
    onChange: (Uri?) -> Unit,
) {
    val picker = rememberImagePicker { uri: Uri -> onChange(uri) }
    var chooseSource by rememberSaveable { mutableStateOf(false) }
    Row(modifier.optionSurface(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 56.dp)
                .combinedClickable(role = Role.Button, onClick = picker::pickImage, onLongClick = { chooseSource = true })
                .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (value == null) {
                Icon(icon, null, Modifier.size(20.dp))
            } else {
                val context = LocalContext.current
                Picture(
                    model = remember(value, context) { ImageRequest.Builder(context).data(value).size(128).build() },
                    modifier = Modifier.size(32.dp),
                    contentScale = ContentScale.Crop,
                    contentDescription = null,
                    shape = MaterialTheme.shapes.small,
                )
            }
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            if (value == null) Icon(Icons.Outlined.LineAddCircleOutline, null, Modifier.size(18.dp))
        }
        if (value != null) {
            GlassIconButton(onClick = { onChange(null) }, showBackground = false) {
                Icon(Icons.Outlined.LineDeleteOutline, stringResource(R.string.remove), Modifier.size(18.dp))
            }
        }
    }
    OneTimeImagePickingDialog(
        onDismiss = { chooseSource = false }, picker = Picker.Single,
        imagePicker = picker, visible = chooseSource,
    )
}

@Composable
internal fun QrColorSlot(modifier: Modifier, label: String, value: Color, onChange: (Color) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val swatchColor by animateColorAsState(
        targetValue = value,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "qrColorSwatch",
    )
    Row(
        modifier.optionSurface().heightIn(min = 56.dp)
            .clickable(role = Role.Button) { editing = true }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Spacer(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .transparencyChecker()
                .background(swatchColor)
                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Icon(Icons.Outlined.LineKeyboardArrowRight, null, Modifier.size(OneBoxDesignSystem.chevronSize))
    }
    ColorPickerSheet(
        visible = editing,
        onDismiss = { editing = false },
        color = value,
        onColorSelected = { onChange(it); editing = false },
        allowAlpha = true,
    )
}

@Composable
internal fun QrFormatSelector(type: BarcodeType, onChange: (BarcodeType) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(OneBoxDesignSystem.listRowShape).clickable(role = Role.Button) { open = !open }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.LineQrCode, null, Modifier.size(20.dp))
        Text(stringResource(AppR.string.qr_studio_format), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text(remember(type) { type.name.replace('_', ' ') }, style = MaterialTheme.typography.bodyMedium)
        Icon(
            if (open) Icons.Outlined.LineExpandLess else Icons.Outlined.LineExpandMore,
            null, Modifier.size(OneBoxDesignSystem.chevronSize),
        )
    }
    if (open) {
        DataSelector(
            value = type, onValueChange = { onChange(it); open = false },
            entries = BarcodeType.entries, title = null, titleIcon = null,
            itemContentText = { remember(it) { it.name.replace('_', ' ') } },
            canExpand = false, wrapItems = true, behaveAsContainer = false,
        )
    }
}

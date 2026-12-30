/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.core.ui.widget.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioChecked
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioUnchecked
import com.t8rin.imagetoolbox.core.settings.presentation.model.PicturePickerMode
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.content_pickers.ImagePicker
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.preferences.PreferenceItem
import com.wanbaohe.core.ui.widget.saver.PicturePickerModeSaver
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton

@Composable
fun OneTimeImagePickingDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    picker: Picker,
    imagePicker: ImagePicker
) {
    val settingsState = LocalSettingsState.current

    var selectedPickerMode by rememberSaveable(stateSaver = PicturePickerModeSaver) {
        mutableStateOf(settingsState.picturePickerMode)
    }

    EnhancedAlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        confirmButton = {
            OnePrimaryButton(
                text = stringResource(id = R.string.pick),
                onClick = {
                    onDismiss()
                    imagePicker.pickImageWithMode(
                        picker = picker,
                        picturePickerMode = selectedPickerMode
                    )
                }
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(id = R.string.close),
                onClick = onDismiss
            )
        },
        icon = {
            Icon(
                imageVector = Icons.Outlined.LineImageSearch,
                contentDescription = stringResource(id = R.string.image_source)
            )
        },
        title = {
            Text(text = stringResource(id = R.string.image_source))
        },
        text = {
            val scrollState = rememberScrollState()
            ProvideTextStyle(LocalTextStyle.current.copy(textAlign = TextAlign.Start)) {
                Column(
                    modifier = Modifier
                        .fadingEdges(
                            scrollableState = scrollState,
                            isVertical = true
                        )
                        .verticalScroll(scrollState)
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing)
                ) {
                    val data = remember {
                        PicturePickerMode.entries
                    }

                    data.forEachIndexed { index, mode ->
                        val selected = selectedPickerMode.ordinal == mode.ordinal

                        val shape = ShapeDefaults.byIndex(
                            index = index,
                            size = data.size
                        )
                        PreferenceItem(
                            shape = shape,
                            onClick = { selectedPickerMode = mode },
                            title = stringResource(mode.title),
                            subtitle = stringResource(mode.conciseDescriptionRes()),
                            startIcon = mode.icon,
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            endIcon = if (selected) {
                                Icons.Outlined.LineRadioChecked
                            } else {
                                Icons.Outlined.LineRadioUnchecked
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OneBoxDesignSystem.compactSpacing)
                        )
                    }
                }
            }
        }
    )
}

fun PicturePickerMode.conciseDescriptionRes(): Int = when (this) {
    PicturePickerMode.PhotoPicker -> CoreR.string.image_source_photo_picker_desc
    PicturePickerMode.Embedded -> CoreR.string.image_source_embedded_desc
    PicturePickerMode.Gallery -> CoreR.string.image_source_gallery_desc
    PicturePickerMode.GetContent -> CoreR.string.image_source_files_desc
    PicturePickerMode.CameraCapture -> CoreR.string.image_source_camera_desc
}
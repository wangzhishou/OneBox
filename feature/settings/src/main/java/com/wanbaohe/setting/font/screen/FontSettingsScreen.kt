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

package com.wanbaohe.setting.font.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.settings.presentation.model.asDomain
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.controls.selection.FontPickerContent
import com.wanbaohe.setting.font.component.FontSettingsComponent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.t8rin.imagetoolbox.core.resources.R as CoreR

@Composable
fun FontSettingsScreen(component: FontSettingsComponent) {
    val settingsComponent = component.settingsComponent
    val activity = LocalComponentActivity.current
    val exportFontsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            uri?.let {
                settingsComponent.exportFonts(
                    uri = it,
                    onResult = settingsComponent::parseFileSaveResult,
                )
            }
        },
    )

    BaseScreen(
        title = stringResource(CoreR.string.font),
        onGoBack = component.onGoBack,
        supportGlassEffect = true,
    ) {
        FontPickerContent(
            modifier = Modifier.weight(1f),
            onFontSelected = { font ->
                settingsComponent.setFont(font.asDomain())
                activity.recreate()
            },
            onAddFont = { uri ->
                settingsComponent.importCustomFont(
                    uri = uri,
                    onSuccess = {
                        AppToastHost.showConfetti()
                        activity.recreate()
                    },
                    onFailure = {
                        AppToastHost.showToast(CoreR.string.wrong_font)
                    },
                )
            },
            onRemoveFont = { font ->
                settingsComponent.removeCustomFont(font)
                activity.recreate()
            },
            onExportFonts = {
                runCatching {
                    val timeStamp = SimpleDateFormat(
                        "yyyy-MM-dd_HH-mm-ss",
                        Locale.getDefault()
                    ).format(Date())
                    exportFontsLauncher.launch("FONTS_EXPORT_$timeStamp.zip")
                }.onFailure {
                    AppToastHost.showActivateFilesToast()
                }
            },
        )
    }
}

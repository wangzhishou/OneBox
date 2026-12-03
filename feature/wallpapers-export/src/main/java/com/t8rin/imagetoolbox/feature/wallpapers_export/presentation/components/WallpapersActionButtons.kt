/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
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

package com.t8rin.imagetoolbox.feature.wallpapers_export.presentation.components

import android.net.Uri
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.buttons.BottomButtonsBlock
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.t8rin.imagetoolbox.feature.wallpapers_export.presentation.screenLogic.WallpapersExportComponent
import com.t8rin.imagetoolbox.core.resources.icons.Refresh

@Composable
internal fun WallpapersActionButtons(
    component: WallpapersExportComponent,
    actions: @Composable RowScope.() -> Unit
) {
    val isPortrait by isPortraitOrientationAsState()

    val saveBitmap: (oneTimeSaveLocationUri: String?) -> Unit = {
        component.saveBitmaps(
            oneTimeSaveLocationUri = it,
            onResult = component::parseSaveResults
        )
    }

    var showExportSheet by rememberSaveable {
        mutableStateOf(false)
    }
    val saveLocation = rememberExportSaveLocationState()
    var editSheetData by remember {
        mutableStateOf(listOf<Uri>())
    }
    val noData = component.wallpapers.isEmpty()
    val canRefresh = if (noData) true else component.selectedImages.isNotEmpty()
    BottomButtonsBlock(
        isNoData = noData,
        isPrimaryButtonVisible = !noData,
        isPrimaryButtonEnabled = component.selectedImages.isNotEmpty(),
        isSecondaryButtonVisible = canRefresh,
        secondaryButtonIcon = if (noData) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh else com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ImageEdit,
        secondaryButtonText = if (noData) stringResource(R.string.refresh) else stringResource(R.string.edit),
        showNullDataButtonAsContainer = true,
        isScreenHaveNoDataContent = true,
        onSecondaryButtonClick = {
            if (canRefresh && noData) {
                component.loadWallpapers()
            } else {
                component.cacheImages {
                    editSheetData = it
                }
            }
        },
        onPrimaryButtonClick = {
            showExportSheet = true
        },
        onPrimaryButtonLongClick = {
            showExportSheet = true
        },
        actions = {
            if (isPortrait) actions()
        }
    )
    ImageExportSheet(
        visible = showExportSheet,
        config = imageExportConfigOf(
            format = component.imageFormat,
            quality = component.quality,
        ),
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = component.selectedImages.size.coerceAtLeast(1),
        ),
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.quality) {
                component.setQuality(nextQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            saveBitmap(saveLocation.uri)
        },
        onShare = {
            showExportSheet = false
            component.performSharing(AppToastHost::showConfetti)
        },
        saveEnabled = !component.isSaving && component.selectedImages.isNotEmpty(),
        shareEnabled = !component.isSaving && component.selectedImages.isNotEmpty(),
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = {
            editSheetData = emptyList()
        },
        onNavigate = component.onNavigate
    )
}
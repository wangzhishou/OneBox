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

package com.t8rin.imagetoolbox.feature.audio_cover_extractor.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.MusicAdd
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.AdaptiveLayoutScreen
import com.wanbaohe.core.ui.widget.buttons.BottomButtonsBlock
import com.wanbaohe.core.ui.widget.buttons.ShareButton
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedCircularProgressIndicator
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.FileNotPickedWidget
import com.wanbaohe.core.ui.widget.image.UrisPreview
import com.wanbaohe.core.ui.widget.other.TopAppBarEmoji
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.text.marquee
import com.t8rin.imagetoolbox.feature.audio_cover_extractor.ui.screenLogic.AudioCoverExtractorComponent
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.utils.getString
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum

@Composable
fun AudioCoverExtractorContent(
    component: AudioCoverExtractorComponent
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    val onFailure: (Throwable) -> Unit = AppToastHost::showFailureToast

    LaunchedEffect(component.initialUris, component.covers, onFailure) {
        delay(500.milliseconds)
        if (component.initialUris != null && component.covers.isEmpty()) {
            onFailure(Throwable(getString(R.string.no_covers_found)))
        }
    }

    var showExitDialog by rememberSaveable { mutableStateOf(false) }

    val onBack = {
        if (component.haveChanges) showExitDialog = true
        else component.onGoBack()
    }

    val audioPicker = rememberFilePicker(
        mimeType = MimeType.Audio,
        onSuccess = component::updateCovers
    )

    AutoFilePicker(
        onAutoPick = audioPicker::pickFile,
        isPickedAlready = !component.initialUris.isNullOrEmpty()
    )

    val addAudioPicker = rememberFilePicker(
        mimeType = MimeType.Audio,
        onSuccess = component::addCovers
    )


    val isPortrait by isPortraitOrientationAsState()

    val covers = component.covers

    AdaptiveLayoutScreen(
        shouldDisableBackHandler = !component.haveChanges,
        title = {
            Text(
                text = stringResource(R.string.audio_cover_extractor),
                modifier = Modifier.marquee()
            )
        },
        topAppBarPersistentActions = {
            if (isPortrait) {
                TopAppBarEmoji()
            }
        },
        onGoBack = onBack,
        actions = {
            var editSheetData by remember {
                mutableStateOf(listOf<Uri>())
            }

            ShareButton(
                onShare = {
                    component.performSharing(
                        onComplete = showConfetti
                    )
                },
                onEdit = {
                    component.cacheImages {
                        editSheetData = it
                    }
                },
                enabled = !component.isSaving && covers.isNotEmpty()
            )

            ProcessImagesPreferenceSheet(
                uris = editSheetData,
                visible = editSheetData.isNotEmpty(),
                onDismiss = {
                    editSheetData = emptyList()
                },
                onNavigate = component.onNavigate
            )
        },
        imagePreview = {
            val uris by remember(covers) {
                derivedStateOf {
                    covers.map { it.imageCoverUri ?: it.audioUri } + Uri.EMPTY
                }
            }

            UrisPreview(
                modifier = Modifier
                    .then(
                        if (!isPortrait) {
                            Modifier
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(
                                        constraints = constraints.copy(
                                            maxHeight = constraints.maxHeight + 48.dp.roundToPx()
                                        )
                                    )
                                    layout(placeable.width, placeable.height) {
                                        placeable.place(0, 0)
                                    }
                                }
                                .verticalScroll(rememberScrollState())
                        } else Modifier
                    )
                    .padding(vertical = 24.dp),
                uris = uris,
                isPortrait = true,
                onRemoveUri = component::removeCover,
                onAddUris = addAudioPicker::pickFile,
                errorContent = { index, width ->
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.scrim.copy(0.5f))
                            .fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        val cover = covers[index]

                        val size = (width + 16.dp) / 3f

                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAlbum,
                            contentDescription = null,
                            modifier = Modifier
                                .size(size)
                                .padding(8.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AnimatedVisibility(
                            visible = cover.isLoading,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            EnhancedCircularProgressIndicator(
                                modifier = Modifier.size(size)
                            )
                        }
                    }
                },
                showScrimForNonSuccess = false,
                showTransparencyChecker = false,
                filenameSource = { index ->
                    covers[index].audioUri
                }
            )
        },
        showImagePreviewAsStickyHeader = false,
        noDataControls = {
            FileNotPickedWidget(
                onPickFile = audioPicker::pickFile,
                text = stringResource(R.string.pick_audio_to_start)
            )
        },
        controls = {},
        buttons = { urls ->
            val save: (oneTimeSaveLocationUri: String?) -> Unit = {
                component.save(
                    oneTimeSaveLocationUri = it,
                    onResult = component::parseSaveResults
                )
            }
            var showExportSheet by rememberSaveable {
                mutableStateOf(false)
            }
            val saveLocation = rememberExportSaveLocationState()

            val canSave by remember(covers) {
                derivedStateOf {
                    covers.none { it.isLoading }
                }
            }

            BottomButtonsBlock(
                isNoData = covers.isEmpty(),
                isPrimaryButtonEnabled = canSave,
                onSecondaryButtonClick = audioPicker::pickFile,
                isPrimaryButtonVisible = covers.isNotEmpty(),
                secondaryButtonIcon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.MusicAdd,
                secondaryButtonText = stringResource(R.string.pick_audio),
                onPrimaryButtonClick = {
                    showExportSheet = true
                },
                onPrimaryButtonLongClick = {
                    showExportSheet = true
                },
                actions = {
                    if (isPortrait) urls()
                },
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
                    respectOverwriteLock = true,
                ),
                summary = ImageExportSummary(
                    itemCount = covers.size.coerceAtLeast(1),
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
                    save(saveLocation.uri)
                },
                onShare = {
                    showExportSheet = false
                    component.performSharing(showConfetti)
                },
                saveEnabled = canSave && !component.isSaving,
                shareEnabled = canSave && !component.isSaving,
            )
        },
        canShowScreenData = covers.isNotEmpty()
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving
    )
}
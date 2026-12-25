/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.asciiart.presentation.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportResolution
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.wanbaohe.asciiart.data.AsciiStageRenderer
import com.wanbaohe.asciiart.presentation.audio.AsciiStageSound
import com.wanbaohe.asciiart.presentation.screenLogic.AsciiArtComponent
import com.wanbaohe.asciiart.presentation.stage.AsciiColorMode
import com.wanbaohe.asciiart.presentation.stage.AsciiExportBackground
import com.wanbaohe.core.ui.widget.export.ImageExportSection
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AsciiExportSheet(
    visible: Boolean,
    component: AsciiArtComponent,
    sound: AsciiStageSound,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sample = component.sampleGrid
    val primary = MaterialTheme.colorScheme.primary.toArgb()
    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
    val tertiary = MaterialTheme.colorScheme.tertiary.toArgb()
    val themeSurface = MaterialTheme.colorScheme.surface.toArgb()
    val inkColors = listOf(primary, onSurface, tertiary).let { list -> intArrayOf(list[0], list[1], list[2]) }

    var config by androidx.compose.runtime.remember {
        mutableStateOf(
            ImageExportConfig(
                format = ImageFormat.Png.Lossless,
                quality = 100,
                resolution = ImageExportResolution.Original
            )
        )
    }
    var backgroundName by rememberSaveable { mutableStateOf(AsciiExportBackground.ThemeColor.name) }
    val backgroundMode = AsciiExportBackground.entries.firstOrNull { it.name == backgroundName }
        ?: AsciiExportBackground.ThemeColor

    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) saveLocationUri = uri.toString()
    }

    val naturalWidth = sample?.let { AsciiStageRenderer.naturalExportWidth(it.cols) } ?: 1920
    val requestedWidth = when (config.resolution) {
        ImageExportResolution.Original -> naturalWidth
        ImageExportResolution.Half -> naturalWidth / 2
        ImageExportResolution.Quarter -> naturalWidth / 4
        ImageExportResolution.Custom -> config.customWidth.takeIf { it > 0 } ?: naturalWidth
    }
    val cols = sample?.cols ?: 140
    val rows = sample?.rows ?: 90
    val outputDims = AsciiStageRenderer.resolveExportDimensions(cols, rows, requestedWidth)

    val backgroundArgb = when (backgroundMode) {
        AsciiExportBackground.Transparent -> android.graphics.Color.TRANSPARENT
        AsciiExportBackground.PaperWhite -> android.graphics.Color.WHITE
        AsciiExportBackground.ThemeColor -> themeSurface
    }

    val estimateBitmap by produceState<Bitmap?>(
        initialValue = null,
        sample,
        component.gradient,
        component.contrast,
        component.isInvertImage,
        component.colorMode,
        backgroundArgb,
        inkColors[0],
        inkColors[1],
        inkColors[2]
    ) {
        val s = sample ?: return@produceState
        value = withContext(Dispatchers.Default) {
            val bg = if (backgroundMode == AsciiExportBackground.Transparent) android.graphics.Color.TRANSPARENT else backgroundArgb
            AsciiStageRenderer.renderAsciiBitmap(
                sample = s,
                chars = component.mapCharacters(s),
                colorMode = component.colorMode,
                inkColors = intArrayOf(inkColors[0], inkColors[1], inkColors[2]),
                cellW = 4,
                cellH = 4,
                backgroundArgb = bg
            )
        }
    }

    val modeLabel: @Composable (AsciiExportBackground) -> Unit = { mode ->
        Text(
            text = stringResource(
                when (mode) {
                    AsciiExportBackground.Transparent -> CoreRes.string.ui_ascii_stage_bg_transparent
                    AsciiExportBackground.PaperWhite -> CoreRes.string.ui_ascii_stage_bg_paper
                    AsciiExportBackground.ThemeColor -> CoreRes.string.ui_ascii_stage_bg_theme
                }
            ),
            style = MaterialTheme.typography.labelLarge
        )
    }

    ImageExportSheet(
        visible = visible,
        config = config,
        capabilities = ImageExportCapabilities(
            formats = listOf(ImageFormat.Png.Lossless),
            supportsResize = true,
            supportsTargetFileSize = false,
            supportsSaveLocation = true,
            supportsSharing = true,
            supportsBackgroundColor = false,
            metadataPolicies = emptyList()
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = outputDims.first,
            height = outputDims.second
        ),
        onConfigChange = { config = it },
        onDismiss = onDismiss,
        onSave = {
            val w = outputDims.first
            val bg = backgroundArgb
            onDismiss()
            component.savePng(
                targetWidth = w,
                backgroundArgb = bg,
                inkColors = inkColors,
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = { ok -> if (ok) sound.playSuccess() else sound.playError() }
            )
        },
        onShare = {
            val w = outputDims.first
            val bg = backgroundArgb
            onDismiss()
            component.sharePng(
                targetWidth = w,
                backgroundArgb = bg,
                inkColors = inkColors,
                onComplete = { ok -> if (ok) sound.playSuccess() else sound.playError() }
            )
        },
        saveLocation = saveLocationUri?.let { Uri.parse(it).lastPathSegment?.substringAfterLast(':') },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        estimateBitmap = estimateBitmap,
        saveEnabled = sample != null && !component.isSaving,
        shareEnabled = sample != null && !component.isSaving,
        content = {
            ImageExportSection(title = stringResource(CoreRes.string.ui_ascii_stage_export_background)) {
                SoundEffectOnInteraction(enabled = false) {
                    GlassSegmentedButtonRow(
                        options = AsciiExportBackground.entries,
                        selectedOption = backgroundMode,
                        onOptionSelected = {
                            backgroundName = it.name
                            sound.playTick()
                        },
                        label = modeLabel,
                        rowStyle = GlassStyle.Thin,
                        rowBorderWidth = 0.5.dp,
                        buttonBorderWidth = 0.dp
                    )
                }
            }
        }
    )
}

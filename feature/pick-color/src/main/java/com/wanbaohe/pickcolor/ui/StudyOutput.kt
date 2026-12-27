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

package com.wanbaohe.pickcolor.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.*
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.color_picker.AddToPaletteSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.pickcolor.PickColorFromImageComponent
import com.wanbaohe.pickcolor.PickColorTab
import com.wanbaohe.pickcolor.study.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Stable
internal class OutputSheets {
    var export by mutableStateOf(false)
    var zoom by mutableStateOf(false)
    var palette by mutableStateOf(false)
    var edit by mutableStateOf<Uri?>(null)

    fun run(component: PickColorFromImageComponent, action: Output, directory: String? = null) {
        component.export(action, directory, onComplete = { result ->
            when (result) {
                is ExportResult.Saved -> component.parseSaveResult(result.result)
                is ExportResult.Cached -> if (action == Output.COPY) Clipboard.copy(result.uri.toUri())
                    else edit = result.uri.toUri()
                ExportResult.Shared -> AppToastHost.showConfetti()
            }
        }, onFailure = { AppToastHost.showFailureToast(R.string.error_while_saving) })
    }
}

@Composable
internal fun StudyMenu(
    component: PickColorFromImageComponent,
    sheets: OutputSheets,
    chooseSource: () -> Unit,
    reset: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val editor = component.editor ?: return
    val study = component.tab == PickColorTab.STUDY && editor.study.samples.isNotEmpty()
    Box {
        GlassIconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.LineMore, stringResource(R.string.filter_more))
        }
        EnhancedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (study) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.share)) },
                    leadingIcon = { Icon(Icons.Outlined.LineShare, null) },
                    onClick = { open = false; sheets.run(component, Output.SHARE) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy)) },
                    leadingIcon = { Icon(Icons.Outlined.LineCopy, null) },
                    onClick = { open = false; sheets.run(component, Output.COPY) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(CoreR.string.text_studio_copy_all)) },
                    leadingIcon = { Icon(Icons.Outlined.LineColorTools, null) },
                    onClick = {
                        open = false
                        Clipboard.copy(editor.study.samples.joinToString("\n") { it.hex }, R.string.color_copied)
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.image_palette_save_all)) },
                    leadingIcon = { Icon(Icons.Outlined.LinePaletteTools, null) },
                    onClick = { open = false; sheets.palette = true }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(CoreR.string.theme_discard_dismiss)) },
                    leadingIcon = { Icon(Icons.Outlined.LineSingleEdit, null) },
                    onClick = { open = false; sheets.run(component, Output.EDIT) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.reset)) },
                    leadingIcon = { Icon(Icons.Outlined.LineRestartAlt, null) },
                    onClick = { open = false; reset() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.pick_image_alt)) },
                leadingIcon = { Icon(Icons.Outlined.LinePhotoLibrary, null) },
                onClick = { open = false; chooseSource() },
            )
        }
    }
}

@Composable
internal fun StudyOutput(component: PickColorFromImageComponent, editor: StudyEditor, sheets: OutputSheets) {
    if (sheets.palette) {
        AddToPaletteSheet(
            colors = editor.study.samples.map { it.argb },
            visible = true,
            onDismiss = { sheets.palette = false }
        )
    }
    if (sheets.zoom || sheets.export) {
        val study = editor.study
        val zoom = sheets.zoom
        val preview by produceState<Bitmap?>(null, editor, study, zoom) {
            value = withContext(Dispatchers.Default) {
                StudyRenderer(editor.source, study).render(if (zoom) 1080 else 512)
            }
        }
        if (zoom) {
            ZoomModalSheet(data = preview, visible = true, onDismiss = { sheets.zoom = false })
        } else {
            ExportOptions(component, editor, sheets, preview)
        }
    }
    sheets.edit?.let {
        ProcessImagesPreferenceSheet(
            uris = listOf(it), visible = true,
            onDismiss = { sheets.edit = null }, onNavigate = component.onNavigate
        )
    }
}

@Composable
private fun ExportOptions(
    component: PickColorFromImageComponent,
    editor: StudyEditor,
    sheets: OutputSheets,
    preview: Bitmap?,
) {
    var location by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) location = uri.toString()
    }
    val layout = remember(editor, editor.study) { StudyLayout(editor.source.image, editor.study) }
    val (w, h) = layout.outputSize(component.outputWidth)
    val sizes = remember(layout) { listOf(1080, 1440, 2160).distinctBy { layout.outputSize(it) } }
    ImageExportSheet(
        visible = true,
        config = component.config,
        capabilities = remember { ImageExportCapabilities(supportsSaveLocation = true) },
        summary = ImageExportSummary(width = w, height = h),
        estimateBitmap = preview,
        saveLocation = location?.toUri()?.lastPathSegment?.substringAfterLast(':'),
        onChooseSaveLocation = { launcher.launch(null) },
        onConfigChange = { component.config = it },
        onDismiss = { sheets.export = false },
        onSave = { sheets.export = false; sheets.run(component, Output.SAVE, location) },
        onShare = { sheets.export = false; sheets.run(component, Output.SHARE) },
        content = {
            if (sizes.size > 1) {
                Choices(R.string.image_export_output_size, sizes.first { layout.outputSize(it).first == w },
                    sizes, { component.outputWidth = it }) {
                    val size = layout.outputSize(it)
                    "${size.first} × ${size.second}"
                }
            }
        }
    )
}

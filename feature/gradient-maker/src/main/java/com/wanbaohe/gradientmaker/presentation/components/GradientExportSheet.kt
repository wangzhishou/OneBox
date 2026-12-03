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

package com.wanbaohe.gradientmaker.presentation.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportMetadataPolicy
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.export.ImageExportSection
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.gradientmaker.R
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent

@Composable
internal fun GradientExportSheet(
    visible: Boolean,
    component: GradientMakerComponent,
    onDismiss: () -> Unit,
    onSave: (oneTimeSaveLocationUri: String?) -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onContinueEdit: () -> Unit,
) {
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            saveLocationUri = uri.toString()
        }
    }

    val config = ImageExportConfig(
        format = component.imageFormat,
        quality = component.exportQuality,
        metadataPolicy = if (component.keepExif) {
            ImageExportMetadataPolicy.KeepAll
        } else {
            ImageExportMetadataPolicy.RemoveAll
        },
    )

    val capabilities = ImageExportCapabilities(
        formats = ImageFormat.entries,
        supportsSaveLocation = true,
        respectOverwriteLock = component.hasOverlayImage,
        metadataPolicies = if (component.hasOverlayImage) {
            listOf(
                ImageExportMetadataPolicy.RemoveAll,
                ImageExportMetadataPolicy.KeepAll,
            )
        } else {
            emptyList()
        },
    )

    val summary = ImageExportSummary(
        itemCount = if (component.hasOverlayImage) component.uris.size.coerceAtLeast(1) else 1,
        width = if (component.hasOverlayImage) null else component.gradientSize.width.takeIf { it > 0 },
        height = if (component.hasOverlayImage) null else component.gradientSize.height.takeIf { it > 0 },
    )

    val canExport = !component.isSaving && (component.isMeshMode || component.brush != null)

    ImageExportSheet(
        visible = visible,
        config = config,
        capabilities = capabilities,
        summary = summary,
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = component::updateExportConfig,
        onDismiss = onDismiss,
        onSave = {
            onDismiss()
            onSave(saveLocationUri)
        },
        onShare = {
            onDismiss()
            onShare()
        },
        saveEnabled = canExport,
        shareEnabled = canExport,
        content = {
            ImageExportSection(title = stringResource(R.string.gm_quick_actions)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    EnhancedChip(
                        selected = false,
                        onClick = {
                            onDismiss()
                            onCopy()
                        },
                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(stringResource(CoreRes.string.copy))
                            }
                        },
                    )
                    EnhancedChip(
                        selected = false,
                        onClick = {
                            onDismiss()
                            onContinueEdit()
                        },
                        selectedColor = MaterialTheme.colorScheme.primaryContainer,
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineAutoFix,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(stringResource(R.string.gm_send_to_other_tool))
                            }
                        },
                    )
                }
            }
        },
    )
}

/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.router

import android.net.Uri
import androidx.compose.foundation.background
import androidx.core.net.toUri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as LazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.database.recent_access.entity.RecentAccessEntity
import com.wanbaohe.com.string.TimeFormatter
import com.shifenmiao.model.activity.ActivityLogEntry
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.flatGlassContainer
import org.json.JSONObject
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDescription
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapVert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentCut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDraw
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMergeType
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNumbers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnlock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotate90
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWatermarking
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge


@Composable
internal fun PdfPickerLandingScreen(
    onPick: (Screen.PdfTools.Type) -> Unit,
    onGoBack: () -> Unit,
    recentDocs: List<ActivityLogEntry> = emptyList(),
    recentPdfs: List<RecentAccessEntity> = emptyList(),
    onRecordAccess: (Uri) -> Unit = {},
) {
    val pdfPreviewPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Preview(uri))
        }
    )
    val pdfToImagesPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.PdfToImages(uri))
        }
    )
    val choosePhotosTitle = stringResource(R.string.choose_photos)
    val imagesToPdfPicker = rememberImagePicker(
        picker = Picker.Multiple,
        title = choosePhotosTitle,
        onSuccess = { uris: List<Uri> ->
            if (uris.isNotEmpty()) onPick(Screen.PdfTools.Type.ImagesToPdf(uris))
        }
    )
    val mergePdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uris: List<Uri> ->
            uris.forEach(onRecordAccess)
            onPick(Screen.PdfTools.Type.Merge(uris))
        }
    )
    val splitPdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Split(uri))
        }
    )
    val compressPdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Compress(uri))
        }
    )
    val rotatePdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Rotate(uri))
        }
    )
    val removePagesPdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.RemovePages(uri))
        }
    )
    val rearrangePdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Rearrange(uri))
        }
    )
    val protectPdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Protect(uri))
        }
    )
    val unlockPdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Unlock(uri))
        }
    )
    val pageNumbersPdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.PageNumbers(uri))
        }
    )
    val watermarkPdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Watermark(uri))
        }
    )
    val signaturePdfPicker = rememberFilePicker(
        mimeType = MimeType.Pdf,
        onSuccess = { uri: Uri ->
            onRecordAccess(uri)
            onPick(Screen.PdfTools.Type.Signature(uri))
        }
    )

    val tools = remember {
        listOf(
            PdfToolEntry(
                titleRes = R.string.merge_pdf,
                subtitleRes = R.string.merge_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMergeType,
                launcher = { mergePdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.split_pdf,
                subtitleRes = R.string.split_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContentCut,
                launcher = { splitPdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.compress_pdf,
                subtitleRes = R.string.compress_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompress,
                launcher = { compressPdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.rotate_pdf,
                subtitleRes = R.string.rotate_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRotate90,
                launcher = { rotatePdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.remove_pages_pdf,
                subtitleRes = R.string.remove_pages_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                launcher = { removePagesPdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.rearrange_pdf,
                subtitleRes = R.string.rearrange_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwapVert,
                launcher = { rearrangePdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.protect_pdf,
                subtitleRes = R.string.protect_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                launcher = { protectPdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.unlock_pdf,
                subtitleRes = R.string.unlock_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUnlock,
                launcher = { unlockPdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.page_numbers,
                subtitleRes = R.string.page_numbers_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNumbers,
                launcher = { pageNumbersPdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.watermark_pdf,
                subtitleRes = R.string.watermark_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWatermarking,
                launcher = { watermarkPdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.signature,
                subtitleRes = R.string.signature_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDraw,
                launcher = { signaturePdfPicker.pickFile() }
            ),
            PdfToolEntry(
                titleRes = R.string.images_to_pdf,
                subtitleRes = R.string.images_to_pdf_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImage,
                launcher = { imagesToPdfPicker.pickImage() }
            ),
            PdfToolEntry(
                titleRes = R.string.pdf_to_images,
                subtitleRes = R.string.pdf_to_images_sub,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdf,
                launcher = { pdfToImagesPicker.pickFile() }
            ),
        )
    }

    BaseScreen(
        title = stringResource(R.string.pdf_tools),
        onGoBack = onGoBack,
    ) {
        LazyVerticalGrid(
            // 窄屏单列、宽屏才分列，避免方卡把标题和说明截成省略号。
            columns = GridCells.Adaptive(minSize = 280.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        ) {
            item(
                span = { GridItemSpan(maxLineSpan) },
                contentType = "preview",
            ) {
                ImportDocumentCard(
                    onClick = pdfPreviewPicker::pickFile,
                    recentPdfs = recentPdfs,
                    onRecentPdfClick = { uri ->
                        onRecordAccess(uri)
                        onPick(Screen.PdfTools.Type.Preview(uri))
                    },
                )
            }

            if (recentDocs.isNotEmpty()) {
                item(
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "recent",
                ) {
                    RecentDocumentsSection(
                        recentDocs = recentDocs,
                        onDocumentClick = { uri ->
                            onRecordAccess(uri)
                            onPick(Screen.PdfTools.Type.Preview(uri))
                        },
                    )
                }
            }

            itemsIndexed(
                items = tools,
                key = { _, entry -> entry.titleRes },
                contentType = { _, _ -> "pdf-tool" },
            ) { _, entry ->
                ToolCard(
                    title = stringResource(entry.titleRes),
                    subtitle = stringResource(entry.subtitleRes),
                    icon = entry.icon,
                    onClick = entry.launcher,
                )
            }
        }
    }
}

private data class PdfToolEntry(
    val titleRes: Int,
    val subtitleRes: Int,
    val icon: ImageVector,
    val launcher: () -> Unit,
)

@Composable
private fun RecentDocumentsSection(
    recentDocs: List<ActivityLogEntry>,
    onDocumentClick: (Uri) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.recent_documents),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LazyRowItems(
                items = recentDocs,
                key = { it.id },
            ) { doc ->
                RecentDocCard(
                    entry = doc,
                    onClick = {
                        val payload = runCatching { JSONObject(doc.payload) }.getOrNull()
                        val fileUri = payload?.optString("fileUri")
                        if (!fileUri.isNullOrEmpty()) {
                            onDocumentClick(fileUri.toUri())
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ImportDocumentCard(
    onClick: () -> Unit,
    recentPdfs: List<RecentAccessEntity>,
    onRecentPdfClick: (Uri) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .flatGlassContainer(
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                resultPadding = 0.dp,
                style = GlassStyle.Medium,
            )
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDescription,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.preview_pdf),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.preview_pdf_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (recentPdfs.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.recent_pdfs),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyRowItems(
                    items = recentPdfs,
                    key = { it.uri },
                ) { entity ->
                    RecentPdfChip(
                        name = entity.displayName,
                        onClick = { onRecentPdfClick(entity.uri.toUri()) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentPdfChip(
    name: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .width(156.dp)
            .height(48.dp)
            .flatGlassContainer(
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                resultPadding = 0.dp,
                style = GlassStyle.Thick,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdf,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun ToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .flatGlassContainer(
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                style = GlassStyle.Regular,
            )
            .defaultMinSize(minHeight = 84.dp)
            .clickable(onClick = onClick)
            .padding(
                horizontal = OneBoxDesignSystem.listItemHorizontalPadding,
                vertical = OneBoxDesignSystem.itemSpacing,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
    ) {
        OneBoxLeadingIconBadge(icon = icon)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RecentDocCard(
    entry: ActivityLogEntry,
    onClick: () -> Unit,
) {
    val fileName = remember(entry) {
        runCatching {
            JSONObject(entry.payload).optString("fileName").takeIf { it.isNotEmpty() }
        }.getOrNull() ?: entry.title
    }
    val timeAgo = TimeFormatter.formatRelativeTime(entry.createdAt)

    Column(
        modifier = Modifier
            .width(176.dp)
            .height(124.dp)
            .flatGlassContainer(
                shape = ThemeCorners(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                style = GlassStyle.Regular,
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdf,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = timeAgo,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as LazyRowItems
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.database.recent_access.entity.RecentAccessEntity
import com.shifenmiao.model.activity.ActivityLogEntry
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentCut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDraw
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMergeType
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNumbers
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotate90
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapVert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnlock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWatermarking
import com.wanbaohe.com.string.TimeFormatter
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge
import com.wanbaohe.pdftools.audio.PaperFlipSound
import com.wanbaohe.pdftools.audio.PaperFlipSoundHost
import com.wanbaohe.pdftools.ui.PaperStackHeroVisual
import org.json.JSONObject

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

    val groups = remember {
        listOf(
            PdfToolGroup(
                key = "merge_split",
                titleRes = R.string.ui_pdf_stage_group_merge_split,
                entries = listOf(
                    PdfToolEntry(
                        titleRes = R.string.merge_pdf,
                        subtitleRes = R.string.merge_pdf_sub,
                        icon = Icons.Outlined.LineMergeType,
                        launcher = { mergePdfPicker.pickFile() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.split_pdf,
                        subtitleRes = R.string.split_pdf_sub,
                        icon = Icons.Outlined.LineContentCut,
                        launcher = { splitPdfPicker.pickFile() }
                    ),
                ),
            ),
            PdfToolGroup(
                key = "page_layout",
                titleRes = R.string.ui_pdf_stage_group_page_layout,
                entries = listOf(
                    PdfToolEntry(
                        titleRes = R.string.rotate_pdf,
                        subtitleRes = R.string.rotate_pdf_sub,
                        icon = Icons.Outlined.LineRotate90,
                        launcher = { rotatePdfPicker.pickFile() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.rearrange_pdf,
                        subtitleRes = R.string.rearrange_pdf_sub,
                        icon = Icons.Outlined.LineSwapVert,
                        launcher = { rearrangePdfPicker.pickFile() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.remove_pages_pdf,
                        subtitleRes = R.string.remove_pages_pdf_sub,
                        icon = Icons.Outlined.LineDeleteOutline,
                        launcher = { removePagesPdfPicker.pickFile() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.page_numbers,
                        subtitleRes = R.string.page_numbers_sub,
                        icon = Icons.Outlined.LineNumbers,
                        launcher = { pageNumbersPdfPicker.pickFile() }
                    ),
                ),
            ),
            PdfToolGroup(
                key = "security_signature",
                titleRes = R.string.ui_pdf_stage_group_security_signature,
                entries = listOf(
                    PdfToolEntry(
                        titleRes = R.string.protect_pdf,
                        subtitleRes = R.string.protect_pdf_sub,
                        icon = Icons.Outlined.LineLock,
                        launcher = { protectPdfPicker.pickFile() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.unlock_pdf,
                        subtitleRes = R.string.unlock_pdf_sub,
                        icon = Icons.Outlined.LineUnlock,
                        launcher = { unlockPdfPicker.pickFile() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.signature,
                        subtitleRes = R.string.signature_sub,
                        icon = Icons.Outlined.LineDraw,
                        launcher = { signaturePdfPicker.pickFile() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.watermark_pdf,
                        subtitleRes = R.string.watermark_pdf_sub,
                        icon = Icons.Outlined.LineWatermarking,
                        launcher = { watermarkPdfPicker.pickFile() }
                    ),
                ),
            ),
            PdfToolGroup(
                key = "convert_export",
                titleRes = R.string.ui_pdf_stage_group_convert_export,
                entries = listOf(
                    PdfToolEntry(
                        titleRes = R.string.compress_pdf,
                        subtitleRes = R.string.compress_pdf_sub,
                        icon = Icons.Outlined.LineCompress,
                        launcher = { compressPdfPicker.pickFile() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.images_to_pdf,
                        subtitleRes = R.string.images_to_pdf_sub,
                        icon = Icons.Outlined.LineImage,
                        launcher = { imagesToPdfPicker.pickImage() }
                    ),
                    PdfToolEntry(
                        titleRes = R.string.pdf_to_images,
                        subtitleRes = R.string.pdf_to_images_sub,
                        icon = Icons.Outlined.LinePdf,
                        launcher = { pdfToImagesPicker.pickFile() }
                    ),
                ),
            ),
        )
    }

    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    PaperFlipSoundHost(enabled = soundEnabled)

    val soundDescription = stringResource(R.string.ui_pdf_stage_paper_sound)
    val navBottom = with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }

    BaseScreen(
        title = stringResource(R.string.pdf_tools),
        onGoBack = onGoBack,
        showNavigationBarsPadding = false,
        actions = {
            GlassIconButton(
                onClick = {
                    soundEnabled = !soundEnabled
                    PaperFlipSound.enabled = soundEnabled
                    if (soundEnabled) PaperFlipSound.play()
                }
            ) {
                Icon(
                    imageVector = if (soundEnabled) {
                        Icons.Outlined.LineVolumeUp
                    } else {
                        Icons.Outlined.LineVolumeOff
                    },
                    contentDescription = soundDescription,
                )
            }
        },
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
        ) {
            val columns = when {
                maxWidth < 600.dp -> 2
                maxWidth <= 840.dp -> 3
                else -> 4
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 10.dp,
                    bottom = navBottom + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(
                    key = "pdf_paper_hero",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "hero",
                ) {
                    PaperImportHeroCard(
                        onPickPdf = {
                            PaperFlipSound.play()
                            pdfPreviewPicker.pickFile()
                        },
                        recentPdfs = recentPdfs,
                        onRecentPdfClick = { uri ->
                            onRecordAccess(uri)
                            onPick(Screen.PdfTools.Type.Preview(uri))
                        },
                    )
                }

                if (recentDocs.isNotEmpty()) {
                    item(
                        key = "recent_activity_docs",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "recent_docs",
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

                groups.forEach { group ->
                    item(
                        key = "group_header_${group.key}",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "group_header",
                    ) {
                        Text(
                            text = stringResource(group.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    items(
                        items = group.entries,
                        key = { it.titleRes },
                        contentType = { "pdf_tool_card" },
                    ) { entry ->
                        ToolCard(
                            title = stringResource(entry.titleRes),
                            subtitle = stringResource(entry.subtitleRes),
                            icon = entry.icon,
                            onClick = entry.launcher,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

private data class PdfToolGroup(
    val key: String,
    val titleRes: Int,
    val entries: List<PdfToolEntry>,
)

private data class PdfToolEntry(
    val titleRes: Int,
    val subtitleRes: Int,
    val icon: ImageVector,
    val launcher: () -> Unit,
)

@Composable
private fun PaperImportHeroCard(
    onPickPdf: () -> Unit,
    recentPdfs: List<RecentAccessEntity>,
    onRecentPdfClick: (Uri) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var introSettled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { introSettled = true }

    val fanProgress by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.35f
            introSettled -> 1f
            else -> 0.35f
        },
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 250f),
        label = "paperHeroFan",
    )

    GlassSurface(
        onClick = onPickPdf,
        interactionSource = interactionSource,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val compact = maxWidth < 380.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
                ) {
                    PaperStackHeroVisual(
                        modifier = Modifier.size(
                            width = if (compact) 118.dp else 150.dp,
                            height = if (compact) 102.dp else 126.dp,
                        ),
                        fanProgress = { fanProgress },
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.preview_pdf),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.preview_pdf_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .glassBackground(
                                    style = GlassStyle.Thick,
                                    shape = ShapeDefaults.circle,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    borderWidth = 0.dp,
                                )
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineFileOpen,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.pick_file),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (recentPdfs.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.recent_pdfs),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LazyRowItems(
                        items = recentPdfs,
                        key = { it.uri },
                        contentType = { "recent_pdf_chip" },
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
}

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
        Spacer(Modifier.height(10.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LazyRowItems(
                items = recentDocs,
                key = { it.id },
                contentType = { "recent_doc_card" },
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
private fun RecentPdfChip(
    name: String,
    onClick: () -> Unit,
) {
    GlassSurface(
        onClick = onClick,
        shape = ShapeDefaults.circle,
        color = MaterialTheme.colorScheme.surfaceContainer,
        style = GlassStyle.Thick,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .width(156.dp)
                .height(44.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LinePdf,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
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
}

@Composable
private fun ToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 124.dp),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OneBoxLeadingIconBadge(icon = icon)
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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

    GlassSurface(
        onClick = onClick,
        modifier = Modifier
            .width(176.dp)
            .height(124.dp),
        shape = ThemeCorners(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .glassBackground(
                        style = GlassStyle.Thick,
                        shape = ShapeDefaults.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LinePdf,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

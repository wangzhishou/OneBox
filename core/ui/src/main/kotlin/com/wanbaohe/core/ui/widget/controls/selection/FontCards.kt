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

package com.wanbaohe.core.ui.widget.controls.selection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioChecked
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioUnchecked
import com.t8rin.imagetoolbox.core.settings.presentation.model.UiFontFamily
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.settings.domain.model.DownloadableFont
import com.wanbaohe.core.settings.domain.model.displayName
import com.wanbaohe.core.ui.theme.ProvideTypography
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import kotlin.math.roundToInt

@Composable
internal fun LocalFontCard(
    entry: FontPickerEntry.Local,
    onFontSelected: (UiFontFamily) -> Unit,
    onRemoveFont: (UiFontFamily.Custom) -> Unit,
) {
    val font = entry.font
    val selected = LocalSettingsState.current.font == font
    ProvideTypography(font) {
        FontCardSurface(
            title = font.name ?: stringResource(R.string.system),
            selected = selected,
            onClick = { onFontSelected(font) },
            trailing = {
                if (entry.removable && font is UiFontFamily.Custom) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { onRemoveFont(font) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    FontSelectionIcon(selected)
                }
            },
            preview = {
                Text(
                    text = stringResource(R.string.font_preview_text) + "\n" +
                        stringResource(R.string.alphabet_and_numbers),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

@Composable
internal fun DownloadableFontCard(
    font: DownloadableFont,
    state: FontDownloadUiState,
    onFontSelected: (UiFontFamily) -> Unit,
    onStartDownload: () -> Unit,
) {
    val context = LocalContext.current
    val settingsFont = LocalSettingsState.current.font
    val downloadedFile = (state as? FontDownloadUiState.Downloaded)?.file
    val selected = downloadedFile != null &&
        (settingsFont as? UiFontFamily.Custom)?.filePath == downloadedFile.path
    val displayName = font.displayName(context)
    val selectFont: () -> Unit = {
        if (downloadedFile != null) {
            onFontSelected(UiFontFamily.Custom(displayName, downloadedFile.path))
        }
    }
    val card = @Composable {
        FontCardSurface(
            title = displayName,
            selected = selected,
            onClick = when (state) {
                is FontDownloadUiState.Downloaded -> selectFont
                FontDownloadUiState.NotDownloaded -> onStartDownload
                is FontDownloadUiState.Downloading -> null
            },
            trailing = { FontDownloadStateIcon(state, selected) },
            preview = {
                FontPreview(
                    font = font,
                    fallbackText = font.previewText ?: stringResource(R.string.font_preview_text),
                )
            },
            metadata = fontMetadata(font),
        )
    }

    if (downloadedFile != null) {
        ProvideTypography(UiFontFamily.Custom(displayName, downloadedFile.path)) { card() }
    } else {
        card()
    }
}

@Composable
private fun FontCardSurface(
    title: String,
    selected: Boolean,
    onClick: (() -> Unit)?,
    trailing: @Composable () -> Unit,
    preview: @Composable () -> Unit,
    metadata: String? = null,
) {
    GlassCard(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 116.dp),
        shape = ShapeDefaults.default,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        style = if (selected) GlassStyle.Medium else GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                trailing()
            }
            preview()
            if (!metadata.isNullOrBlank()) {
                Text(
                    text = metadata,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FontPreview(
    font: DownloadableFont,
    fallbackText: String,
) {
    val imageUrl = font.previewImageUrl
    if (imageUrl == null) {
        FontPreviewText(fallbackText)
        return
    }

    val context = LocalContext.current
    val request = remember(imageUrl) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .size(512, 256)
            .crossfade(true)
            .build()
    }
    SubcomposeAsyncImage(
        model = request,
        contentDescription = font.displayName(context),
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(ShapeDefaults.small),
        loading = { FontPreviewText(fallbackText) },
        error = { FontPreviewText(fallbackText) },
    )
}

@Composable
private fun FontPreviewText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FontSelectionIcon(selected: Boolean) {
    Icon(
        imageVector = if (selected) {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRadioChecked
        } else {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRadioUnchecked
        },
        contentDescription = null,
        tint = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(22.dp),
    )
}

@Composable
private fun FontDownloadStateIcon(
    state: FontDownloadUiState,
    selected: Boolean,
) {
    when (state) {
        is FontDownloadUiState.Downloading -> {
            if (state.progress > 0f) {
                Text(
                    text = "${(state.progress * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
            }
        }

        is FontDownloadUiState.Downloaded -> FontSelectionIcon(selected)
        FontDownloadUiState.NotDownloaded -> Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudDownload,
            contentDescription = stringResource(R.string.font_download),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun fontMetadata(font: DownloadableFont): String? {
    val size = font.approxSizeMb?.let { sizeMb ->
        val value = if (sizeMb < 1f) "<1" else sizeMb.roundToInt().toString()
        "$value MB"
    }
    return listOfNotNull(font.badge, size)
        .takeIf { it.isNotEmpty() }
        ?.joinToString(" · ")
}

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

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.FileExport
import com.t8rin.imagetoolbox.core.resources.icons.FileImport
import com.t8rin.imagetoolbox.core.settings.presentation.model.UiFontFamily
import com.wanbaohe.core.settings.domain.model.DownloadableFont
import com.wanbaohe.core.settings.domain.model.displayName
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.preferences.PreferenceItemDefaults
import com.wanbaohe.core.ui.widget.preferences.PreferenceRow
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

private const val FILTER_ALL = "all"
private const val FILTER_SYSTEM = "system"
private const val FILTER_IMPORTED = "imported"

internal sealed interface FontPickerEntry {
    val key: String

    data class Local(
        val font: UiFontFamily,
        val removable: Boolean,
    ) : FontPickerEntry {
        override val key: String
            get() = when (font) {
                is UiFontFamily.Custom -> "imported_${font.filePath}"
                UiFontFamily.Montserrat -> "system_montserrat"
                UiFontFamily.System -> "system_default"
            }
    }

    data class Remote(val font: DownloadableFont) : FontPickerEntry {
        override val key: String = "downloadable_${font.id}"
    }
}

private data class FontFilter(
    val id: String,
    val label: String,
)

@Composable
fun FontPickerContent(
    onFontSelected: (UiFontFamily) -> Unit,
    onAddFont: (Uri) -> Unit,
    onRemoveFont: (UiFontFamily.Custom) -> Unit,
    onExportFonts: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(OneBoxDesignSystem.screenPadding),
    showManagementActions: Boolean = true,
) {
    val context = LocalContext.current
    val fontCatalog = rememberFontCatalog()
    val snapshot = rememberFontCatalogSnapshot(fontCatalog)
    val downloadController = rememberFontDownloadController(fontCatalog, snapshot) { font, file ->
        onFontSelected(
            UiFontFamily.Custom(
                name = font.displayName(context),
                filePath = file.path,
            )
        )
    }

    val defaultEntries = remember {
        listOf(UiFontFamily.System) + UiFontFamily.defaultEntries.filter { it != UiFontFamily.System }
    }
    val customEntries = UiFontFamily.customEntries
    val allEntries = remember(customEntries, snapshot.fonts) {
        buildList {
            defaultEntries.forEach { add(FontPickerEntry.Local(it, removable = false)) }
            snapshot.fonts.forEach { add(FontPickerEntry.Remote(it)) }
            customEntries.forEach { add(FontPickerEntry.Local(it, removable = true)) }
        }
    }

    val filters = buildList {
        add(FontFilter(FILTER_ALL, stringResource(R.string.font_filter_all) + " (${allEntries.size})"))
        add(FontFilter(FILTER_SYSTEM, stringResource(R.string.system)))
        if (customEntries.isNotEmpty()) {
            add(FontFilter(FILTER_IMPORTED, stringResource(R.string.imported_fonts)))
        }
        snapshot.categories.forEach { category ->
            val count = snapshot.fonts.count { category.id in it.categoryIds }
            if (count > 0) add(FontFilter(category.id, category.displayName(context)))
        }
    }

    var selectedFilter by rememberSaveable { mutableStateOf(FILTER_ALL) }
    LaunchedEffect(filters) {
        if (filters.none { it.id == selectedFilter }) selectedFilter = FILTER_ALL
    }
    val filteredEntries = remember(allEntries, selectedFilter) {
        if (selectedFilter == FILTER_ALL) {
            allEntries
        } else {
            allEntries.filter { entry ->
                when (entry) {
                    is FontPickerEntry.Local -> when (selectedFilter) {
                        FILTER_SYSTEM -> !entry.removable
                        FILTER_IMPORTED -> entry.removable
                        else -> false
                    }

                    is FontPickerEntry.Remote -> selectedFilter in entry.font.categoryIds
                }
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(156.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
    ) {
        if (showManagementActions) {
            item(
                key = "font_management_actions",
                contentType = "management_actions",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                FontManagementActions(
                    canExport = customEntries.isNotEmpty(),
                    onAddFont = onAddFont,
                    onExportFonts = onExportFonts,
                )
            }
        }

        item(
            key = "font_filters",
            contentType = "filters",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            FontFilterRow(
                filters = filters,
                selectedFilter = selectedFilter,
                onFilterSelected = { selectedFilter = it },
            )
        }

        items(
            items = filteredEntries,
            key = { it.key },
            contentType = {
                when (it) {
                    is FontPickerEntry.Local -> "local_font"
                    is FontPickerEntry.Remote -> "downloadable_font"
                }
            },
        ) { entry ->
            when (entry) {
                is FontPickerEntry.Local -> LocalFontCard(
                    entry = entry,
                    onFontSelected = onFontSelected,
                    onRemoveFont = onRemoveFont,
                )

                is FontPickerEntry.Remote -> DownloadableFontCard(
                    font = entry.font,
                    state = downloadController.states[entry.font.id]
                        ?: FontDownloadUiState.NotDownloaded,
                    onFontSelected = onFontSelected,
                    onStartDownload = { downloadController.startDownload(entry.font) },
                )
            }
        }
    }
}

@Composable
private fun FontManagementActions(
    canExport: Boolean,
    onAddFont: (Uri) -> Unit,
    onExportFonts: () -> Unit,
) {
    val pickFileLauncher = rememberFilePicker(
        mimeType = MimeType.Font,
        onSuccess = onAddFont,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
    ) {
        PreferenceRow(
            title = stringResource(R.string.import_font),
            onClick = pickFileLauncher::pickFile,
            shape = ShapeDefaults.start,
            titleFontStyle = PreferenceItemDefaults.TitleFontStyleCentered,
            startIcon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.FileImport,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .weight(1f)
                .height(76.dp),
        )
        PreferenceRow(
            title = stringResource(R.string.export_fonts),
            onClick = onExportFonts,
            shape = ShapeDefaults.end,
            enabled = canExport,
            startIcon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.FileExport,
            color = if (canExport) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            titleFontStyle = PreferenceItemDefaults.TitleFontStyleCentered,
            modifier = Modifier
                .weight(1f)
                .height(76.dp),
        )
    }
}

@Composable
private fun FontFilterRow(
    filters: List<FontFilter>,
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
    ) {
        items(filters.size, key = { filters[it].id }) { index ->
            val filter = filters[index]
            GlassFilterChip(
                selected = filter.id == selectedFilter,
                onClick = { onFilterSelected(filter.id) },
                label = {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

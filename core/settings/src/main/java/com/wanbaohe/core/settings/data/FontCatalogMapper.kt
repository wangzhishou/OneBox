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

package com.wanbaohe.core.settings.data

import com.shifenmiao.model.remote.FontCatalogDto
import com.shifenmiao.model.remote.FontCategoryDto
import com.shifenmiao.model.remote.FontDto
import com.wanbaohe.core.settings.domain.model.DownloadableFont
import com.wanbaohe.core.settings.domain.model.DownloadableFonts
import com.wanbaohe.core.settings.domain.model.DownloadableFonts.urlsForCurrentFlavor
import com.wanbaohe.core.settings.domain.model.FontCatalogSnapshot
import com.wanbaohe.core.settings.domain.model.FontCategory
import java.io.File
import java.util.Locale

internal object FontCatalogMapper {

    fun builtIn(): FontCatalogSnapshot = FontCatalogSnapshot(
        fonts = DownloadableFonts.all.map { font ->
            font.copy(urls = with(DownloadableFonts) { font.urlsForCurrentFlavor() })
        },
        categories = DownloadableFonts.categories,
    )

    fun remote(catalog: FontCatalogDto): FontCatalogSnapshot = FontCatalogSnapshot(
        fonts = catalog.fonts.mapNotNull { it.toDomain() }.sortedBy { it.order },
        categories = catalog.categories.mapNotNull { it.toDomain() }.sortedBy { it.order },
    )

    private fun FontDto.toDomain(): DownloadableFont? {
        val fontId = id.trim().takeIf { it.isNotEmpty() } ?: return null
        val displayName = name.trim().takeIf { it.isNotEmpty() } ?: return null
        val localFileName = fileName.trim()
        if (!localFileName.isValidFontFileName()) return null
        val urls = downloadUrls.mapNotNull { url ->
            url.trim().takeIf { it.isRemoteUrl() }
        }.distinct()
        if (urls.isEmpty()) return null

        return DownloadableFont(
            id = fontId,
            urls = urls,
            fileName = localFileName,
            approxSizeMb = fileSizeBytes.takeIf { it > 0 }?.let { it / 1048576f },
            name = displayName,
            subtitle = subtitle.nonBlank(),
            previewText = previewText.nonBlank(),
            previewImageUrl = previewImageUrl?.trim()?.takeIf { it.isRemoteUrl() },
            badge = badge.nonBlank(),
            categoryIds = categoryIds.mapNotNull { it.nonBlank() }.distinct(),
            order = order,
            sha256 = sha256?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.matches(SHA_256_REGEX) },
        )
    }

    private fun FontCategoryDto.toDomain(): FontCategory? {
        val categoryId = id.trim().takeIf { it.isNotEmpty() } ?: return null
        val displayName = name.trim().takeIf { it.isNotEmpty() } ?: return null
        return FontCategory(
            id = categoryId,
            name = displayName,
            order = order,
        )
    }

    private fun String?.nonBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun String.isValidFontFileName(): Boolean {
        val extension = substringAfterLast('.', "").lowercase(Locale.ROOT)
        return isNotBlank() &&
            !contains('\\') &&
            File(this).name == this &&
            extension in setOf("ttf", "otf")
    }

    private fun String.isRemoteUrl(): Boolean =
        startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)

    private val SHA_256_REGEX = Regex("^[0-9a-f]{64}$")
}

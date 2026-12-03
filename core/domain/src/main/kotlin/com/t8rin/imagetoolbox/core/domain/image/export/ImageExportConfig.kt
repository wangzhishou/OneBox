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

package com.t8rin.imagetoolbox.core.domain.image.export

import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.Quality

data class ImageExportConfig(
    val format: ImageFormat = ImageFormat.Jpg,
    val quality: Int = 90,
    val pngLossyMaxColors: Int = 512,
    val tiffCompressionScheme: Int = 5,
    val resolution: ImageExportResolution = ImageExportResolution.Original,
    val customWidth: Int = 0,
    val customHeight: Int = 0,
    val compressionControl: ImageExportCompressionControl = ImageExportCompressionControl.Quality,
    val maxFileSizeBytes: Long? = null,
    val metadataPolicy: ImageExportMetadataPolicy = ImageExportMetadataPolicy.RemoveAll,
    val backgroundColor: Int = -1,
)

enum class ImageExportResolution {
    Original, Half, Quarter, Custom
}

enum class ImageExportCompressionControl {
    Quality, TargetFileSize
}

enum class ImageExportMetadataPolicy {
    RemoveAll, KeepWithoutLocation, KeepAll
}

data class ImageExportCapabilities(
    val formats: List<ImageFormat> = listOf(
        ImageFormat.Jpg,
        ImageFormat.Png.Lossless,
        ImageFormat.Webp.Lossy,
    ),
    val supportsResize: Boolean = false,
    val supportsTargetFileSize: Boolean = false,
    val supportsSaveLocation: Boolean = false,
    val supportsSharing: Boolean = true,
    val supportsBackgroundColor: Boolean = false,
    val metadataPolicies: List<ImageExportMetadataPolicy> = emptyList(),
    val respectOverwriteLock: Boolean = false,
)

data class ImageExportSummary(
    val itemCount: Int = 1,
    val width: Int? = null,
    val height: Int? = null,
    val sourceSizeBytes: Long? = null,
)

fun imageExportConfigOf(
    format: ImageFormat,
    quality: Quality = Quality.Base(90),
    keepExif: Boolean = false,
): ImageExportConfig {
    val pngLossy = quality as? Quality.PngLossy
    val tiff = quality as? Quality.Tiff
    return ImageExportConfig(
        format = format,
        quality = when (format) {
            is ImageFormat.Png.Lossy -> pngLossy?.compressionLevel ?: Quality.PngLossy().compressionLevel
            is ImageFormat.Tif, is ImageFormat.Tiff -> tiff?.compressionScheme ?: Quality.Tiff().compressionScheme
            else -> quality.qualityValue
        },
        pngLossyMaxColors = pngLossy?.maxColors ?: Quality.PngLossy().maxColors,
        tiffCompressionScheme = tiff?.compressionScheme ?: Quality.Tiff().compressionScheme,
        metadataPolicy = if (keepExif && format.canWriteExif) {
            ImageExportMetadataPolicy.KeepAll
        } else {
            ImageExportMetadataPolicy.RemoveAll
        },
    )
}

fun ImageExportConfig.toQuality(): Quality = when (format) {
    is ImageFormat.Png.Lossy -> Quality.PngLossy(
        maxColors = pngLossyMaxColors,
        compressionLevel = quality,
    )
    is ImageFormat.Tif, is ImageFormat.Tiff -> Quality.Tiff(
        compressionScheme = tiffCompressionScheme,
    )
    else -> Quality.Base(quality)
}.coerceIn(format)

fun ImageFormat.isSmallRangeCompression(): Boolean =
    this is ImageFormat.Png.Lossy || this is ImageFormat.Tif || this is ImageFormat.Tiff

fun ImageExportConfig.withFormat(
    newFormat: ImageFormat,
    fallbackPercentageQuality: Int = 90,
): ImageExportConfig {
    val wasSmallRangeFormat = format.isSmallRangeCompression()
    val resolvedQuality = when (newFormat) {
        is ImageFormat.Png.Lossy -> if (format is ImageFormat.Png.Lossy) {
            quality.coerceIn(0..9)
        } else {
            Quality.PngLossy().compressionLevel
        }
        is ImageFormat.Tif, is ImageFormat.Tiff -> tiffCompressionScheme.coerceIn(0..9)
        else -> {
            val range = newFormat.compressionTypes.firstOrNull()?.compressionRange ?: 0..100
            val base = if (wasSmallRangeFormat) fallbackPercentageQuality else quality
            base.coerceIn(range)
        }
    }
    return copy(
        format = newFormat,
        quality = resolvedQuality,
        pngLossyMaxColors = pngLossyMaxColors.coerceIn(2..1024),
        tiffCompressionScheme = tiffCompressionScheme.coerceIn(0..9),
        metadataPolicy = if (newFormat.canWriteExif) {
            metadataPolicy
        } else {
            ImageExportMetadataPolicy.RemoveAll
        },
    )
}

fun ImageExportConfig.targetDimensions(
    sourceWidth: Int,
    sourceHeight: Int,
): Pair<Int, Int>? {
    if (sourceWidth <= 0 || sourceHeight <= 0) return null
    return when (resolution) {
        ImageExportResolution.Original -> sourceWidth to sourceHeight
        ImageExportResolution.Half -> (sourceWidth / 2).coerceAtLeast(1) to
            (sourceHeight / 2).coerceAtLeast(1)
        ImageExportResolution.Quarter -> (sourceWidth / 4).coerceAtLeast(1) to
            (sourceHeight / 4).coerceAtLeast(1)
        ImageExportResolution.Custom -> fitExportDimensions(
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            maxWidth = customWidth,
            maxHeight = customHeight,
        )
    }
}

private fun fitExportDimensions(
    sourceWidth: Int,
    sourceHeight: Int,
    maxWidth: Int,
    maxHeight: Int,
): Pair<Int, Int>? {
    if (maxWidth <= 0 || maxHeight <= 0) return null
    val scale = minOf(
        maxWidth.toDouble() / sourceWidth,
        maxHeight.toDouble() / sourceHeight,
    )
    return (sourceWidth * scale).toInt().coerceIn(1, maxWidth) to
        (sourceHeight * scale).toInt().coerceIn(1, maxHeight)
}

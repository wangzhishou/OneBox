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

package com.t8rin.imagetoolbox.core.data.image

import com.t8rin.exif.ExifInterface
import com.t8rin.imagetoolbox.core.domain.image.Metadata
import com.t8rin.imagetoolbox.core.domain.image.model.MetadataTag
import java.io.FileDescriptor

private class ExifInterfaceMetadata(
    private val exifInterface: ExifInterface
) : Metadata {

    // 显式删除过的标签：copyTo 只删这些，源里读不出来的标签不碰目标
    private val removed = mutableSetOf<MetadataTag>()

    override fun saveAttributes(): Metadata = apply {
        exifInterface.saveAttributes()
    }

    override fun getAttribute(
        tag: MetadataTag
    ): String? = exifInterface.getAttribute(tag.key)

    override fun setAttribute(
        tag: MetadataTag,
        value: String?
    ): Metadata = apply {
        exifInterface.setAttribute(tag.key, value)
        if (value == null) {
            removed += tag
        } else {
            removed -= tag
        }
    }

    override fun removedTags(): Set<MetadataTag> = removed

}

internal fun ExifInterface.toMetadata(): Metadata = ExifInterfaceMetadata(this)

internal fun FileDescriptor.toMetadata(): Metadata = ExifInterface(this).toMetadata()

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

package com.wanbaohe.profile.clearspace.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAppShortcut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraWatermark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentCut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDescription
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFont
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMemory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNetworkCell
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOcrDocument
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePoem
import com.t8rin.imagetoolbox.core.resources.icons.line.LineServerModels
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisualAutomation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineXiangqi
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.profile.clearspace.model.CacheBucket
import com.wanbaohe.profile.clearspace.model.CacheBucketKind

/** 已登记存储目录的语义图标；未登记的目录（用户可见相对路径）统一用文件夹。 */
internal fun storageItemIcon(directory: StorageDirectory): ImageVector = when (directory) {
    StorageDirectory.SPEECH_TEMP,
    StorageDirectory.TTS_CACHE,
    StorageDirectory.VOICE_STUDIO_AUDIO -> Icons.Outlined.LineMic
    StorageDirectory.IMAGE_CACHE -> Icons.Outlined.LineImage
    StorageDirectory.FONT_CATALOG_CACHE -> Icons.Outlined.LineFont
    StorageDirectory.LOGS -> Icons.Outlined.LineDescription
    StorageDirectory.SHARE_STAGING -> Icons.Outlined.LineShare
    StorageDirectory.TMP -> Icons.Outlined.LineFolder
    StorageDirectory.LLM_MODELS -> Icons.Outlined.LineServerModels
    StorageDirectory.LLM_INFERENCE_CACHE -> Icons.Outlined.LineMemory
    StorageDirectory.OCR_MODELS -> Icons.Outlined.LineOcrDocument
    StorageDirectory.CUTOUT_MODELS -> Icons.Outlined.LineContentCut
    StorageDirectory.BOARD_WEIGHTS -> Icons.Outlined.LineXiangqi
    StorageDirectory.XIANGQI_WEIGHTS -> Icons.Outlined.LineXiangqi
    StorageDirectory.DOWNLOADED_FONTS -> Icons.Outlined.LineFont
    StorageDirectory.TEXT_CARD_PAPERS -> Icons.Outlined.LineTextCard
    StorageDirectory.REMOTE_RESOURCES -> Icons.Outlined.LineCloudDownload
    StorageDirectory.POETRY_DATA -> Icons.Outlined.LinePoem
    StorageDirectory.UI_AUTOMATION_SCREENSHOTS -> Icons.Outlined.LineVisualAutomation
    else -> Icons.Outlined.LineFolder
}

/** 缓存分区图标；第三方 SDK 留下的裸目录按名称猜一个语义图标。 */
internal fun cacheBucketIcon(bucket: CacheBucket): ImageVector = when (bucket.kind) {
    CacheBucketKind.COIL -> Icons.Outlined.LineImage
    CacheBucketKind.WEBVIEW -> Icons.Outlined.LineOpenInBrowser
    CacheBucketKind.HTTP -> Icons.Outlined.LineNetworkCell
    CacheBucketKind.IMAGE_COMPRESSED -> Icons.Outlined.LineCompress
    CacheBucketKind.CAMERA_WATERMARK -> Icons.Outlined.LineCameraWatermark
    CacheBucketKind.UI_AUTOMATION -> Icons.Outlined.LineVisualAutomation
    CacheBucketKind.CODE_CACHE -> Icons.Outlined.LineCode
    CacheBucketKind.LOOSE_FILES -> Icons.Outlined.LineFile
    CacheBucketKind.OTHER -> otherBucketIcon(bucket.rawName.orEmpty())
}

private fun otherBucketIcon(rawName: String): ImageVector {
    val name = rawName.lowercase()
    return when {
        "audio" in name || "voice" in name || "tts" in name -> Icons.Outlined.LineMusicNote
        "network" in name || "http" in name || "okhttp" in name -> Icons.Outlined.LineNetworkCell
        "image" in name || "photo" in name || "coil" in name || "glide" in name -> Icons.Outlined.LineImage
        "temp" in name || "tmp" in name -> Icons.Outlined.LineFolder
        "web" in name -> Icons.Outlined.LineOpenInBrowser
        "pangle" in name || "sdk" in name -> Icons.Outlined.LineAppShortcut
        else -> Icons.Outlined.LineFolder
    }
}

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

package com.wanbaohe.file.browser.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.file.browser.model.FileBrowserState
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 最近访问网格项 — Grid 视图。
 *
 * 对齐 [FileGridItem] 的视觉风格：glassRegular 圆角卡片 + 居中大图标/缩略图 + 名称。
 * 图片文件显示 Coil 缩略图，文件夹/非图片文件显示图标。
 */
@Composable
fun RecentAccessGridItem(
    item: FileBrowserState.RecentItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFolder = item.accessType == "folder"
    val extension = item.uri.path?.substringAfterLast('.', "")?.lowercase().orEmpty()
    val isImage = !isFolder && extension in IMAGE_EXTENSIONS
    val isVideo = !isFolder && extension in VIDEO_EXTENSIONS

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassRegular(ThemeCorners(OneBoxDesignSystem.mediumRadius))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RecentAccessGridThumbnail(
            uri = item.uri,
            isFolder = isFolder,
            isImage = isImage,
            isVideo = isVideo,
            modifier = Modifier.size(72.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * 最近访问缩略图/图标 — Grid 视图尺寸。
 */
@Composable
private fun RecentAccessGridThumbnail(
    uri: Uri,
    isFolder: Boolean,
    isImage: Boolean,
    isVideo: Boolean,
    modifier: Modifier = Modifier
) {
    if (isImage || isVideo) {
        Box(
            modifier = modifier
                .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius)),
            contentAlignment = Alignment.Center
        ) {
            SubcomposeAsyncImage(
                model = uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    } else {
        val icon: ImageVector = if (isFolder) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder else Icons.AutoMirrored.Filled.InsertDriveFile
        // 文件图标与文件夹同一强调色；surfaceContainer 在浅色卡片上几乎看不见
        val tint = MaterialTheme.colorScheme.onPrimaryContainer
        Icon(
            imageVector = icon,
            contentDescription = if (isFolder) "文件夹" else "文件",
            tint = tint,
            modifier = modifier
        )
    }
}

private val IMAGE_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif"
)

private val VIDEO_EXTENSIONS = setOf(
    "mp4", "avi", "mkv", "mov", "wmv", "flv", "webm", "m4v", "3gp", "mpeg", "mpg"
)

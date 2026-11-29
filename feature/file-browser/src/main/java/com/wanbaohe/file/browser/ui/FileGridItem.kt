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

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.file.browser.R
import com.wanbaohe.file.browser.model.FileItem
import com.wanbaohe.file.browser.utils.FileIconProvider
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * Compact grid item for file/folder.
 */
@Composable
fun FileGridItem(
    item: FileItem,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val backgroundColor = when {
        item.isSelected -> MaterialTheme.colorScheme.secondaryContainer
        item.isHighlighted -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassRegular(ThemeCorners(OneBoxDesignSystem.mediumRadius), color = backgroundColor)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val icon: ImageVector = FileIconProvider.getIcon(
                isDirectory = item.isDirectory,
                extension = item.extension,
                mimeType = item.mimeType
            )

            // 文件图标与文件夹同一强调色；surfaceContainer 在浅色卡片上几乎看不见
            val tint = MaterialTheme.colorScheme.onPrimaryContainer

            val isImage = !item.isDirectory && (
                    item.mimeType?.startsWith("image/") == true || item.extension.lowercase() in setOf(
                        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif"
                    )
                    )

            val isVideo = !item.isDirectory && (
                    item.mimeType?.startsWith("video/") == true || item.extension.lowercase() in setOf(
                        "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "3gp"
                    )
                    )

            if (isImage || isVideo) {
                val context = LocalContext.current
                val thumbnailRequest = remember(context, item.uri) {
                    ImageRequest.Builder(context)
                        .data(item.uri)
                        .allowHardware(true)
                        .crossfade(true)
                        .size(216)
                        .build()
                }
                // Thumbnail: keep it compact to match other grid cards visually.
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    SubcomposeAsyncImage(
                        model = thumbnailRequest,
                        contentDescription = stringResource(R.string.cd_file_icon),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                        loading = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(32.dp)
                            )
                        },
                        error = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = if (item.isDirectory) {
                        stringResource(R.string.cd_folder_icon)
                    } else {
                        stringResource(R.string.cd_file_icon)
                    },
                    tint = tint,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (item.isSelected) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            )
        }
    }
}

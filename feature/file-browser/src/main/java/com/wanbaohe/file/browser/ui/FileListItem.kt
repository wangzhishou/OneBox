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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.file.browser.R
import com.wanbaohe.file.browser.model.FileItem
import com.wanbaohe.file.browser.utils.FileIconProvider
import com.wanbaohe.file.browser.utils.MediaExtensionUtils
import java.text.SimpleDateFormat
import java.util.Locale
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

private val FILE_DATE_FORMAT = ThreadLocal.withInitial {
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
}

/**
 * Individual file item in the list
 */
@Composable
fun FileListItem(
    item: FileItem,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val backgroundColor = when {
        item.isSelected -> MaterialTheme.colorScheme.secondaryContainer
        item.isHighlighted -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassRegular(ThemeCorners(OneBoxDesignSystem.mediumRadius), backgroundColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileIcon(
            item = item,
            modifier = Modifier.size(40.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            FileMetadata(item = item)
        }

        if (item.isSelected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun FileIcon(
    item: FileItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isMedia = !item.isDirectory && (
        MediaExtensionUtils.isImageFile(item.mimeType, item.extension) ||
            MediaExtensionUtils.isVideoFile(item.mimeType, item.extension)
        )

    if (isMedia) {
        val request = remember(context, item.uri) {
            ImageRequest.Builder(context)
                .data(item.uri)
                .allowHardware(true)
                .crossfade(true)
                .size(120)
                .build()
        }
        Box(
            modifier = modifier
                .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = request,
                contentDescription = stringResource(R.string.cd_file_icon),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        val icon: ImageVector = FileIconProvider.getIcon(
            isDirectory = item.isDirectory,
            extension = item.extension,
            mimeType = item.mimeType
        )
        Icon(
            imageVector = icon,
            contentDescription = if (item.isDirectory) {
                stringResource(R.string.cd_folder_icon)
            } else {
                stringResource(R.string.cd_file_icon)
            },
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = modifier
        )
    }
}

@Composable
private fun FileMetadata(item: FileItem) {
    val metadataText = remember(item.isAccessible, item.isDirectory, item.size, item.lastModified.time) {
        if (!item.isAccessible) {
            "—"
        } else buildString {
            if (!item.isDirectory) {
                append(item.getFormattedSize())
                append(" · ")
            }
            append(FILE_DATE_FORMAT.get()?.format(item.lastModified).orEmpty())
        }
    }

    Text(
        text = metadataText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

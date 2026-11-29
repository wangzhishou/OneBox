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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.file.browser.R
import com.wanbaohe.file.browser.model.FileBrowserState
import com.wanbaohe.file.browser.utils.MediaExtensionUtils

/**
 * 最近访问列表项 — 列表视图。
 */
@Composable
fun RecentAccessListItem(
    item: FileBrowserState.RecentItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFolder = item.accessType == "folder"
    val extension = remember(item.uri) {
        item.uri.path?.substringAfterLast('.', "")?.lowercase().orEmpty()
    }
    val isMedia = !isFolder && (
        MediaExtensionUtils.isImageFile(null, extension) ||
            MediaExtensionUtils.isVideoFile(null, extension)
        )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassRegular(ThemeCorners(OneBoxDesignSystem.mediumRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RecentAccessThumbnail(
            uri = item.uri,
            isFolder = isFolder,
            isMedia = isMedia,
            modifier = Modifier.size(40.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentAccessThumbnail(
    uri: Uri,
    isFolder: Boolean,
    isMedia: Boolean,
    modifier: Modifier = Modifier
) {
    if (isMedia) {
        val context = LocalContext.current
        val request = remember(context, uri) {
            ImageRequest.Builder(context)
                .data(uri)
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
        val icon: ImageVector = if (isFolder) {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder
        } else {
            Icons.AutoMirrored.Filled.InsertDriveFile
        }
        Icon(
            imageVector = icon,
            contentDescription = stringResource(
                if (isFolder) R.string.cd_folder_icon else R.string.cd_file_icon
            ),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = modifier
        )
    }
}

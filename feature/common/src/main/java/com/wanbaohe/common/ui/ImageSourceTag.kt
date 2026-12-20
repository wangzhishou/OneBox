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

package com.wanbaohe.common.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.shifenmiao.core.R
import com.wanbaohe.core.ui.widget.glass.GlassBadge

@Composable
fun ImageSourceTag(imageUrl: String) {
    val isBing = remember(imageUrl) {
        val uri = imageUrl.toUri()
        if (!uri.scheme.equals("https", true) && !uri.scheme.equals("http", true)) return@remember false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return@remember false
        host == "bing.com" || host.endsWith(".bing.com") ||
            host == "bing.net" || host.endsWith(".bing.net")
    }
    if (isBing) {
        GlassBadge(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            borderWidth = 0.dp,
        ) {
            Text(
                text = stringResource(R.string.image_source_bing),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

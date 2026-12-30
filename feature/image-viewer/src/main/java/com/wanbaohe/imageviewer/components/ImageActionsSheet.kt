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

package com.wanbaohe.imageviewer.components

import android.webkit.URLUtil
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as OneBoxRes
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBuild
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWallpapersExport
import com.wanbaohe.common.ui.ImageSourceTag
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.preferences.PreferenceItem
import com.wanbaohe.icons.LineEditorIcons

@Composable
internal fun ImageActionsSheet(
    visible: Boolean,
    source: String,
    onDismiss: () -> Unit,
    onDownload: (String) -> Unit,
    onEdit: (String) -> Unit,
    onOpenTools: (String) -> Unit,
    onShare: (String) -> Unit,
    onSetWallpaper: (String) -> Unit,
    onSetAppTheme: (String) -> Unit,
) {
    val network = URLUtil.isNetworkUrl(source)
    fun perform(action: (String) -> Unit) {
        onDismiss()
        action(source)
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(OneBoxRes.string.card_more_actions),
        endContent = { ImageSourceTag(source) },
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PreferenceItem(
                title = stringResource(if (network) R.string.download else R.string.edit),
                startIcon = if (network) Icons.Outlined.LineDownload else LineEditorIcons.Edit,
                shape = ShapeDefaults.top,
                onClick = { perform(if (network) onDownload else onEdit) },
            )
            if (!network) {
                PreferenceItem(
                    title = stringResource(R.string.tools),
                    startIcon = Icons.Outlined.LineBuild,
                    shape = ShapeDefaults.center,
                    onClick = { perform(onOpenTools) },
                )
            }
            PreferenceItem(
                title = stringResource(R.string.share),
                startIcon = Icons.Outlined.LineShare,
                shape = ShapeDefaults.center,
                onClick = { perform(onShare) },
            )
            PreferenceItem(
                title = stringResource(OneBoxRes.string.set_as_wallpaper),
                startIcon = Icons.Outlined.LineWallpapersExport,
                shape = ShapeDefaults.center,
                onClick = { perform(onSetWallpaper) },
            )
            PreferenceItem(
                title = stringResource(OneBoxRes.string.set_as_app_theme),
                startIcon = Icons.Outlined.LineTheme,
                shape = ShapeDefaults.bottom,
                onClick = { perform(onSetAppTheme) },
            )
        }
    }
}

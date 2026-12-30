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

package com.shifenmiao.common.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.common.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudUpload
import com.wanbaohe.core.ui.widget.system.OneBoxSettingRow

@Composable
fun BackupCenterSettingRow(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OneBoxSettingRow(
        modifier = modifier,
        title = stringResource(com.t8rin.imagetoolbox.core.resources.R.string.backup_center),
        subtitle = stringResource(com.t8rin.imagetoolbox.core.resources.R.string.backup_center_sub),
        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudUpload,
        onClick = onOpen,
    )
}

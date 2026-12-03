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

package com.wanbaohe.boardgame.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassTonalIconButton
import com.wanbaohe.boardgame.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo

@Composable
fun AnalysisActionsMenu(
    returnLabel: String,
    practiceLabel: String,
    exportLabel: String,
    onReturnToGame: () -> Unit,
    onPractice: (() -> Unit)?,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    practiceEnabled: Boolean = enabled,
    sourceLabel: String = "",
    onShowSource: (() -> Unit)? = null,
    onGenerateGif: (() -> Unit)? = null,
    gifEnabled: Boolean = enabled,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        GlassTonalIconButton(onClick = { expanded = true }, enabled = enabled) {
            Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore, stringResource(R.string.boardgame_more), Modifier.size(18.dp))
        }
        EnhancedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(returnLabel) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, Modifier.size(18.dp)) },
                enabled = enabled,
                onClick = { expanded = false; onReturnToGame() },
            )
            if (onPractice != null) {
                DropdownMenuItem(
                    text = { Text(practiceLabel) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)) },
                    enabled = enabled && practiceEnabled,
                    onClick = { expanded = false; onPractice() },
                )
            }
            if (onShowSource != null) {
                DropdownMenuItem(
                    text = { Text(sourceLabel) },
                    leadingIcon = { Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInfo, null, Modifier.size(18.dp)) },
                    enabled = enabled,
                    onClick = { expanded = false; onShowSource() },
                )
            }
            DropdownMenuItem(
                text = { Text(exportLabel) },
                leadingIcon = { Icon(Icons.Outlined.FileDownload, null, Modifier.size(18.dp)) },
                enabled = enabled,
                onClick = { expanded = false; onExport() },
            )
            if (onGenerateGif != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.boardgame_export_gif)) },
                    leadingIcon = { Icon(Icons.Outlined.FileDownload, null, Modifier.size(18.dp)) },
                    enabled = enabled && gifEnabled,
                    onClick = { expanded = false; onGenerateGif() },
                )
            }
        }
    }
}

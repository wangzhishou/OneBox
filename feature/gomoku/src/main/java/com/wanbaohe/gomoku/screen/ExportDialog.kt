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

package com.wanbaohe.gomoku.screen

import com.wanbaohe.boardgame.R as BoardGameR
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ContextUtils.shareText
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.gomoku.R

/**
 * 棋谱导出面板（Game 页与回放页共用）。
 *
 * 三个格式按钮只负责**生成内容**，内容统一显示在下方预览区；
 * 生成后才能【复制】/【分享】——棋谱的核心使用场景是"发给别人 / 贴到群里"，
 * 只有裸文本让用户长按手选（JSON 几百行时基本不可用）。
 */
@Composable
fun ExportDialog(
    exportContent: String,
    onExportFen: () -> Unit,
    onExportJson: () -> Unit,
    onExportText: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onShareImage: (() -> Unit)? = null,
    isSharingImage: Boolean = false,
) {
    val context = LocalContext.current
    val hasContent = exportContent.isNotBlank()

    EnhancedAlertDialog(

        visible = true,
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(BoardGameR.string.boardgame_export_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTonalButton(onClick = onExportFen, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.gomoku_export_fen))
                    }
                    GlassTonalButton(onClick = onExportJson, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.gomoku_export_json))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTonalButton(onClick = onExportText, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.gomoku_export_text))
                    }
                    if (onShareImage != null) {
                        GlassTonalButton(
                            onClick = onShareImage,
                            enabled = !isSharingImage,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isSharingImage) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            } else {
                                Text(stringResource(BoardGameR.string.boardgame_share_image))
                            }
                        }
                    }
                }

                Text(
                    text = exportContent.ifBlank { stringResource(R.string.gomoku_empty_export) },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState()),
                )

                if (hasContent) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassTonalButton(
                            onClick = {
                                Clipboard.copy(
                                    text = exportContent,
                                    message = BoardGameR.string.boardgame_copied,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(BoardGameR.string.boardgame_copy_notation))
                        }
                        GlassTonalButton(
                            onClick = { context.shareText(exportContent) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.gomoku_share_notation))
                        }
                    }
                }
            }
        },
        confirmButton = {
            GlassTonalButton(onClick = onDismiss) {
                Text(stringResource(BoardGameR.string.boardgame_close))
            }
        },
    )
}

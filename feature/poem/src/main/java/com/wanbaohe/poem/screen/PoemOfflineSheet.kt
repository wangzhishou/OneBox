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

package com.wanbaohe.poem.screen

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.poem.R
import com.wanbaohe.poem.service.PoemOfflineState
import com.wanbaohe.poem.service.PoemOfflineStore
import java.text.NumberFormat

/**
 * 离线诗词库管理弹层：展示本地库状态/体积/下载进度，支持下载、取消、删除与失败重试。
 * 本地语料库与 Room 历史收藏相互独立，删除离线库不影响历史与收藏。
 */
@Composable
fun PoemOfflineSheet(
    visible: Boolean,
    offlineState: PoemOfflineState,
    offlinePoemCount: Long,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val showDeleteConfirm = remember { mutableStateOf(false) }
    val numberFormat = remember { NumberFormat.getInstance() }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineCloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.poem_offline_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                )
                val isReady = offlineState is PoemOfflineState.Ready
                GlassSurface(
                    style = GlassStyle.Medium,
                    borderWidth = 0.dp,
                    color = if (isReady) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = stringResource(
                            if (isReady) R.string.poem_offline_badge_ready else R.string.poem_offline_badge_online
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isReady) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            when (offlineState) {
                is PoemOfflineState.Ready -> {
                    Text(
                        text = stringResource(
                            R.string.poem_offline_ready_desc,
                            numberFormat.format(offlinePoemCount.takeIf { it > 0L } ?: 343_333L),
                            Formatter.formatFileSize(context, offlineState.sizeBytes),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is PoemOfflineState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.poem_offline_downloading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val progress = offlineState.progress
                        if (progress != null) {
                            GlassLinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50)),
                            )
                            Text(
                                text = "${(progress * 100).toInt()}% · " +
                                    Formatter.formatFileSize(context, offlineState.downloadedBytes) + " / " +
                                    Formatter.formatFileSize(context, offlineState.totalBytes ?: 0L),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            GlassLinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50)),
                            )
                        }
                    }
                }

                is PoemOfflineState.Extracting -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.poem_offline_extracting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        GlassLinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50)),
                        )
                    }
                }

                else -> {
                    Text(
                        text = stringResource(
                            R.string.poem_offline_idle_desc,
                            Formatter.formatFileSize(context, PoemOfflineStore.APPROX_ARCHIVE_BYTES),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (offlineState is PoemOfflineState.Failed) {
                        Text(
                            text = offlineState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.poem_offline_source_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (offlineState) {
                    is PoemOfflineState.Downloading,
                    is PoemOfflineState.Extracting -> {
                        GlassTextButton(onClick = onCancel) {
                            Icon(
                                imageVector = Icons.Outlined.LineClose,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(18.dp),
                            )
                            Text(text = stringResource(R.string.poem_cancel))
                        }
                    }

                    is PoemOfflineState.Ready -> {
                        GlassTextButton(onClick = { showDeleteConfirm.value = true }) {
                            Icon(
                                imageVector = Icons.Outlined.LineDeleteOutline,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(18.dp),
                            )
                            Text(text = stringResource(R.string.poem_delete))
                        }
                    }

                    else -> {
                        GlassTonalButton(
                            onClick = onDownload,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineDownload,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (offlineState is PoemOfflineState.Failed) {
                                        R.string.poem_retry
                                    } else {
                                        R.string.poem_offline_download
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    ClearHistoryConfirmDialog(
        showDialog = showDeleteConfirm,
        onConfirm = onDelete,
        title = stringResource(R.string.poem_offline_delete_confirm_title),
        message = stringResource(R.string.poem_offline_delete_confirm),
        confirmButtonText = stringResource(R.string.poem_delete),
        dismissButtonText = stringResource(R.string.poem_cancel),
    )
}

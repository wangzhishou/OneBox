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
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.boardgame.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteForever
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownloadForOffline
import com.wanbaohe.boardgame.R
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 权重体积展示（如 "56 KB" / "10.7 MB"）。 */
fun formatEngineWeightsSize(bytes: Long): String =
    if (bytes < 1048576L) "%.0f KB".format(bytes / 1024.0) else "%.1f MB".format(bytes / 1048576.0)

/**
 * 顶栏「用完即隐」离线引擎下载图标：
 * - 本地引擎未内置或已安装完成时自动隐藏；
 * - 未下载时以主色强调的下载图标提示；
 * - 下载中显示紧凑环形进度，点击可打开管理面板查看或取消。
 */
@Composable
fun OfflineEngineHeaderButton(
    packaged: Boolean,
    state: EngineWeights.InstallState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!packaged || state is EngineWeights.InstallState.Installed) return
    val downloading = state as? EngineWeights.InstallState.Downloading
    GlassIconButton(
        onClick = onClick,
        modifier = modifier,
    ) {
        if (downloading != null) {
            val fraction = if (downloading.total > 0L) {
                (downloading.downloaded.toFloat() / downloading.total).coerceIn(0f, 1f)
            } else 0f
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        } else {
            Icon(
                imageVector = Icons.Outlined.LineDownloadForOffline,
                contentDescription = stringResource(R.string.boardgame_offline_engine_title),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/**
 * 离线引擎管理底部弹窗（供顶栏下载图标点击后弹出）。
 */
@Composable
fun OfflineEngineSheet(
    visible: Boolean,
    engineName: String,
    packaged: Boolean,
    weights: EngineWeights,
    onDismiss: () -> Unit,
    onDelete: (suspend () -> Unit)? = null,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        dragHandle = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.spaceLarge, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDownloadForOffline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${stringResource(R.string.boardgame_offline_engine_title)} · $engineName",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.boardgame_offline_engine_subtitle, engineName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OfflineEngineThreeStateContent(
                packaged = packaged,
                weights = weights,
                onDelete = onDelete,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * 棋类设置页复用的离线引擎管理卡片（统一 GlassSurface + 三态管理 + 删除确认）。
 */
@Composable
fun OfflineEngineManageCard(
    engineName: String,
    packaged: Boolean,
    weights: EngineWeights,
    modifier: Modifier = Modifier,
    onDelete: (suspend () -> Unit)? = null,
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDownloadForOffline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${stringResource(R.string.boardgame_offline_engine_title)} · $engineName",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.boardgame_offline_engine_subtitle, engineName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OfflineEngineThreeStateContent(
                packaged = packaged,
                weights = weights,
                onDelete = onDelete,
            )
        }
    }
}

/**
 * 对手选择面板 / 弱网兜底卡片内嵌的轻量离线引擎下载行：
 * - 已安装或未内置时不占空间；
 * - 未下载显示一键下载按钮与体积；
 * - 下载中显示进度条、百分比与取消按钮。
 */
@Composable
fun OfflineEngineInlineBanner(
    engineName: String,
    packaged: Boolean,
    state: EngineWeights.InstallState,
    totalBytes: Long,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (!packaged || state is EngineWeights.InstallState.Installed) return
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (state is EngineWeights.InstallState.Downloading) {
                val fraction = if (state.total > 0L) {
                    (state.downloaded.toFloat() / state.total).coerceIn(0f, 1f)
                } else 0f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "$engineName · ${stringResource(R.string.boardgame_offline_engine_downloading, (fraction * 100).toInt())}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = accentTextButtonColors(),
                    ) {
                        Text(
                            text = stringResource(R.string.boardgame_cancel),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineDownloadForOffline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${stringResource(R.string.boardgame_offline_engine_title)} · $engineName",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!compact) {
                            Text(
                                text = stringResource(R.string.boardgame_offline_engine_subtitle, engineName),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    GlassTonalButton(
                        onClick = onDownload,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = formatEngineWeightsSize(totalBytes),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineEngineThreeStateContent(
    packaged: Boolean,
    weights: EngineWeights,
    onDelete: (suspend () -> Unit)?,
) {
    val state by weights.state.collectAsState()
    val scope = rememberCoroutineScope()
    var confirmingDelete by remember { mutableStateOf(false) }

    EnhancedAlertDialog(
        visible = confirmingDelete,
        onDismissRequest = { confirmingDelete = false },
        title = { Text(text = stringResource(R.string.boardgame_offline_engine_delete)) },
        text = {
            Text(
                text = stringResource(
                    R.string.boardgame_offline_engine_delete_confirm_message,
                    formatEngineWeightsSize(weights.bytes),
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    confirmingDelete = false
                    scope.launch(Dispatchers.IO) {
                        if (onDelete != null) onDelete() else weights.deleteWeights()
                    }
                },
                colors = dangerTextButtonColors(),
            ) {
                Text(text = stringResource(R.string.boardgame_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { confirmingDelete = false },
                colors = accentTextButtonColors(),
            ) {
                Text(text = stringResource(R.string.boardgame_cancel))
            }
        },
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            !packaged -> Text(
                text = stringResource(R.string.boardgame_offline_engine_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            state is EngineWeights.InstallState.Downloading -> {
                val downloading = state as EngineWeights.InstallState.Downloading
                val fraction = if (downloading.total > 0L) {
                    (downloading.downloaded.toFloat() / downloading.total).coerceIn(0f, 1f)
                } else 0f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.boardgame_offline_engine_downloading, (fraction * 100).toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "${formatEngineWeightsSize(downloading.downloaded)} / ${formatEngineWeightsSize(downloading.total)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth(),
                )
                GlassTonalButton(onClick = weights::cancelDownload) {
                    Text(text = stringResource(R.string.boardgame_cancel))
                }
            }

            state is EngineWeights.InstallState.Installed -> {
                val installed = state as EngineWeights.InstallState.Installed
                Text(
                    text = stringResource(
                        R.string.boardgame_offline_engine_installed,
                        formatEngineWeightsSize(installed.bytes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                GlassTonalButton(onClick = { confirmingDelete = true }) {
                    Icon(imageVector = Icons.Outlined.LineDeleteForever, contentDescription = null)
                    Text(text = stringResource(R.string.boardgame_offline_engine_delete))
                }
            }

            else -> {
                Text(
                    text = stringResource(
                        R.string.boardgame_offline_engine_not_installed,
                        formatEngineWeightsSize(weights.bytes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                GlassTonalButton(onClick = weights::startDownload) {
                    Icon(imageVector = Icons.Outlined.LineDownload, contentDescription = null)
                    Text(
                        text = stringResource(
                            R.string.boardgame_offline_engine_download,
                            formatEngineWeightsSize(weights.bytes),
                        ),
                    )
                }
            }
        }
    }
}

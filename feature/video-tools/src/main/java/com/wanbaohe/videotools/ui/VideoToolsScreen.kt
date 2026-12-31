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
 */

package com.wanbaohe.videotools.ui

import android.app.Activity
import android.os.Build
import android.provider.MediaStore
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImmersiveBottomContent
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAudioFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentCut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.wanbaohe.core.interfaces.video.VideoMetadata
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.videotools.component.VideoToolsComponent
import com.wanbaohe.videotools.component.VideoToolsTab

@Composable
fun VideoToolsScreen(
    component: VideoToolsComponent,
) {
    val state by component.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val immersiveModeState = rememberImmersiveModeState()
    var showOverflowMenu by remember { mutableStateOf(false) }
    var floatingBarExpanded by remember { mutableStateOf(false) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            component.setVideoUri(uri)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            component.setVideoUri(uri)
        }
    }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            component.markOriginalDeleted()
            Toast.makeText(context, R.string.video_tools_original_deleted, Toast.LENGTH_SHORT).show()
        }
    }

    val launchPickVideo: () -> Unit = {
        runCatching {
            videoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
            )
        }.onFailure {
            documentPickerLauncher.launch(arrayOf("video/*"))
        }
    }

    val deletePlan = remember(state.inputUri) {
        VideoOriginalDeleteHelper.resolvePlan(context, state.inputUri?.toUri())
    }

    val executeDeleteOriginal: () -> Unit = {
        when (deletePlan) {
            is OriginalDeletePlan.SystemMediaStoreDelete -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching {
                        val pi = MediaStore.createDeleteRequest(
                            context.contentResolver,
                            listOf(deletePlan.mediaStoreUri),
                        )
                        deleteRequestLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                    }.onFailure {
                        Toast.makeText(context, R.string.video_tools_delete_failed, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, R.string.video_tools_delete_failed, Toast.LENGTH_SHORT).show()
                }
            }

            is OriginalDeletePlan.SafDocumentDelete,
            is OriginalDeletePlan.DirectDelete -> {
                val deleted = VideoOriginalDeleteHelper.executeDirectOrSafDelete(context, deletePlan)
                if (deleted) {
                    component.markOriginalDeleted()
                    Toast.makeText(context, R.string.video_tools_original_deleted, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, R.string.video_tools_delete_failed, Toast.LENGTH_SHORT).show()
                }
            }

            OriginalDeletePlan.Unsupported -> {
                Toast.makeText(context, R.string.video_tools_delete_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    DisposableEffect(component) {
        onDispose {
            component.releasePlayer()
        }
    }

    val tabs = listOf(
        GlassEditorTab(
            id = VideoToolsTab.COMPRESS.key,
            label = stringResource(R.string.video_tools_tab_compress),
            icon = Icons.Outlined.LineCompress,
        ),
        GlassEditorTab(
            id = VideoToolsTab.TRIM.key,
            label = stringResource(R.string.video_tools_tab_trim),
            icon = Icons.Outlined.LineContentCut,
        ),
        GlassEditorTab(
            id = VideoToolsTab.AUDIO.key,
            label = stringResource(R.string.video_tools_tab_audio),
            icon = Icons.Outlined.LineAudioFile,
        ),
    )

    val screenTitle = state.metadata?.displayName
        ?.takeIf { name ->
            if (name.isBlank()) return@takeIf false
            val base = name.substringBeforeLast('.')
            !(base.length >= 6 && base.all { it.isDigit() })
        }
        ?: stringResource(R.string.video_tools_title)

    BaseScreen(
        title = screenTitle,
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (state.inputUri != null) {
                Box {
                    GlassIconButton(onClick = { showOverflowMenu = true }) {
                        Icon(
                            imageVector = Icons.Outlined.LineMore,
                            contentDescription = stringResource(R.string.video_tools_more),
                        )
                    }
                    EnhancedDropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.video_tools_pick_other)) },
                            leadingIcon = { Icon(Icons.Outlined.LineAddCircleOutline, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                launchPickVideo()
                            },
                        )
                        if (state.metadata != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.video_tools_media_info)) },
                                leadingIcon = { Icon(Icons.Outlined.LineInfo, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    component.showInfoDialog(true)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.video_tools_reset)) },
                            leadingIcon = { Icon(Icons.Outlined.LineRestartAlt, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                component.resetParams()
                            },
                        )
                    }
                }
            }
        },
    ) {
        if (state.inputUri == null) {
            EmptyVideoPickerStage(
                onPickGallery = launchPickVideo,
                onPickDocument = { documentPickerLauncher.launch(arrayOf("video/*")) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            // 中段：预览舞台（ExoPlayer TextureView + 折叠悬浮胶囊 + 缩略图时间轴）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                val meta = state.metadata
                val aspectRatio = remember(meta, state.exportSpec.normalizedRotationDegrees) {
                    if (meta != null && meta.displayWidth > 0 && meta.displayHeight > 0) {
                        val rotated = state.exportSpec.normalizedRotationDegrees % 180 != 0
                        val w = if (rotated) meta.displayHeight else meta.displayWidth
                        val h = if (rotated) meta.displayWidth else meta.displayHeight
                        (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.4f)
                    } else {
                        16f / 9f
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(bottom = if (immersiveModeState.isUiVisible && meta != null) 78.dp else 0.dp)
                        .aspectRatio(aspectRatio)
                        .clip(ShapeDefaults.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .clickable { component.togglePlayPause() },
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).also { view ->
                                component.attachVideoTexture(view)
                            }
                        },
                        onRelease = { view ->
                            component.detachVideoTexture(view)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = state.exportSpec.normalizedRotationDegrees.toFloat()
                                scaleX = if (state.exportSpec.flipHorizontal) -1f else 1f
                            },
                    )

                    if (state.isInspecting) {
                        GlassLoadingIndicator()
                    } else if (state.inspectError != null) {
                        Text(
                            text = state.inspectError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else if (!state.isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .glassBackground(
                                    style = GlassStyle.Regular,
                                    shape = ShapeDefaults.circle,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LinePlay,
                                contentDescription = stringResource(R.string.video_tools_play),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }

                // 舞台右上角：最小化可折叠悬浮条（播放/暂停 + 静音预览 + 沉浸切换）
                CollapsibleFloatingBar(
                    expanded = floatingBarExpanded,
                    onExpandedChange = { floatingBarExpanded = it },
                    expandContentDescription = stringResource(R.string.video_tools_more),
                    collapseContentDescription = stringResource(R.string.close),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    EnhancedIconButton(
                        onClick = component::togglePlayPause,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Outlined.LinePauseBars else Icons.Outlined.LinePlay,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    EnhancedIconButton(
                        onClick = { immersiveModeState.toggle() },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineMovie,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // 舞台底部：帧缩略图裁剪时间轴
                if (immersiveModeState.isUiVisible && meta != null && meta.durationMs > 0L) {
                    VideoTimelineBar(
                        thumbnails = state.thumbnails,
                        durationMs = meta.durationMs,
                        trimStartMs = state.exportSpec.trimStartMs,
                        trimEndMs = state.exportSpec.trimEndMs ?: meta.durationMs,
                        currentPositionMs = state.currentPositionMs,
                        onRangeChange = component::updateTrimRange,
                        onSeekMs = component::seekToMs,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    )
                }
            }

            // 底段：通栏 GlassEditorBottomChrome（单排 3 Tab + 导出主按钮 + 浮动参数面板）
            ImmersiveBottomContent(visible = immersiveModeState.isUiVisible) {
                val canExport = state.metadata != null &&
                    !state.isInspecting &&
                    !state.isExporting &&
                    (state.activeTab != VideoToolsTab.AUDIO || state.metadata?.hasAudio == true)

                GlassEditorBottomChrome(
                    tabs = tabs,
                    activeTabId = state.activeTab.key,
                    onTabClick = { id -> component.selectTab(VideoToolsTab.fromKey(id)) },
                    panelVisible = state.panelExpanded,
                    maxPanelHeight = 288.dp,
                    trailingAction = {
                        GlassButton(
                            onClick = component::startExport,
                            enabled = canExport,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineSave,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.video_tools_export),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    },
                    panelContent = { tabId ->
                        when (VideoToolsTab.fromKey(tabId)) {
                            VideoToolsTab.COMPRESS -> CompressPanel(
                                spec = state.exportSpec,
                                estimate = state.videoEstimate,
                                showAdvanced = state.showAdvancedCompress,
                                onSelectPreset = component::selectPreset,
                                onTargetSizeMbChange = component::setTargetSizeMb,
                                onToggleAdvanced = component::toggleAdvancedCompress,
                                onSelectResolution = component::setResolutionCap,
                                onSelectFrameRate = component::setFrameRateCap,
                                onSelectCodec = component::setCodec,
                                onMuteAudioChange = component::setMuteAudio,
                            )

                            VideoToolsTab.TRIM -> TrimPanel(
                                spec = state.exportSpec,
                                durationMs = state.metadata?.durationMs ?: 0L,
                                onNudgeStart = component::nudgeTrimStart,
                                onNudgeEnd = component::nudgeTrimEnd,
                                onRotateBy = component::rotateBy,
                                onToggleFlip = component::toggleFlipHorizontal,
                                onMuteAudioChange = component::setMuteAudio,
                            )

                            VideoToolsTab.AUDIO -> AudioExtractPanel(
                                spec = state.audioSpec,
                                hasAudio = state.metadata?.hasAudio ?: true,
                                estimatedBytes = state.audioEstimatedBytes,
                                onSelectFormat = component::setAudioFormat,
                                onSelectBitrate = component::setAudioBitrate,
                                onSelectFadeMs = component::setAudioFade,
                            )
                        }
                    },
                )
            }
        }
    }

    // 导出进度 & 结果对比弹层
    VideoExportResultSheet(
        visible = state.showExportSheet,
        taskState = state.taskState,
        deletedOriginal = state.deletedOriginal,
        canDeleteOriginal = deletePlan !is OriginalDeletePlan.Unsupported,
        onDismiss = component::dismissExportSheet,
        onCancelExport = component::cancelExport,
        onRetryExport = component::retryLastExport,
        onShare = component::shareResult,
        onOpenPlayer = component::openResultInPlayer,
        onOpenFolder = component::openFolder,
        onRequestDeleteOriginal = {
            if (deletePlan is OriginalDeletePlan.SystemMediaStoreDelete) {
                executeDeleteOriginal()
            } else {
                component.showDeleteOriginalConfirm(true)
            }
        },
    )

    // 媒体信息弹窗
    val metadata = state.metadata
    EnhancedAlertDialog(
        visible = state.showInfoDialog && metadata != null,
        onDismissRequest = { component.showInfoDialog(false) },
        title = { Text(stringResource(R.string.video_tools_media_info)) },
        text = {
            if (metadata != null) {
                VideoInfoDialogBody(metadata)
            }
        },
        confirmButton = {
            GlassTextButton(onClick = { component.showInfoDialog(false) }) {
                Text(stringResource(R.string.video_tools_ok))
            }
        },
    )

    // Android 10 及以下删除原视频二次确认弹窗
    EnhancedAlertDialog(
        visible = state.showDeleteOriginalConfirm,
        onDismissRequest = { component.showDeleteOriginalConfirm(false) },
        title = { Text(stringResource(R.string.video_tools_delete_original)) },
        text = { Text(stringResource(R.string.video_tools_delete_original_confirm)) },
        dismissButton = {
            GlassTextButton(onClick = { component.showDeleteOriginalConfirm(false) }) {
                Text(stringResource(R.string.cancel))
            }
        },
        confirmButton = {
            GlassTextButton(
                onClick = {
                    component.showDeleteOriginalConfirm(false)
                    executeDeleteOriginal()
                },
            ) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

@Composable
private fun EmptyVideoPickerStage(
    onPickGallery: () -> Unit,
    onPickDocument: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(
            style = GlassStyle.Regular,
            colors = tintedGlassCardColors(MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineMovie,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text = stringResource(R.string.video_tools_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.video_tools_empty_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                GlassButton(
                    onClick = onPickGallery,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.LineAddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.video_tools_pick_video))
                }
                GlassOutlinedButton(
                    onClick = onPickDocument,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.video_tools_pick_from_files))
                }
            }
        }
    }
}

@Composable
private fun VideoInfoDialogBody(metadata: VideoMetadata) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        InfoRow(stringResource(R.string.video_tools_info_name), metadata.displayName)
        InfoRow(stringResource(R.string.video_tools_info_size), formatFileSizeBytes(metadata.sizeBytes))
        InfoRow(stringResource(R.string.video_tools_info_resolution), "${metadata.displayWidth} × ${metadata.displayHeight}")
        InfoRow(stringResource(R.string.video_tools_info_duration), formatDurationMs(metadata.durationMs))
        InfoRow(stringResource(R.string.video_tools_fps), String.format(java.util.Locale.US, "%.1f fps", metadata.frameRate))
        if (metadata.bitrateBps > 0L) {
            InfoRow(stringResource(R.string.video_tools_info_bitrate), "${metadata.bitrateBps / 1000L} kbps")
        }
        if (metadata.videoCodec.isNotBlank()) {
            InfoRow(stringResource(R.string.video_tools_codec), metadata.videoCodec)
        }
        if (metadata.hasAudio && metadata.audioCodec.isNotBlank()) {
            InfoRow(stringResource(R.string.video_tools_info_audio), "${metadata.audioCodec} · ${metadata.audioSampleRate} Hz")
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

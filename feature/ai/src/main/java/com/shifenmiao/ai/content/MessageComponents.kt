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

package com.shifenmiao.ai.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.shifenmiao.ai.model.MessageUiModel
import com.shifenmiao.ai.ui.AIUsageBar
import com.shifenmiao.base.provider.LocalDataDraftHelper
import com.shifenmiao.base.utils.ActionUtils
import com.wanbaohe.base.ui.AILoadingRow
import com.shifenmiao.common.ai.report.AiContentReportDialog
import com.shifenmiao.common.handle.LocalUrlNavigator
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.ai.AttachmentPayloadDto
import com.shifenmiao.model.image.ImageViewerInfo
import com.shifenmiao.model.state.LocalChatUIState
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.model.webview.WebViewParams
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCardSegment
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.flatGlassCardSegment
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.text.firstStrongLayoutDirection
import com.wanbaohe.core.ui.widget.glass.glassCardSegment
import com.t8rin.imagetoolbox.core.utils.appContext
import com.wanbaohe.markdown.OneBoxMarkdownCodeActions
import com.wanbaohe.markdown.OneBoxMarkdownChunkSpacing
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwitchAccess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLiveHelp
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 消息头部组件，显示用户或AI头像和角色信息
 */
@Composable
fun UserMessageBlock(
    userBlock: MessageUiModel.UserBlock
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Column(
            modifier = Modifier
                .glassCardSegment(
                    segment = GlassCardSegment.Solo,
                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius, OneBoxDesignSystem.mediumRadius, 0.dp, OneBoxDesignSystem.mediumRadius),
                    color = MaterialTheme.colorScheme.primaryContainer,
                )
        ) {
            if (userBlock.attachments.isNullOrEmpty().not()) {
                UserAttachmentsContent(userBlock.attachments)
            }
            if (userBlock.text.isNotBlank()) {
                Text(
                    modifier = Modifier
                        .padding(12.dp),
                    text = userBlock.text,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }

}

/**
 * 用户消息附件展示 — 图片缩略图网格 + 文件 chip。
 *
 * 接收预解析的 AttachmentPayloadDto 列表（由 MessageUiModel 创建时反序列化），
 * 图片类附件通过 Coil AsyncImage 显示缩略图（使用 localPath 或 uri），
 * 非图片附件显示文件名 chip。
 */
@Composable
fun UserAttachmentsBlock(
    userAttachments: MessageUiModel.UserAttachments
) {
    val attachments = userAttachments.attachments
    if (attachments.isEmpty()) return
    UserAttachmentsContent(attachments)
}

@Composable
fun UserAttachmentsContent(
    attachments: List<AttachmentPayloadDto>
) {
    val imageAttachments = attachments.filter { it.isImage }
    val fileAttachments = attachments.filter { !it.isImage }
    val imagePreviewNavigate = LocalOnNavigate.current
    Column(
        modifier = Modifier
            .padding(all = 12.dp),
        horizontalAlignment = Alignment.End
    ) {
        // 图片缩略图
        if (imageAttachments.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                reverseLayout = true,
                modifier = Modifier.padding(bottom = if (fileAttachments.isNotEmpty()) 4.dp else 0.dp)
            ) {
                items(imageAttachments, key = { it.uri }) { dto ->
                    val imageModel = remember(dto) {
                        dto.localPath?.let { path ->
                            val file = java.io.File(path)
                            if (file.exists()) file else null
                        } ?: dto.localContent?.takeIf { it.isNotBlank() }
                        ?: dto.uri.toUri()
                    }
                    AsyncImage(
                        model = imageModel,
                        contentDescription = dto.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                            .clickable {
                                imagePreviewNavigate(
                                    Screen.ImageViewer(
                                        imageViewerInfo = ImageViewerInfo(
                                            images = listOf(imageModel.toString()),
                                            initialIndex = 0
                                        )
                                    )
                                )
                            }
                    )
                }
            }
        }

        // 非图片文件 chip
        if (fileAttachments.isNotEmpty()) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                fileAttachments.forEach { dto ->
                    val chipShape = ThemeCorners(
                        OneBoxDesignSystem.mediumRadius,
                        OneBoxDesignSystem.mediumRadius,
                        0.dp,
                        OneBoxDesignSystem.mediumRadius
                    )
                    Row(
                        modifier = Modifier
                            .clip(chipShape)
                            .glassBackground(
                                style = GlassStyle.Medium,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = chipShape,
                                borderWidth = 0.dp,
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = dto.name.ifBlank { "file" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                            val sizeKB = dto.size / 1024
                            val sizeText =
                                if (sizeKB > 1024) "${"%.1f".format(sizeKB / 1024.0)}MB" else "${sizeKB}KB"
                            Text(
                                text = "${dto.mimeType} · $sizeText",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UserMessageHeader(
    userContainerHeader: MessageUiModel.UserContainerHeader
) {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .glassCardSegment(
                segment = GlassCardSegment.Top,
                shape = ThemeCorners(16.dp, 0.dp, 0.dp, 0.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            )
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(0.dp, 6.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.End) {
            val titleColor =
                if (userContainerHeader.modelSubtitle.isNotBlank()) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            Text(
                text = userContainerHeader.modelName,
                style = MaterialTheme.typography.labelMedium,
                color = titleColor
            )
            if (userContainerHeader.modelSubtitle.isNotBlank()) {
                Text(
                    text = userContainerHeader.modelSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun UserMessageFooter(
    userContainerFooter: MessageUiModel.UserContainerFooter
) {
    Spacer(
        modifier = Modifier
            .padding(bottom = 16.dp)
            .fillMaxWidth()
            .height(16.dp)
            .glassCardSegment(
                segment = GlassCardSegment.Bottom,
                shape = ThemeCorners(0.dp, 0.dp, 16.dp, 16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            )
    )
}

@Composable
fun UserMessageContent(
    userContent: MessageUiModel.UserContent,
    codeActions: OneBoxMarkdownCodeActions,
) {
    val chunkContinuationTopPadding =
        if (userContent.partIndex > 0) OneBoxMarkdownChunkSpacing else 0.dp
    ModernMarkdownMessage(
        source = userContent.source,
        isStreaming = userContent.isStreaming,
        codeActions = codeActions,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .glassCardSegment(
                segment = GlassCardSegment.Middle,
                color = MaterialTheme.colorScheme.primaryContainer,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .padding(top = chunkContinuationTopPadding),
    )
}

@Composable
fun UserMessageTextContent(userTextContent: MessageUiModel.UserTextContent) {
    val segment = when {
        userTextContent.isFirst && userTextContent.isLast -> GlassCardSegment.Solo
        userTextContent.isFirst -> GlassCardSegment.Top
        userTextContent.isLast -> GlassCardSegment.Bottom
        else -> GlassCardSegment.Middle
    }
    val shape = when {
        userTextContent.isFirst && userTextContent.isLast ->
            ThemeCorners(OneBoxDesignSystem.mediumRadius, OneBoxDesignSystem.mediumRadius, 0.dp, OneBoxDesignSystem.mediumRadius)

        userTextContent.isFirst ->
            ThemeCorners(OneBoxDesignSystem.mediumRadius, OneBoxDesignSystem.mediumRadius, 0.dp, 0.dp)

        userTextContent.isLast ->
            ThemeCorners(0.dp, 0.dp, 0.dp, OneBoxDesignSystem.mediumRadius)

        else -> ThemeCorners(0.dp)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Text(
            modifier = Modifier
                .glassCardSegment(
                    segment = segment,
                    shape = shape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            text = userTextContent.text,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
fun RobotMessageHeader(robotContainerHeader: MessageUiModel.RobotContainerHeader) {
    Spacer(
        modifier = Modifier
            .padding(top = 2.dp)
            .fillMaxWidth()
            .height(18.dp)
            .flatGlassCardSegment(
                segment = GlassCardSegment.Top,
                shape = ThemeCorners(0.dp, 16.dp, 0.dp, 0.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(top = 2.dp)
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(0.dp, 6.dp),
    ) {
        Column {
            Text(
                text = robotContainerHeader.modelName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (robotContainerHeader.modelSubtitle.isNotBlank()) {
                Text(
                    text = robotContainerHeader.modelSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
    )
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RobotMessageFooter(
    robotContainerFooter: MessageUiModel.RobotContainerFooter,
    aiChatComponent: AIChatComponent,
    appComponent: AppComponent
) {
    val chatUIState = LocalChatUIState.current
    val messageEntity = robotContainerFooter.messageEntity
    val isShowBar = robotContainerFooter.showActions ||
        (chatUIState.showTokens && robotContainerFooter.showTokens)
    // 添加控制导出HTML加载对话框显示的状态
    var isExporting by remember { mutableStateOf(false) }
    var showAiContentReport by remember { mutableStateOf(false) }
    val motionScheme = MaterialTheme.motionScheme

    if (!isShowBar) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .height(12.dp)
                .flatGlassCardSegment(
                    segment = GlassCardSegment.Bottom,
                    shape = ThemeCorners(0.dp, 0.dp, 16.dp, 16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                )
        )
    }
    val localNavigator = LocalUrlNavigator.current
    val dataDraftHelper = LocalDataDraftHelper.current
    val noteScope = rememberCoroutineScope()
    AnimatedVisibility(
        visible = isShowBar,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (isShowBar) 24.dp else 0.dp),
        enter = fadeIn(animationSpec = motionScheme.fastEffectsSpec()),
        exit = fadeOut(animationSpec = motionScheme.fastEffectsSpec())
    ) {
        AIUsageBar(
            modifier = Modifier
                .fillMaxWidth()
                .flatGlassCardSegment(
                    segment = GlassCardSegment.Bottom,
                    shape = ThemeCorners(0.dp, 0.dp, 16.dp, 16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ),
            message = robotContainerFooter.messageEntity,
            showTokens = chatUIState.showTokens && robotContainerFooter.showTokens,
            onDelete = if (messageEntity.entryType.isEditor) null else aiChatComponent::deleteMessage,
            reGenerate = {
                aiChatComponent.reGenerateMessage(robotContainerFooter.messageEntity.completionId)
            },
            isShowReGenerate = !messageEntity.entryType.isEditor && !messageEntity.expired,
            onShare = {
                // 显示导出加载对话框
                isExporting = true
                aiChatComponent.exportChatHistory { html, aIgc ->
                    // 隐藏导出加载对话框
                    isExporting = false
                    appComponent.showWebView(
                        WebViewParams(
                            baseUrl = UrlConstants.WEB_VIEW_BASE_URL,
                            htmlData = html,
                            enableSlowWholeDocumentDraw = true,
                            ignoreSslError = false,
                            aIgcInfo = aIgc
                        )
                    )
                }
            },
            onNoteAdd = {
                noteScope.launch {
                    val draftId = dataDraftHelper.createDraft(
                        draftType = ListItemType.NOTE.id,
                        data = messageEntity.answer
                    )
                    localNavigator.navigate(Screen.CreateNote(draftId = draftId))
                }
            },
            onCreateCard = {
                appComponent.onNavigate(Screen.TextCard(initialText = messageEntity.answer))
            },
            onReport = if (robotContainerFooter.showActions && messageEntity.answer.isNotBlank()) {
                { showAiContentReport = true }
            } else {
                null
            },
        )
    }

    if (showAiContentReport) {
        AiContentReportDialog(
            contentPreview = messageEntity.answer,
            onDismiss = { showAiContentReport = false },
            onSubmit = { reason, details ->
                aiChatComponent.submitAiContentReport(messageEntity, reason, details)
            },
        )
    }

    // 显示导出HTML时的加载对话框
    if (isExporting) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = {
                isExporting = false
            },
            confirmButton = { },
            title = {
                Text(
                    text = stringResource(R.string.exporting_share),
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCircularProgressIndicator()
                }
            }
        )
    }
}

@Composable
fun RobotMessageContent(
    robotContent: MessageUiModel.RobotContent,
    codeActions: OneBoxMarkdownCodeActions,
) {
    // 超长回答被拆成多个 item 后，块与块之间没有引擎内部的 blockSpacing；
    // 给续块补一个等值顶部间距，分块边界看起来才和整篇文档一致。
    // partIndex == 0 的是文档开头，不要补，否则正文首行会莫名下沉。
    val chunkContinuationTopPadding =
        if (robotContent.partIndex > 0) OneBoxMarkdownChunkSpacing else 0.dp
    ModernMarkdownMessage(
        source = robotContent.answerSource,
        isStreaming = robotContent.isStreaming,
        codeActions = codeActions,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .flatGlassCardSegment(
                segment = GlassCardSegment.Middle,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(horizontal = 12.dp)
            .padding(top = chunkContinuationTopPadding),
    )
}

@Composable
fun RobotReasoningHeader(
    reasoningHeader: MessageUiModel.RobotReasoningHeader,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    useGlassSegment: Boolean = false,
) {
    val isExpandedReasoningChat = AppSharedStorage.isExpandedReasoningChat.collectAsState()
    val expanded = isExpandedReasoningChat.value
    val isStreaming = reasoningHeader.isStreaming
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .let {
                if (useGlassSegment) {
                    it.glassCardSegment(
                        segment = GlassCardSegment.Middle,
                        color = backgroundColor,
                    )
                } else {
                    it.flatGlassCardSegment(
                        segment = GlassCardSegment.Middle,
                        color = backgroundColor,
                    )
                }
            }
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = if (expanded) 0.dp else 8.dp
            )
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().flatGlassCardSegment(
                segment = if (expanded) GlassCardSegment.Top else GlassCardSegment.Solo,
                shape = if (expanded) {
                    ThemeCorners(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = 0.dp,
                        bottomEnd = 0.dp
                    )
                } else {
                    ThemeCorners(16.dp)
                },
                style = GlassStyle.Medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        AppSharedStorage.saveIsExpandedReasoningChat(!expanded)
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwitchAccess,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = run {
                            val seconds = reasoningHeader.time.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                            pluralStringResource(R.plurals.ai_reasoning_seconds, seconds, seconds)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor,
                    )
                    if (!expanded) {
                        // 折叠态第二行始终占一行高度。预览从空到有内容时不再把下面的消息顶下去。
                        val previewStyle = MaterialTheme.typography.bodySmall
                        val previewHeight = with(LocalDensity.current) {
                            previewStyle.lineHeight.toDp()
                        }
                        val previewDirection = reasoningHeader.preview.firstStrongLayoutDirection()
                            ?: LocalLayoutDirection.current
                        CompositionLocalProvider(LocalLayoutDirection provides previewDirection) {
                            Text(
                                text = reasoningHeader.preview,
                                modifier = Modifier.height(previewHeight),
                                style = previewStyle,
                                color = when {
                                    reasoningHeader.preview.isBlank() -> Color.Transparent
                                    isStreaming -> contentColor.copy(alpha = 0.85f)
                                    else -> contentColor
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Icon(
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                    imageVector = if (expanded) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandLess
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore
                    },
                    contentDescription = null,
                    tint = contentColor
                )
            }
        }
    }
}

/**
 * 长 reasoning 展开时内容底部的“收起”条：点击等效于点击顶部 header 收起，
 * 避免思考内容很长时用户必须滚回顶部才能折叠。
 */
@Composable
private fun ReasoningCollapseFooter(
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                AppSharedStorage.saveIsExpandedReasoningChat(false)
            }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandLess,
            contentDescription = null,
            tint = contentColor
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.ai_reasoning_collapse),
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
        )
    }
}

@Composable
fun RobotReasoningContent(
    reasoningContent: MessageUiModel.RobotReasoningContent,
    codeActions: OneBoxMarkdownCodeActions,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    leftLine: Color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.32f),
    useGlassSegment: Boolean = false,
) {
    val reasoningDirection = remember(reasoningContent.reasoningSource) {
        reasoningContent.reasoningSource.firstStrongLayoutDirection()
    } ?: LocalLayoutDirection.current
    if (reasoningContent.reasoningSource.isEmpty()) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .let {
                if (useGlassSegment) {
                    it.glassCardSegment(
                        segment = GlassCardSegment.Middle,
                        color = backgroundColor,
                    )
                } else {
                    it.flatGlassCardSegment(
                        segment = GlassCardSegment.Middle,
                        color = backgroundColor,
                    )
                }
            }
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().flatGlassCardSegment(
                segment = GlassCardSegment.Bottom,
                shape = ThemeCorners(bottomStart = 16.dp, bottomEnd = 16.dp),
                style = GlassStyle.Medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            ),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val lineWidth = 2.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 24.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = if (reasoningContent.showCollapseFooter) 0.dp else 12.dp,
                        )
                        .drawBehind {
                            val widthPx = lineWidth.toPx()
                            drawRoundRect(
                                color = leftLine,
                                topLeft = Offset(0f, 2.dp.toPx()),
                                size = Size(widthPx, (size.height - 2.dp.toPx()).coerceAtLeast(0f)),
                                cornerRadius = CornerRadius(widthPx / 2, widthPx / 2),
                            )
                        },
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides reasoningDirection) {
                        ModernMarkdownMessage(
                            source = reasoningContent.reasoningSource,
                            isStreaming = reasoningContent.isStreaming,
                            codeActions = codeActions,
                            textStyle = MaterialTheme.typography.bodySmall,
                            contentColor = contentColor,
                            blockSpacing = 0.dp,
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                        )
                    }
                }
                if (reasoningContent.showCollapseFooter) {
                    ReasoningCollapseFooter(contentColor = contentColor)
                }
            }
        }
    }
}


@Composable
fun ChatLoadingIndicator(
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    // 等待态的附加轻量引导插槽：与跳动的圆点共用同一块玻璃卡，随回答返回一起消失。
    // 默认空，互聊等其它调用方保持原有 Loading 视觉不变。
    hint: @Composable () -> Unit = {},
    useGlassSegment: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .let {
                if (useGlassSegment) {
                    it.glassCardSegment(
                        segment = GlassCardSegment.Middle,
                        color = backgroundColor,
                    )
                } else {
                    it.flatGlassCardSegment(
                        segment = GlassCardSegment.Middle,
                        color = backgroundColor,
                    )
                }
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Column {
            LoadingStateContent()
            hint()
        }
    }
}

@Composable
fun ChatErrorMessage(
    appComponent: AppComponent,
    aiChatComponent: AIChatComponent,
    robotError: MessageUiModel.RobotError,
) {
    val conversation by aiChatComponent.conversation.collectAsState()
    val allEngines by aiChatComponent.allEngines.collectAsState()
    val errorEngine = remember(
        robotError.engineName,
        robotError.requestProtocol,
        allEngines,
        conversation.engine,
    ) {
        if (robotError.engineName.isBlank()) {
            conversation.engine
        } else {
            allEngines.firstOrNull { candidate ->
                candidate.name.equals(robotError.engineName, ignoreCase = true) &&
                    (robotError.requestProtocol.isBlank() ||
                        candidate.requestProtocol.name.equals(robotError.requestProtocol, ignoreCase = true))
            } ?: allEngines.firstOrNull { candidate ->
                candidate.name.equals(robotError.engineName, ignoreCase = true)
            } ?: conversation.engine
        }
    }
    val isDirectRequest = AiRequestUrlResolver.shouldUseDirectRequest(errorEngine)
    val retryTarget: () -> Unit = {
        aiChatComponent.retryMessage(robotError.completionId)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .flatGlassCardSegment(
                segment = GlassCardSegment.Middle,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        ChatErrorCard(
            error = robotError.error,
            onRetry = retryTarget,
            onGetPoints = {
                appComponent.onNavigate(Screen.BuyCoffee())
            },
            onSwitchModel = { appComponent.showAIModelsModalSheet() },
            onLogin = if (isDirectRequest) {
                null
            } else {
                {
                    ActionUtils.showLogin(source = "ChatErrorMessage", force = true) {
                        retryTarget()
                    }
                }
            },
            onConfigureEngine = if (isDirectRequest) {
                {
                    appComponent.showAIChatSettings(
                        Screen.AISettings.Type.EngineDetail(
                            engineName = errorEngine.name,
                            requestProtocol = errorEngine.requestProtocol.name,
                        )
                    )
                }
            } else {
                null
            },
            onVerifyContact = {
                AppEventBus.emit(
                    VerifyContactEvent(
                        source = "ChatErrorMessage",
                        onSuccess = retryTarget,
                    )
                )
            },
        )
    }
}

@Composable
fun LoadingStateContent() {
    AILoadingRow()
}

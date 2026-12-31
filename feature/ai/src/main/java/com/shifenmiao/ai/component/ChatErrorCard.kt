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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.error.AiChatError
import com.shifenmiao.ai.error.AiChatErrorKind
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Block
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountWallet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDropDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDropUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLogin
import com.t8rin.imagetoolbox.core.resources.icons.line.LineServerModels
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWifiError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWifiOff
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * AI 聊天错误卡片。
 *
 * 三段式：本地化的"是什么"标题 + 本地化正文 / 后台原文 + 可折叠技术详情。
 * 重试永远可用；积分不足时给"获取积分"，服务端/未知错误时给"切换模型"。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatErrorCard(
    error: AiChatError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onGetPoints: (() -> Unit)? = null,
    onSwitchModel: (() -> Unit)? = null,
    onLogin: (() -> Unit)? = null,
    onConfigureEngine: (() -> Unit)? = null,
    onVerifyContact: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    var showDetails by remember(error) { mutableStateOf(false) }
    val detailText = remember(error) { error.detailText() }
    val motionScheme = MaterialTheme.motionScheme

    Column(modifier = modifier.fillMaxWidth()) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.errorContainer,
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = error.kind.icon(),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(error.kind.titleRes),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Spacer(Modifier.height(8.dp))
                SelectionContainer {
                    Text(
                        text = error.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                if (error.hint.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = error.hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                alignItems(FlexAlignItems.Center)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            GlassTonalButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = 36.dp),
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.ai_stream_answer_retry),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                )
            }

            if (error.kind == AiChatErrorKind.AUTH && onLogin != null) {
                GlassTextButton(
                    onClick = onLogin,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(
                        text = stringResource(R.string.login_button_text),
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (error.kind == AiChatErrorKind.AUTH && onConfigureEngine != null) {
                GlassTextButton(
                    onClick = onConfigureEngine,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ai_chat_engine_unavailable_configure_token),
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (error.code == "CONTACT_VERIFICATION_REQUIRED" && onVerifyContact != null) {
                GlassTextButton(
                    onClick = onVerifyContact,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ai_chat_error_action_verify),
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (error.kind == AiChatErrorKind.POINTS && onGetPoints != null) {
                GlassTextButton(
                    onClick = onGetPoints,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ai_chat_error_action_get_points),
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (error.kind.switchesModelOnFailure && onSwitchModel != null) {
                GlassTextButton(
                    onClick = onSwitchModel,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ai_chat_error_action_switch_model),
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            GlassTextButton(
                onClick = { showDetails = !showDetails },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                Text(
                    text = stringResource(
                        if (showDetails) {
                            R.string.ai_chat_error_details_hide
                        } else {
                            R.string.ai_chat_error_details
                        }
                    ),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Icon(
                    imageVector = if (showDetails) {
                        Icons.Outlined.LineArrowDropUp
                    } else {
                        Icons.Outlined.LineArrowDropDown
                    },
                    contentDescription = null,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        AnimatedVisibility(
            visible = showDetails,
            enter = fadeIn(motionScheme.defaultEffectsSpec()) +
                expandVertically(motionScheme.defaultSpatialSpec()),
            exit = fadeOut(motionScheme.defaultEffectsSpec()) +
                shrinkVertically(motionScheme.defaultSpatialSpec()),
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    SelectionContainer {
                        Text(
                            text = detailText,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState()),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GlassIconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(detailText))
                            AppToastHost.showToast(R.string.ai_chat_error_copied)
                        },
                        showBackground = false,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.ai_chat_error_copy),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun AiChatError.detailText(): String {
    if (technicalDetail.isNotBlank()) return technicalDetail
    return buildString {
        statusCode?.let { append("HTTP ").append(it) }
        if (!code.isNullOrBlank()) {
            if (isNotEmpty()) append(" · ")
            append(code)
        }
    }.ifBlank { message }
}

private val AiChatErrorKind.switchesModelOnFailure: Boolean
    get() = this in setOf(
        AiChatErrorKind.SERVER,
        AiChatErrorKind.UNKNOWN,
        AiChatErrorKind.CLIENT,
        AiChatErrorKind.EMPTY_RESPONSE,
        AiChatErrorKind.CONTENT_FILTERED,
    )

private fun AiChatErrorKind.icon(): ImageVector = when (this) {
    AiChatErrorKind.OFFLINE -> Icons.Outlined.LineWifiOff
    AiChatErrorKind.NETWORK -> Icons.Outlined.LineWifiError
    AiChatErrorKind.TIMEOUT -> Icons.Outlined.LineTimer
    AiChatErrorKind.AUTH -> Icons.Outlined.LineLogin
    AiChatErrorKind.POINTS, AiChatErrorKind.PAYMENT -> Icons.Outlined.LineAccountWallet
    AiChatErrorKind.FORBIDDEN -> Icons.Outlined.LineLock
    AiChatErrorKind.RATE_LIMITED -> Icons.Outlined.LineAccessTime
    AiChatErrorKind.CONTENT_FILTERED -> Icons.Rounded.Block
    AiChatErrorKind.SERVER -> Icons.Outlined.LineServerModels
    AiChatErrorKind.EMPTY_RESPONSE -> Icons.Outlined.LineInfo
    AiChatErrorKind.INTERRUPTED -> Icons.Outlined.LineWifiError
    AiChatErrorKind.CLIENT, AiChatErrorKind.UNKNOWN -> Icons.Outlined.LineError
}

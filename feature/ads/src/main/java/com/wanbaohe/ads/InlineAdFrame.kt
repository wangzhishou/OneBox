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

package com.wanbaohe.ads

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.ScreenParams
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBusiness
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/** 外框水平总内边距（左右各 10dp），供各渠道控制器按内框可用宽度计算确定尺寸。 */
internal const val INLINE_AD_FRAME_HORIZONTAL_INSET_DP = 20f

/** 加载超时宽限：超时未回包先平滑切至自绘「虚位以待」卡片，避免弱网长时间空转骨架；后续就绪仍可无缝淡入。 */
internal const val INLINE_AD_LOAD_FALLBACK_TIMEOUT_MS = 5_500L

internal val InlineAdOuterShape = RoundedCornerShape(20.dp)
internal val InlineAdInnerShape = RoundedCornerShape(14.dp)

internal enum class InlineAdSlotPhase {
    /** 正在加载：固定高度柔和液态玻璃骨架（CLS = 0）。 */
    LOADING,

    /** 广告已就绪：原位淡入真实广告内容（CLS = 0）。 */
    READY,

    /** 无填充/失败/超时/已关闭：原位淡入自绘「虚位以待 · 联系商务」玻璃卡片（CLS = 0）。 */
    FALLBACK,
}

/**
 * 统一零跳动液态玻璃广告画框：
 * - 外层固定使用 `GlassStyle.Thin` + `surfaceContainer`，与主列表液态玻璃胶囊同宗同源；
 * - 中间广告槽锁定确定高度 [contentHeight]，在 [InlineAdSlotPhase.LOADING] / [InlineAdSlotPhase.READY] /
 *   [InlineAdSlotPhase.FALLBACK] 三态之间只做原位淡入淡出，杜绝列表抖动；
 * - 底部间隔 10dp 挂载醒目的「任意打赏，永久免广告」行动条，物理隔离广告触控区。
 */
@Composable
internal fun InlineAdGlassFrame(
    phase: InlineAdSlotPhase,
    format: InlineAdFormat,
    contentHeight: Dp,
    showVipPromo: Boolean,
    modifier: Modifier = Modifier,
    readyContent: @Composable () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = InlineAdOuterShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(contentHeight),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = {
                        fadeIn(motion.defaultEffectsSpec()) togetherWith
                            fadeOut(motion.fastEffectsSpec())
                    },
                    contentAlignment = Alignment.Center,
                    label = "InlineAdPhase",
                ) { targetPhase ->
                    when (targetPhase) {
                        InlineAdSlotPhase.LOADING -> InlineAdLoadingSkeleton(
                            format = format,
                            modifier = Modifier.fillMaxSize(),
                        )

                        InlineAdSlotPhase.READY -> readyContent()

                        InlineAdSlotPhase.FALLBACK -> InlineAdBusinessFallbackCard(
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            if (showVipPromo) {
                InlineAdVipPromoFooter()
            }
        }
    }
}

/**
 * 柔和液态玻璃骨架：按原生卡片或 Banner 的最终几何比例占位，加载完成淡入时视觉连贯。
 */
@Composable
private fun InlineAdLoadingSkeleton(
    format: InlineAdFormat,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "InlineAdSkeletonShimmer")
    val progress by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "InlineAdSkeletonProgress",
    )
    val baseColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f)
    val highlightColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.125f)

    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Regular,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = InlineAdInnerShape,
    ) {
        val shimmerModifier = Modifier
            .fillMaxSize()
            .clip(InlineAdInnerShape)
            .drawBehind {
                val width = size.width.coerceAtLeast(1f)
                val startX = width * (progress - 0.45f)
                val endX = width * (progress + 0.45f)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(baseColor, highlightColor, baseColor),
                        start = Offset(startX, 0f),
                        end = Offset(endX, size.height),
                    ),
                )
            }

        Box(modifier = shimmerModifier.padding(10.dp)) {
            if (format == InlineAdFormat.CARD) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(124.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(highlightColor),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(highlightColor),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.78f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(highlightColor),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.95f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(baseColor),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(baseColor),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(28.dp)
                                    .clip(CircleShape)
                                    .background(highlightColor),
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(128.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(highlightColor),
                    )
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(baseColor),
                    )
                }
            }
        }
    }
}

/**
 * 广告无填充/失败/超时时的自绘液态玻璃占位卡：「虚位以待 · 联系商务」。
 *
 * 与真实广告槽保持 1:1 相同高度（CLS = 0），点击复用 AI 助手中心同款商务合作文档链接，
 * 支持通过 RemoteConfig `helpBlogDocumentIds["HomeFeedAdBusiness"]` / `["AIAssistantHub"]` 动态覆写，
 * 若远端显式留空则优雅回落至「联系我们」页。
 */
@Composable
private fun InlineAdBusinessFallbackCard(
    modifier: Modifier = Modifier,
) {
    val onNavigate = LocalOnNavigate.current
    val glowPrimary = MaterialTheme.colorScheme.primaryContainer
    val glowTertiary = MaterialTheme.colorScheme.tertiaryContainer

    GlassSurface(
        onClick = { onNavigate(resolveBusinessCooperationScreen()) },
        modifier = modifier,
        shape = InlineAdInnerShape,
        pressedShape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        style = GlassStyle.Regular,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowPrimary.copy(alpha = 0.52f), glowPrimary.copy(alpha = 0f)),
                            center = Offset(size.width * 0.88f, size.height * 0.22f),
                            radius = size.maxDimension * 0.45f,
                        ),
                        radius = size.maxDimension * 0.45f,
                        center = Offset(size.width * 0.88f, size.height * 0.22f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowTertiary.copy(alpha = 0.36f), glowTertiary.copy(alpha = 0f)),
                            center = Offset(size.width * 0.14f, size.height * 0.92f),
                            radius = size.maxDimension * 0.36f,
                        ),
                        radius = size.maxDimension * 0.36f,
                        center = Offset(size.width * 0.14f, size.height * 0.92f),
                    )
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                GlassSurface(
                    style = GlassStyle.Thick,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = CircleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineBusiness,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.inline_ad_sponsor_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.inline_ad_placeholder_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.inline_ad_placeholder_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    GlassSurface(
                        style = GlassStyle.Thick,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.inline_ad_contact_business),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(0.dp))
            }
        }
    }
}

private const val BUSINESS_HELP_BLOG_KEY = "HomeFeedAdBusiness"
private const val ASSISTANT_HUB_HELP_BLOG_KEY = "AIAssistantHub"
private const val DEFAULT_DOMESTIC_BUSINESS_DOCUMENT_ID = "fhk8e3f7jtngr0ftzi7zrjv9"
private const val DEFAULT_OVERSEAS_BUSINESS_DOCUMENT_ID = "rw5t5j0behg5y4g8yj5yank6"

private fun resolveBusinessCooperationScreen(): Screen {
    val helpBlogIds = RemoteConfigStorage.getRemoteConfig().helpBlogDocumentIds
    val configured = (helpBlogIds?.get(BUSINESS_HELP_BLOG_KEY) ?: helpBlogIds?.get(ASSISTANT_HUB_HELP_BLOG_KEY))?.trim()
    val documentId = when {
        configured == null -> if (FlavorType.fromName().isOverseas) {
            DEFAULT_OVERSEAS_BUSINESS_DOCUMENT_ID
        } else {
            DEFAULT_DOMESTIC_BUSINESS_DOCUMENT_ID
        }
        configured.isEmpty() -> null
        else -> configured
    }
    return if (!documentId.isNullOrBlank()) {
        Screen.BlogDetail(ScreenParams(documentId = documentId))
    } else {
        Screen.AboutUs(showContactUs = true)
    }
}

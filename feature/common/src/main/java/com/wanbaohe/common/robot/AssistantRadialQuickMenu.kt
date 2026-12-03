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

package com.wanbaohe.common.robot

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePrompt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScanQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose

/** 统一的 AI 助手长按径向快捷动作枚举（应用内与跨 App 悬浮窗完全一致） */
enum class AssistantQuickActionType {
    NOTE,
    TODO,
    SCAN,
    TRANSLATE,
    DAILY_WHISPER,
    CLIPBOARD,
    SWITCH_SKIN,
    HIDE,
}

@Immutable
private data class RadialQuickActionItem(
    val type: AssistantQuickActionType,
    val icon: ImageVector,
    val label: String,
    val isDestructive: Boolean = false,
)

const val ASSISTANT_RADIAL_MENU_SIZE_DP = 276
private const val ASSISTANT_RADIAL_RADIUS_DP = 96f

/**
 * 统一的 AI 助手径向快捷菜单（采用全量 Glass 扁平风格，无硬描边/外阴影）。
 *
 * - 应用内叠加在机器人中心周围（带防出屏安全区夹紧）；
 * - 应用外直接嵌入 `FloatingRobotService` 悬浮窗，并在收起动画完成后通过 [onCollapseFinished] 通知缩窗防闪跳。
 */
@Composable
fun AssistantRadialQuickMenuContent(
    expanded: Boolean,
    onAction: (AssistantQuickActionType) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    menuSize: Dp = ASSISTANT_RADIAL_MENU_SIZE_DP.dp,
    onCollapseFinished: (() -> Unit)? = null,
    centerContent: @Composable () -> Unit = {},
) {
    val noteLabel = stringResource(CoreR.string.nav_notebook)
    val todoLabel = stringResource(CoreR.string.nav_todo_list)
    val scanLabel = stringResource(CoreR.string.nav_new_qr_code)
    val translateLabel = stringResource(CoreR.string.translator)
    val whisperLabel = stringResource(CoreR.string.robot_quick_daily_whisper)
    val clipboardLabel = stringResource(CoreR.string.robot_quick_clipboard)
    val switchSkinLabel = stringResource(CoreR.string.robot_quick_switch_skin)
    val hideLabel = stringResource(CoreR.string.robot_quick_hide)

    val actions = remember(
        noteLabel,
        todoLabel,
        scanLabel,
        translateLabel,
        whisperLabel,
        clipboardLabel,
        switchSkinLabel,
        hideLabel,
    ) {
        listOf(
            RadialQuickActionItem(
                type = AssistantQuickActionType.NOTE,
                icon = Icons.Outlined.LineNote,
                label = noteLabel,
            ),
            RadialQuickActionItem(
                type = AssistantQuickActionType.TODO,
                icon = Icons.Outlined.LineSchedule,
                label = todoLabel,
            ),
            RadialQuickActionItem(
                type = AssistantQuickActionType.SCAN,
                icon = Icons.Outlined.LineScanQrCode,
                label = scanLabel,
            ),
            RadialQuickActionItem(
                type = AssistantQuickActionType.TRANSLATE,
                icon = Icons.Rounded.Language,
                label = translateLabel,
            ),
            RadialQuickActionItem(
                type = AssistantQuickActionType.DAILY_WHISPER,
                icon = Icons.Outlined.LineMagic,
                label = whisperLabel,
            ),
            RadialQuickActionItem(
                type = AssistantQuickActionType.CLIPBOARD,
                icon = Icons.Outlined.LinePrompt,
                label = clipboardLabel,
            ),
            RadialQuickActionItem(
                type = AssistantQuickActionType.SWITCH_SKIN,
                icon = Icons.Outlined.LineTheme,
                label = switchSkinLabel,
            ),
            RadialQuickActionItem(
                type = AssistantQuickActionType.HIDE,
                icon = Icons.Outlined.LineClose,
                label = hideLabel,
                isDestructive = true,
            ),
        )
    }

    val expandProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "assistant_radial_menu_expand",
    )

    LaunchedEffect(expanded, expandProgress) {
        if (!expanded && expandProgress <= 0.01f) {
            onCollapseFinished?.invoke()
        }
    }

    val density = LocalDensity.current
    val radiusPx = with(density) { ASSISTANT_RADIAL_RADIUS_DP.dp.toPx() }

    Box(
        modifier = modifier.size(menuSize),
        contentAlignment = Alignment.Center,
    ) {
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        if (expandProgress > 0.02f) {
            val count = actions.size
            actions.forEachIndexed { index, item ->
                val angleRad = (-90.0 + index * (360.0 / count)) * PI / 180.0
                val offsetX = (cos(angleRad) * radiusPx * expandProgress).roundToInt()
                val offsetY = (sin(angleRad) * radiusPx * expandProgress).roundToInt()
                RadialActionGlassItem(
                    item = item,
                    progress = expandProgress,
                    onClick = { onAction(item.type) },
                    modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                )
            }
        }

        centerContent()
    }
}

@Composable
private fun RadialActionGlassItem(
    item: RadialQuickActionItem,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor: Color = if (item.isDestructive) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor: Color = if (item.isDestructive) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .scale(0.55f + 0.45f * progress)
            .alpha(progress.coerceIn(0f, 1f))
            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
            .clickable(onClick = onClick)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .glassBackground(
                    style = GlassStyle.Thick,
                    color = containerColor,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                modifier = Modifier.size(20.dp),
                tint = contentColor,
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = item.label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .glassBackground(
                    style = GlassStyle.Thick,
                    color = containerColor,
                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                )
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/**
 * 应用内径向菜单浮层：带全屏透明点击收起层，围绕机器人中心展开并自动夹紧在屏幕安全区内。
 */
@Composable
fun AnchoredRadialQuickMenuOverlay(
    expanded: Boolean,
    containerSize: IntSize,
    safeTopPx: Float,
    safeBottomPx: Float,
    anchorTopLeft: IntOffset,
    anchorSize: IntSize,
    onAction: (AssistantQuickActionType) -> Unit,
    onDismiss: () -> Unit,
) {
    if (containerSize.width <= 0 || containerSize.height <= 0 || anchorSize.width <= 0) return

    val density = LocalDensity.current
    val menuSizePx = with(density) { ASSISTANT_RADIAL_MENU_SIZE_DP.dp.toPx() }
    val marginPx = with(density) { 8.dp.toPx() }

    val centerX = anchorTopLeft.x + anchorSize.width / 2f
    val centerY = anchorTopLeft.y + anchorSize.height / 2f
    val maxX = (containerSize.width - menuSizePx - marginPx).coerceAtLeast(marginPx)
    val minY = safeTopPx + marginPx
    val maxY = (containerSize.height - safeBottomPx - menuSizePx - marginPx).coerceAtLeast(minY)
    val menuX = (centerX - menuSizePx / 2f).coerceIn(marginPx, maxX)
    val menuY = (centerY - menuSizePx / 2f).coerceIn(minY, maxY)

    Box(modifier = Modifier.fillMaxSize()) {
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        AssistantRadialQuickMenuContent(
            expanded = expanded,
            onAction = onAction,
            onDismiss = onDismiss,
            modifier = Modifier.offset { IntOffset(menuX.roundToInt(), menuY.roundToInt()) },
        )
    }
}

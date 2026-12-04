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

package com.wanbaohe.common.robot

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.robot.RobotPose
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePrompt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScanQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.wanbaohe.core.ui.widget.enhanced.OverlayScrimAlpha
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** 统一的 AI 助手长按快捷动作枚举（应用内与跨 App 悬浮窗完全一致） */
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
private data class KiteQuickActionItem(
    val type: AssistantQuickActionType,
    val icon: ImageVector,
    val label: String,
    val isDestructive: Boolean = false,
)

@Immutable
private data class KiteNodeSpec(
    val targetCenter: Offset,
    val phaseX: Float,
    val phaseY: Float,
    val phaseTilt: Float,
    val ampXPx: Float,
    val ampYPx: Float,
    val harmonicY: Int,
)

/** 判断空白区是否在助手左侧，以便决定举起左手还是右手牵风筝线 */
fun resolveKitesOnLeft(
    containerWidth: Int,
    anchorTopLeftX: Int,
    anchorWidth: Int,
): Boolean {
    if (containerWidth <= 0 || anchorWidth <= 0) return true
    val centerX = anchorTopLeftX + anchorWidth * 0.5f
    return centerX >= containerWidth * 0.5f
}

/**
 * 菜单展开期间让助手朝空白区举起单侧手臂牵住风筝线，并柔和注视漂浮按钮群。
 */
fun kiteHoldingPoseModifier(
    kitesOnLeft: Boolean,
    progress: Float,
): (RobotPose) -> RobotPose {
    val blend = progress.coerceIn(0f, 1f)
    return { pose ->
        val gentleSway = sin(pose.sparklePhase * 1.5f) * 6f
        val targetLeftArm = if (kitesOnLeft) 128f + gentleSway else 18f
        val targetRightArm = if (kitesOnLeft) -18f else -128f - gentleSway
        val targetHeadTilt = if (kitesOnLeft) -4.5f else 4.5f
        val targetLookX = if (kitesOnLeft) -0.14f else 0.14f

        pose.copy(
            leftArmAngleDeg = pose.leftArmAngleDeg + (targetLeftArm - pose.leftArmAngleDeg) * blend,
            rightArmAngleDeg = pose.rightArmAngleDeg + (targetRightArm - pose.rightArmAngleDeg) * blend,
            headTiltDeg = pose.headTiltDeg + (targetHeadTilt - pose.headTiltDeg) * blend,
            eyeLookXFraction = pose.eyeLookXFraction + (targetLookX - pose.eyeLookXFraction) * blend,
            happyEyeAlpha = maxOf(pose.happyEyeAlpha, 0.85f * blend),
        )
    }
}

/** 计算助手牵风筝线的手尖屏幕坐标（与 [kiteHoldingPoseModifier] 的 ±128° 抬臂骨骼几何一致） */
private fun resolveKiteHandAnchor(
    anchorTopLeft: IntOffset,
    anchorSize: IntSize,
    kitesOnLeft: Boolean,
): Offset {
    val handXFraction = if (kitesOnLeft) 0.135f else 0.865f
    val handYFraction = 0.495f
    return Offset(
        x = anchorTopLeft.x + anchorSize.width * handXFraction,
        y = anchorTopLeft.y + anchorSize.height * handYFraction,
    )
}

/**
 * 应用内「放风筝」快捷菜单浮层：
 * - 背景压暗参数对齐 `EnhancedAlertDialog`（配合 `AppContent` 的 `behindCreatePanel` 模糊底层业务视图）；
 * - 按钮自动散落在屏幕空白区并随微风轻柔漂浮，由曲线风筝线牵在助手手中。
 */
@Composable
fun AnchoredKiteQuickMenuOverlay(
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

    BackHandler(enabled = expanded, onBack = onDismiss)

    val useGlassBlur = isOverlayGlassAvailable()
    val targetScrimAlpha = if (useGlassBlur) OverlayScrimAlpha else 0.5f

    AssistantKiteQuickMenuStage(
        expanded = expanded,
        containerSize = containerSize,
        safeTopPx = safeTopPx,
        safeBottomPx = safeBottomPx,
        anchorTopLeft = anchorTopLeft,
        anchorSize = anchorSize,
        targetScrimAlpha = targetScrimAlpha,
        onAction = onAction,
        onDismiss = onDismiss,
    )
}

/**
 * 统一「放风筝」漂浮菜单舞台（应用内与跨 App 系统悬浮窗共享）：
 * - 收起且动画归零后完全移出组合树，日常待机零帧耗；
 * - 每次打开重新随机采样空白区坐标，并经碰撞松弛确保按钮互不重叠、风筝线不穿切其它按钮。
 */
@Composable
fun AssistantKiteQuickMenuStage(
    expanded: Boolean,
    containerSize: IntSize,
    safeTopPx: Float,
    safeBottomPx: Float,
    anchorTopLeft: IntOffset,
    anchorSize: IntSize,
    targetScrimAlpha: Float,
    onAction: (AssistantQuickActionType) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onCollapseFinished: (() -> Unit)? = null,
    robotOverlayContent: (@Composable () -> Unit)? = null,
) {
    var scatterSeed by remember { mutableIntStateOf(1) }
    var wasExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(expanded) {
        if (expanded && !wasExpanded) {
            scatterSeed += 1
        }
        wasExpanded = expanded
    }

    val expandProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = if (expanded) {
            spring(
                dampingRatio = 0.74f,
                stiffness = Spring.StiffnessMediumLow,
            )
        } else {
            tween(durationMillis = 210)
        },
        label = "assistant_kite_menu_expand",
    )

    LaunchedEffect(expanded, expandProgress) {
        if (!expanded && expandProgress <= 0.01f) {
            onCollapseFinished?.invoke()
        }
    }

    if (!expanded && expandProgress <= 0.005f) {
        return
    }

    val actions = rememberKiteQuickActions()
    val density = LocalDensity.current
    val kitesOnLeft = resolveKitesOnLeft(
        containerWidth = containerSize.width,
        anchorTopLeftX = anchorTopLeft.x,
        anchorWidth = anchorSize.width,
    )
    val handAnchor = resolveKiteHandAnchor(
        anchorTopLeft = anchorTopLeft,
        anchorSize = anchorSize,
        kitesOnLeft = kitesOnLeft,
    )

    // 打开期间冻结机器人基准坐标，防止微小动画抖动触发重新排布
    val frozenAnchorTopLeft = remember(scatterSeed) { anchorTopLeft }
    val frozenHandAnchor = remember(scatterSeed, containerSize, anchorSize) {
        resolveKiteHandAnchor(
            anchorTopLeft = frozenAnchorTopLeft,
            anchorSize = anchorSize,
            kitesOnLeft = resolveKitesOnLeft(containerSize.width, frozenAnchorTopLeft.x, anchorSize.width),
        )
    }

    val kiteSpecs = remember(
        scatterSeed,
        containerSize,
        safeTopPx,
        safeBottomPx,
        anchorSize,
        actions.size,
    ) {
        computeBlankSpaceKiteSpecs(
            count = actions.size,
            seed = scatterSeed,
            containerSize = containerSize,
            safeTopPx = safeTopPx,
            safeBottomPx = safeBottomPx,
            anchorTopLeft = frozenAnchorTopLeft,
            anchorSize = anchorSize,
            handAnchor = frozenHandAnchor,
            density = density,
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "assistant_kite_breeze")
    val breezePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "kite_breeze_phase",
    )

    val measuredSizes = remember { mutableStateMapOf<AssistantQuickActionType, IntSize>() }
    val defaultBtnW = with(density) { 108.dp.toPx() }
    val defaultBtnH = with(density) { 42.dp.toPx() }
    val edgePadPx = with(density) { 14.dp.toPx() }
    val sagLimitPx = with(density) { 26.dp.toPx() }
    val swayPx = with(density) { 4.5.dp.toPx() }
    val lineStrokePx = with(density) { 1.45.dp.toPx() }
    val knotRadiusPx = with(density) { 2.8.dp.toPx() }
    val spoolRadiusPx = with(density) { 4.2.dp.toPx() }

    val scrimColor = MaterialTheme.colorScheme.scrim
    val primaryLineTint = lerp(MaterialTheme.colorScheme.primaryContainer, Color.White, 0.38f)
    val endLineTint = lerp(MaterialTheme.colorScheme.secondaryContainer, Color.White, 0.45f)
    val stringPath = remember { Path() }

    val totalCount = actions.size.coerceAtLeast(1)

    Box(modifier = modifier.fillMaxSize()) {
        // 1. 全屏遮罩层（对齐 AlertDialog 压暗比例，点击空白收起）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor.copy(alpha = (targetScrimAlpha * expandProgress).coerceIn(0f, 0.7f)))
                .then(
                    if (expanded) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        )
                    } else {
                        Modifier
                    }
                ),
        )

        // 2. 单层轻量风筝线画布（二次贝塞尔柔韧垂弧 + 微风摆动，每帧复用同一 Path 零分配）
        Canvas(modifier = Modifier.fillMaxSize()) {
            val activeAlpha = expandProgress.coerceIn(0f, 1f)
            if (activeAlpha <= 0.02f) return@Canvas

            actions.forEachIndexed { index, action ->
                val spec = kiteSpecs.getOrNull(index) ?: return@forEachIndexed
                val itemProgress = staggeredItemProgress(expandProgress, index, totalCount)
                if (itemProgress <= 0.02f) return@forEachIndexed

                val floatDx = sin(breezePhase + spec.phaseX) * spec.ampXPx * itemProgress
                val floatDy = cos(breezePhase * spec.harmonicY + spec.phaseY) * spec.ampYPx * itemProgress

                val sizePx = measuredSizes[action.type]
                val btnW = (sizePx?.width?.toFloat() ?: defaultBtnW).coerceAtLeast(1f)
                val btnH = (sizePx?.height?.toFloat() ?: defaultBtnH).coerceAtLeast(1f)

                val clampedTargetX = spec.targetCenter.x.coerceIn(
                    edgePadPx + btnW * 0.5f,
                    (size.width - edgePadPx - btnW * 0.5f).coerceAtLeast(edgePadPx + btnW * 0.5f),
                )
                val currentCenter = Offset(
                    x = handAnchor.x + (clampedTargetX - handAnchor.x) * itemProgress + floatDx,
                    y = handAnchor.y + (spec.targetCenter.y - handAnchor.y) * itemProgress + floatDy,
                )

                val attachPoint = computeCapsuleEdgeAnchor(
                    center = currentCenter,
                    halfWidth = btnW * 0.5f,
                    halfHeight = btnH * 0.5f,
                    towards = handAnchor,
                )

                val span = hypot(attachPoint.x - handAnchor.x, attachPoint.y - handAnchor.y)
                if (span > 4f) {
                    val midX = (handAnchor.x + attachPoint.x) * 0.5f
                    val midY = (handAnchor.y + attachPoint.y) * 0.5f
                    val sagY = min(span * 0.12f, sagLimitPx) * itemProgress +
                        sin(breezePhase + spec.phaseTilt) * swayPx * itemProgress
                    val driftX = cos(breezePhase + spec.phaseX) * swayPx * 0.8f * itemProgress

                    stringPath.reset()
                    stringPath.moveTo(handAnchor.x, handAnchor.y)
                    stringPath.quadraticTo(
                        midX + driftX,
                        midY + sagY,
                        attachPoint.x,
                        attachPoint.y,
                    )

                    val lineAlpha = (0.58f * itemProgress).coerceIn(0f, 1f)
                    drawPath(
                        path = stringPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                primaryLineTint.copy(alpha = lineAlpha),
                                endLineTint.copy(alpha = lineAlpha * 0.78f),
                            ),
                            start = handAnchor,
                            end = attachPoint,
                        ),
                        style = Stroke(width = lineStrokePx, cap = StrokeCap.Round),
                    )

                    // 按钮端系绳小结
                    drawCircle(
                        color = endLineTint.copy(alpha = (0.78f * itemProgress).coerceIn(0f, 1f)),
                        radius = knotRadiusPx,
                        center = attachPoint,
                    )
                }
            }

            // 助手手心收线小光环
            drawCircle(
                color = primaryLineTint.copy(alpha = (0.72f * activeAlpha).coerceIn(0f, 1f)),
                radius = spoolRadiusPx * activeAlpha,
                center = handAnchor,
            )
        }

        // 3. 散落在空白处的 Glass 风筝胶囊按钮
        actions.forEachIndexed { index, item ->
            val spec = kiteSpecs.getOrNull(index) ?: return@forEachIndexed
            val itemProgress = staggeredItemProgress(expandProgress, index, totalCount)
            if (itemProgress > 0.01f) {
                val floatDx = sin(breezePhase + spec.phaseX) * spec.ampXPx * itemProgress
                val floatDy = cos(breezePhase * spec.harmonicY + spec.phaseY) * spec.ampYPx * itemProgress
                val floatTilt = sin(breezePhase + spec.phaseTilt) * 1.8f * itemProgress

                val sizePx = measuredSizes[item.type]
                val btnW = sizePx?.width?.toFloat() ?: defaultBtnW
                val btnH = sizePx?.height?.toFloat() ?: defaultBtnH

                val clampedTargetX = spec.targetCenter.x.coerceIn(
                    edgePadPx + btnW * 0.5f,
                    (containerSize.width - edgePadPx - btnW * 0.5f).coerceAtLeast(edgePadPx + btnW * 0.5f),
                )
                val centerX = handAnchor.x + (clampedTargetX - handAnchor.x) * itemProgress + floatDx
                val centerY = handAnchor.y + (spec.targetCenter.y - handAnchor.y) * itemProgress + floatDy

                KiteActionCapsule(
                    item = item,
                    progress = itemProgress,
                    tiltDeg = floatTilt,
                    onClick = { if (expanded) onAction(item.type) },
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (centerX - btnW * 0.5f).roundToInt(),
                                y = (centerY - btnH * 0.5f).roundToInt(),
                            )
                        }
                        .onSizeChanged { measured ->
                            if (measuredSizes[item.type] != measured) {
                                measuredSizes[item.type] = measured
                            }
                        },
                )
            }
        }

        // 4. 系统悬浮窗模式下将助手本体置于最上层，保持清晰不被遮挡
        robotOverlayContent?.invoke()
    }
}

@Composable
private fun KiteActionCapsule(
    item: KiteQuickActionItem,
    progress: Float,
    tiltDeg: Float,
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
    val badgeColor: Color = if (item.isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val badgeContentColor: Color = if (item.isDestructive) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    val clampedAlpha = progress.coerceIn(0f, 1f)
    val scale = 0.52f + 0.48f * progress

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = clampedAlpha
                rotationZ = tiltDeg
            }
            .height(42.dp)
            .glassBackground(
                style = GlassStyle.Thick,
                color = containerColor,
                shape = CircleShape,
            )
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 7.dp, end = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .glassBackground(
                    style = GlassStyle.Medium,
                    color = badgeColor,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                modifier = Modifier.size(16.dp),
                tint = badgeContentColor,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = item.label,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 112.dp),
        )
    }
}

@Composable
private fun rememberKiteQuickActions(): List<KiteQuickActionItem> {
    val noteLabel = stringResource(CoreR.string.nav_notebook)
    val todoLabel = stringResource(CoreR.string.nav_todo_list)
    val scanLabel = stringResource(CoreR.string.nav_new_qr_code)
    val translateLabel = stringResource(CoreR.string.translator)
    val whisperLabel = stringResource(CoreR.string.robot_quick_daily_whisper)
    val clipboardLabel = stringResource(CoreR.string.robot_quick_clipboard)
    val switchSkinLabel = stringResource(CoreR.string.robot_quick_switch_skin)
    val hideLabel = stringResource(CoreR.string.robot_quick_hide)

    return remember(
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
            KiteQuickActionItem(
                type = AssistantQuickActionType.NOTE,
                icon = Icons.Outlined.LineNote,
                label = noteLabel,
            ),
            KiteQuickActionItem(
                type = AssistantQuickActionType.TODO,
                icon = Icons.Outlined.LineSchedule,
                label = todoLabel,
            ),
            KiteQuickActionItem(
                type = AssistantQuickActionType.SCAN,
                icon = Icons.Outlined.LineScanQrCode,
                label = scanLabel,
            ),
            KiteQuickActionItem(
                type = AssistantQuickActionType.TRANSLATE,
                icon = Icons.Rounded.Language,
                label = translateLabel,
            ),
            KiteQuickActionItem(
                type = AssistantQuickActionType.DAILY_WHISPER,
                icon = Icons.Outlined.LineMagic,
                label = whisperLabel,
            ),
            KiteQuickActionItem(
                type = AssistantQuickActionType.CLIPBOARD,
                icon = Icons.Outlined.LinePrompt,
                label = clipboardLabel,
            ),
            KiteQuickActionItem(
                type = AssistantQuickActionType.SWITCH_SKIN,
                icon = Icons.Outlined.LineTheme,
                label = switchSkinLabel,
            ),
            KiteQuickActionItem(
                type = AssistantQuickActionType.HIDE,
                icon = Icons.Outlined.LineClose,
                label = hideLabel,
                isDestructive = true,
            ),
        )
    }
}

private fun staggeredItemProgress(
    masterProgress: Float,
    index: Int,
    totalCount: Int,
): Float {
    if (totalCount <= 1) return masterProgress
    val maxDelay = 0.21f
    val delay = (index.toFloat() / (totalCount - 1).toFloat()) * maxDelay
    val span = 1f - maxDelay
    return ((masterProgress - delay) / span).coerceAtLeast(0f)
}

/** 计算胶囊轮廓朝向手心锚点的精确切入点，让风筝线自然系在按钮边缘而非穿过文字 */
private fun computeCapsuleEdgeAnchor(
    center: Offset,
    halfWidth: Float,
    halfHeight: Float,
    towards: Offset,
): Offset {
    val dx = towards.x - center.x
    val dy = towards.y - center.y
    val dist = hypot(dx, dy)
    if (dist < 1f) return center

    val ux = dx / dist
    val uy = dy / dist
    // 椭圆近似胶囊外缘，简洁平滑且不会在圆弧与直线交界处跳变
    val rx = halfWidth.coerceAtLeast(1f)
    val ry = halfHeight.coerceAtLeast(1f)
    val denom = sqrt((ux * ux) / (rx * rx) + (uy * uy) / (ry * ry)).coerceAtLeast(1e-4f)
    val edgeT = 1f / denom
    return Offset(
        x = center.x + ux * edgeT,
        y = center.y + uy * edgeT,
    )
}

/**
 * 在屏幕空白区域生成带随机感且保证不重叠的 8 个风筝锚点：
 * 1. 自动朝远离助手的空白象限扇形展开（错落远近两层 + 随机扰动）；
 * 2. 经胶囊椭球斥力、助手避让框、风筝线防穿切与屏幕安全边距 28 轮松弛收敛。
 */
private fun computeBlankSpaceKiteSpecs(
    count: Int,
    seed: Int,
    containerSize: IntSize,
    safeTopPx: Float,
    safeBottomPx: Float,
    anchorTopLeft: IntOffset,
    anchorSize: IntSize,
    handAnchor: Offset,
    density: Density,
): List<KiteNodeSpec> {
    if (count <= 0) return emptyList()
    val rng = Random(seed * 9973 + 37)

    val halfBtnW = with(density) { 64.dp.toPx() }
    val halfBtnH = with(density) { 26.dp.toPx() }
    val edgePad = with(density) { 16.dp.toPx() }

    val minX = edgePad + halfBtnW
    val maxX = (containerSize.width - edgePad - halfBtnW).coerceAtLeast(minX)
    val minY = safeTopPx + with(density) { 14.dp.toPx() } + halfBtnH
    val maxY = (containerSize.height - safeBottomPx - with(density) { 22.dp.toPx() } - halfBtnH).coerceAtLeast(minY)

    val robotCenterX = anchorTopLeft.x + anchorSize.width * 0.5f
    val robotCenterY = anchorTopLeft.y + anchorSize.height * 0.5f

    val safeCenterX = (minX + maxX) * 0.5f
    val safeCenterY = (minY + maxY) * 0.5f

    // 将风筝群中心拉向屏幕空白处，但限制最大牵绳跨度，避免在大屏/长屏上飘得过远难单手触达
    val maxShiftX = with(density) { 250.dp.toPx() }
    val maxShiftY = with(density) { 245.dp.toPx() }
    val biasDx = (safeCenterX - robotCenterX).coerceIn(-maxShiftX, maxShiftX)
    val biasDy = (safeCenterY - robotCenterY).coerceIn(-maxShiftY, maxShiftY)

    val zoneCenterX = (robotCenterX + biasDx * 0.78f).coerceIn(minX, maxX)
    val zoneCenterY = (robotCenterY + biasDy * 0.82f).coerceIn(minY, maxY)

    val zoneHalfW = min((maxX - minX) * 0.5f, with(density) { 200.dp.toPx() }).coerceAtLeast(1f)
    val zoneHalfH = min((maxY - minY) * 0.5f, with(density) { 230.dp.toPx() }).coerceAtLeast(1f)

    val boxLeft = (zoneCenterX - zoneHalfW).coerceAtLeast(minX)
    val boxRight = (zoneCenterX + zoneHalfW).coerceAtMost(maxX).coerceAtLeast(boxLeft)
    val boxTop = (zoneCenterY - zoneHalfH).coerceAtLeast(minY)
    val boxBottom = (zoneCenterY + zoneHalfH).coerceAtMost(maxY).coerceAtLeast(boxTop)

    // 朝向空白区的主风向角，生成错落扇形初始分布
    val mainDirX = if (abs(zoneCenterX - handAnchor.x) < 8f && abs(zoneCenterY - handAnchor.y) < 8f) {
        0f
    } else {
        zoneCenterX - handAnchor.x
    }
    val mainDirY = if (abs(zoneCenterX - handAnchor.x) < 8f && abs(zoneCenterY - handAnchor.y) < 8f) {
        1f
    } else {
        zoneCenterY - handAnchor.y
    }
    val baseAngle = atan2(mainDirY, mainDirX)
    val nearCentered = hypot(zoneCenterX - robotCenterX, zoneCenterY - robotCenterY) < with(density) { 72.dp.toPx() }
    val fanSpread = if (nearCentered) (PI * 1.65).toFloat() else (PI * 0.88).toFloat()

    val innerRadius = with(density) { 126.dp.toPx() }
    val outerRadius = with(density) { 252.dp.toPx() }
    val radialJitter = with(density) { 36.dp.toPx() }

    val xs = FloatArray(count)
    val ys = FloatArray(count)
    val tierParity = rng.nextInt(2)

    for (i in 0 until count) {
        val fraction = if (count == 1) 0.5f else i.toFloat() / (count - 1).toFloat()
        val jitterAngle = (rng.nextFloat() - 0.5f) * (fanSpread / count.coerceAtLeast(2)) * 0.72f
        val angle = baseAngle - fanSpread * 0.5f + fanSpread * fraction + jitterAngle
        val baseR = if ((i + tierParity) % 2 == 0) innerRadius else outerRadius
        val r = (baseR + (rng.nextFloat() - 0.45f) * radialJitter * 2f).coerceAtLeast(innerRadius * 0.82f)

        xs[i] = (handAnchor.x + cos(angle) * r).coerceIn(boxLeft, boxRight)
        ys[i] = (handAnchor.y + sin(angle) * r).coerceIn(boxTop, boxBottom)
    }

    // 根据可用面积自适应斥力半径，小屏分屏下平滑收紧而不堆叠
    val boxArea = ((boxRight - boxLeft + halfBtnW * 2f) * (boxBottom - boxTop + halfBtnH * 2f)).coerceAtLeast(1f)
    val idealItemArea = (halfBtnW * 2.25f) * (halfBtnH * 2.55f) * count
    val tightness = sqrt((boxArea / idealItemArea).coerceIn(0.56f, 1f))

    val sepX = with(density) { 136.dp.toPx() } * tightness
    val sepY = with(density) { 62.dp.toPx() } * tightness
    val robotExclX = anchorSize.width * 0.54f + halfBtnW + with(density) { 10.dp.toPx() }
    val robotExclY = anchorSize.height * 0.50f + halfBtnH + with(density) { 10.dp.toPx() }
    val lineClearX = halfBtnW + with(density) { 10.dp.toPx() }
    val lineClearY = halfBtnH + with(density) { 10.dp.toPx() }

    repeat(28) {
        // 1. 按钮间椭球斥力（防重叠）
        for (i in 0 until count) {
            for (j in i + 1 until count) {
                var dx = xs[j] - xs[i]
                var dy = ys[j] - ys[i]
                if (abs(dx) < 0.5f && abs(dy) < 0.5f) {
                    dx = (rng.nextFloat() - 0.5f) * 4f
                    dy = if (j % 2 == 0) 3f else -3f
                }
                val nx = dx / sepX
                val ny = dy / sepY
                val distSq = nx * nx + ny * ny
                if (distSq < 1f) {
                    val dist = sqrt(distSq).coerceAtLeast(0.05f)
                    val push = (1f - dist) * 0.52f
                    val px = (nx / dist) * sepX * push
                    val py = (ny / dist) * sepY * push
                    xs[i] -= px
                    ys[i] -= py
                    xs[j] += px
                    ys[j] += py
                }
            }
        }

        // 2. 风筝线防穿切其它按钮（保持线条清爽不缠绕）
        for (i in 0 until count) {
            val sx = xs[i] - handAnchor.x
            val sy = ys[i] - handAnchor.y
            val segLenSq = sx * sx + sy * sy
            if (segLenSq < 100f) continue

            for (j in 0 until count) {
                if (i == j) continue
                val t = (((xs[j] - handAnchor.x) * sx + (ys[j] - handAnchor.y) * sy) / segLenSq)
                if (t <= 0.14f || t >= 0.86f) continue

                val closestX = handAnchor.x + sx * t
                val closestY = handAnchor.y + sy * t
                val ox = xs[j] - closestX
                val oy = ys[j] - closestY
                val enx = ox / lineClearX
                val eny = oy / lineClearY
                val dSq = enx * enx + eny * eny
                if (dSq < 1f) {
                    val segLen = sqrt(segLenSq)
                    // 沿风筝线法线推开挡路按钮
                    var perpX = -sy / segLen
                    var perpY = sx / segLen
                    if (perpX * ox + perpY * oy < 0f) {
                        perpX = -perpX
                        perpY = -perpY
                    }
                    val nudge = (1f - sqrt(dSq).coerceAtLeast(0.05f)) * with(density) { 9.dp.toPx() }
                    xs[j] += perpX * nudge
                    ys[j] += perpY * nudge
                    xs[i] -= perpX * nudge * 0.35f
                    ys[i] -= perpY * nudge * 0.35f
                }
            }
        }

        // 3. 避开助手自身区域并夹紧在屏幕安全区内
        for (i in 0 until count) {
            var rx = xs[i] - robotCenterX
            var ry = ys[i] - robotCenterY
            if (abs(rx) < 0.5f && abs(ry) < 0.5f) {
                rx = if (zoneCenterX < robotCenterX) -4f else 4f
                ry = 4f
            }
            val rnx = rx / robotExclX
            val rny = ry / robotExclY
            val rDistSq = rnx * rnx + rny * rny
            if (rDistSq < 1f) {
                val rDist = sqrt(rDistSq).coerceAtLeast(0.05f)
                val push = 1f - rDist
                xs[i] += (rnx / rDist) * robotExclX * push
                ys[i] += (rny / rDist) * robotExclY * push
            }

            xs[i] = xs[i].coerceIn(minX, maxX)
            ys[i] = ys[i].coerceIn(minY, maxY)
        }
    }

    return List(count) { index ->
        KiteNodeSpec(
            targetCenter = Offset(xs[index], ys[index]),
            phaseX = rng.nextFloat() * (2f * PI.toFloat()),
            phaseY = rng.nextFloat() * (2f * PI.toFloat()),
            phaseTilt = rng.nextFloat() * (2f * PI.toFloat()),
            ampXPx = with(density) { (3.5f + rng.nextFloat() * 3.5f).dp.toPx() },
            ampYPx = with(density) { (4.5f + rng.nextFloat() * 3.5f).dp.toPx() },
            harmonicY = if (index % 2 == 0) 1 else 2,
        )
    }
}

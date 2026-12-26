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
import androidx.compose.foundation.text.TextAutoSize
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.enhanced.OverlayScrimAlpha
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** 统一的 AI 助手「放风筝」快捷动作（复用 [QuickLaunchAction] + 助手自身控制项，应用内与跨 App 悬浮窗一致） */
sealed interface AssistantKiteAction {
    data class Launch(val action: QuickLaunchAction) : AssistantKiteAction
    data object OpenAssistantHub : AssistantKiteAction
    data object SwitchSkin : AssistantKiteAction
    data object RateApp : AssistantKiteAction
    data object Hide : AssistantKiteAction
}

@Immutable
private data class KiteQuickActionItem(
    val action: AssistantKiteAction,
    val icon: ImageVector,
    val label: String,
    val paletteIndex: Int? = null,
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
    onAction: (AssistantKiteAction) -> Unit,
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
    onAction: (AssistantKiteAction) -> Unit,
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
    val breezePhaseState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "kite_breeze_phase",
    )

    val measuredSizes = remember { mutableStateMapOf<AssistantKiteAction, IntSize>() }
    val defaultBtnW = with(density) { 104.dp.toPx() }
    val defaultBtnH = with(density) { 36.dp.toPx() }
    val edgePadPx = with(density) { 10.dp.toPx() }
    val topPadPx = with(density) { 10.dp.toPx() }
    val bottomPadPx = with(density) { 16.dp.toPx() }
    val sagLimitPx = with(density) { 22.dp.toPx() }
    val swayPx = with(density) { 3.6.dp.toPx() }
    val lineStrokePx = with(density) { 1.05.dp.toPx() }
    val knotRadiusPx = with(density) { 2.2.dp.toPx() }
    val spoolRadiusPx = with(density) { 3.8.dp.toPx() }

    val scrimColor = MaterialTheme.colorScheme.scrim
    val primaryLineTint = lerp(MaterialTheme.colorScheme.primaryContainer, Color.White, 0.38f)
    val endLineTint = lerp(MaterialTheme.colorScheme.secondaryContainer, Color.White, 0.45f)
    val stringPath = remember { Path() }
    val lineStroke = remember(lineStrokePx) { Stroke(width = lineStrokePx, cap = StrokeCap.Round) }
    // 所有风筝线从手心放射，用单实例径向渐变 Brush 替代每帧 22 次 linearGradient + listOf 分配
    val lineBrush = remember(primaryLineTint, endLineTint, handAnchor, containerSize) {
        val radius = max(containerSize.width, containerSize.height).toFloat().coerceAtLeast(1f)
        Brush.radialGradient(
            colors = listOf(
                primaryLineTint.copy(alpha = 0.42f),
                endLineTint.copy(alpha = 0.42f * 0.65f),
            ),
            center = handAnchor,
            radius = radius,
        )
    }

    val totalCount = actions.size.coerceAtLeast(1)

    // 画线与胶囊定位共用同一套安全区夹紧中心，确保任何动画/微风相位下均不出屏且线端严丝合缝
    fun resolveKiteCenter(
        spec: KiteNodeSpec,
        itemProgress: Float,
        breezePhase: Float,
        btnW: Float,
        btnH: Float,
        containerW: Float,
        containerH: Float,
    ): Offset {
        val floatDx = sin(breezePhase + spec.phaseX) * spec.ampXPx * itemProgress
        val floatDy = cos(breezePhase * spec.harmonicY + spec.phaseY) * spec.ampYPx * itemProgress

        val minCenterX = edgePadPx + btnW * 0.5f
        val maxCenterX = (containerW - edgePadPx - btnW * 0.5f).coerceAtLeast(minCenterX)
        val minCenterY = safeTopPx + topPadPx + btnH * 0.5f
        val maxCenterY = (containerH - safeBottomPx - bottomPadPx - btnH * 0.5f).coerceAtLeast(minCenterY)

        val clampedTargetX = spec.targetCenter.x.coerceIn(minCenterX, maxCenterX)
        val clampedTargetY = spec.targetCenter.y.coerceIn(minCenterY, maxCenterY)
        val rawX = handAnchor.x + (clampedTargetX - handAnchor.x) * itemProgress + floatDx
        val rawY = handAnchor.y + (clampedTargetY - handAnchor.y) * itemProgress + floatDy
        return Offset(
            x = rawX.coerceIn(minCenterX, maxCenterX),
            y = rawY.coerceIn(minCenterY, maxCenterY),
        )
    }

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

        // 2. 单层轻量风筝线画布（复用 Path / Brush / Stroke，绘制期零临时对象分配）
        Canvas(modifier = Modifier.fillMaxSize()) {
            val activeAlpha = expandProgress.coerceIn(0f, 1f)
            if (activeAlpha <= 0.02f) return@Canvas
            val breezePhase = breezePhaseState.value

            actions.forEachIndexed { index, action ->
                val spec = kiteSpecs.getOrNull(index) ?: return@forEachIndexed
                val itemProgress = staggeredItemProgress(expandProgress, index, totalCount)
                if (itemProgress <= 0.02f) return@forEachIndexed

                val sizePx = measuredSizes[action.action]
                val btnW = (sizePx?.width?.toFloat() ?: defaultBtnW).coerceAtLeast(1f)
                val btnH = (sizePx?.height?.toFloat() ?: defaultBtnH).coerceAtLeast(1f)
                val currentCenter = resolveKiteCenter(
                    spec = spec,
                    itemProgress = itemProgress,
                    breezePhase = breezePhase,
                    btnW = btnW,
                    btnH = btnH,
                    containerW = size.width,
                    containerH = size.height,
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

                    val clampedProgress = itemProgress.coerceIn(0f, 1f)
                    drawPath(
                        path = stringPath,
                        brush = lineBrush,
                        alpha = clampedProgress,
                        style = lineStroke,
                    )

                    // 按钮端系绳小结
                    drawCircle(
                        color = endLineTint,
                        radius = knotRadiusPx,
                        center = attachPoint,
                        alpha = 0.64f * clampedProgress,
                    )
                }
            }

            // 助手手心收线小光环
            drawCircle(
                color = primaryLineTint,
                radius = spoolRadiusPx * activeAlpha,
                center = handAnchor,
                alpha = 0.72f * activeAlpha,
            )
        }

        // 3. 散落在空白处的 Glass 风筝胶囊按钮（在 placement / draw 阶段读 breezePhaseState，展开后飘动期零重组）
        actions.forEachIndexed { index, item ->
            val spec = kiteSpecs.getOrNull(index) ?: return@forEachIndexed
            val itemProgress = staggeredItemProgress(expandProgress, index, totalCount)
            if (itemProgress > 0.01f) {
                KiteActionCapsule(
                    item = item,
                    progress = itemProgress,
                    tiltDegProvider = { sin(breezePhaseState.value + spec.phaseTilt) * 1.8f * itemProgress },
                    onClick = { if (expanded) onAction(item.action) },
                    modifier = Modifier
                        .offset {
                            val sizePx = measuredSizes[item.action]
                            val btnW = sizePx?.width?.toFloat() ?: defaultBtnW
                            val btnH = sizePx?.height?.toFloat() ?: defaultBtnH
                            val currentCenter = resolveKiteCenter(
                                spec = spec,
                                itemProgress = itemProgress,
                                breezePhase = breezePhaseState.value,
                                btnW = btnW,
                                btnH = btnH,
                                containerW = containerSize.width.toFloat(),
                                containerH = containerSize.height.toFloat(),
                            )
                            IntOffset(
                                x = (currentCenter.x - btnW * 0.5f).roundToInt(),
                                y = (currentCenter.y - btnH * 0.5f).roundToInt(),
                            )
                        }
                        .onSizeChanged { measured ->
                            if (measuredSizes[item.action] != measured) {
                                measuredSizes[item.action] = measured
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
    tiltDegProvider: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tonalPalette = item.paletteIndex?.let { TonalCardPaletteDefaults.forIndex(it) }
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
    val badgeColor: Color = when {
        item.isDestructive -> MaterialTheme.colorScheme.error
        tonalPalette != null -> tonalPalette.containerColor
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeContentColor: Color = when {
        item.isDestructive -> MaterialTheme.colorScheme.onError
        tonalPalette != null -> tonalPalette.iconContentColor
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    val clampedAlpha = progress.coerceIn(0f, 1f)
    val scale = 0.56f + 0.44f * progress

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = clampedAlpha
                rotationZ = tiltDegProvider()
            }
            .height(36.dp)
            .glassBackground(
                style = GlassStyle.Thick,
                color = containerColor,
                shape = CircleShape,
            )
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 5.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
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
                modifier = Modifier.size(14.5.dp),
                tint = badgeContentColor,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = item.label,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 9.5.sp,
                maxFontSize = 12.sp,
                stepSize = 0.5.sp,
            ),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 78.dp),
        )
    }
}

@Composable
private fun rememberKiteQuickActions(): List<KiteQuickActionItem> {
    val allEntries = QuickLaunchAction.allEntries
    val launchLabels = allEntries.map { stringResource(it.labelRes) }
    val hubLabel = stringResource(CoreR.string.profile_item_daily_whisper)
    val switchSkinLabel = stringResource(CoreR.string.robot_quick_switch_skin)
    val rateAppLabel = stringResource(CoreR.string.profile_item_rate_app)
    val hideLabel = stringResource(CoreR.string.robot_quick_hide)

    return remember(launchLabels, hubLabel, switchSkinLabel, rateAppLabel, hideLabel) {
        buildList(allEntries.size + 4) {
            // 收起、换肤与助手中心贴近助手手边，方便单手控制；其后按统一注册表全量 20 项由近及远铺满空白区
            add(
                KiteQuickActionItem(
                    action = AssistantKiteAction.Hide,
                    icon = Icons.Outlined.LineClose,
                    label = hideLabel,
                    isDestructive = true,
                ),
            )
            add(
                KiteQuickActionItem(
                    action = AssistantKiteAction.OpenAssistantHub,
                    icon = Icons.Outlined.LineMagic,
                    label = hubLabel,
                ),
            )
            add(
                KiteQuickActionItem(
                    action = AssistantKiteAction.SwitchSkin,
                    icon = Icons.Outlined.LineTheme,
                    label = switchSkinLabel,
                ),
            )
            add(
                KiteQuickActionItem(
                    action = AssistantKiteAction.RateApp,
                    icon = Icons.Outlined.LineStar,
                    label = rateAppLabel,
                ),
            )
            allEntries.forEachIndexed { index, action ->
                add(
                    KiteQuickActionItem(
                        action = AssistantKiteAction.Launch(action),
                        icon = action.icon,
                        label = launchLabels[index],
                        paletteIndex = index,
                    ),
                )
            }
        }
    }
}

private fun staggeredItemProgress(
    masterProgress: Float,
    index: Int,
    totalCount: Int,
): Float {
    if (totalCount <= 1) return masterProgress.coerceIn(0f, 1.04f)
    val maxDelay = 0.28f
    val delay = (index.toFloat() / (totalCount - 1).toFloat()) * maxDelay
    val span = 1f - maxDelay
    // 严格封顶：禁止因交错除数 span < 1 把靠前节点的位移与缩放放大到 > 1（避免向外炸出屏幕）
    val base = ((masterProgress.coerceAtMost(1f) - delay) / span).coerceIn(0f, 1f)
    val springOvershoot = (masterProgress - 1f).coerceIn(0f, 0.04f)
    return base + springOvershoot * base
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
 * 在全屏空白安全区生成带自然错落感且保证互不重叠的满屏风筝群锚点（支持全量 22 项）：
 * 1. 按屏幕宽自适应列数（竖屏 3 列、平板/横屏 4~5 列）构建交错蜂窝槽位，自动剔除助手本体保护区；
 * 2. 槽位按到助手手心距离由近到远排序分配（收起/换肤与高频入口优先贴近手边，低频项自然向外舒展）；
 * 3. 叠加微幅随机扰动并经 18 轮椭球斥力松弛 + 助手避让 + 安全区夹紧，保证每次放飞灵动且零重叠。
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

    val halfBtnW = with(density) { 54.dp.toPx() }
    val halfBtnH = with(density) { 19.dp.toPx() }
    val edgePad = with(density) { 10.dp.toPx() }

    val minX = edgePad + halfBtnW
    val maxX = (containerSize.width - edgePad - halfBtnW).coerceAtLeast(minX)
    val minY = safeTopPx + with(density) { 10.dp.toPx() } + halfBtnH
    val maxY = (containerSize.height - safeBottomPx - with(density) { 14.dp.toPx() } - halfBtnH).coerceAtLeast(minY)

    val usableW = (maxX - minX).coerceAtLeast(1f)
    val usableH = (maxY - minY).coerceAtLeast(1f)
    val containerWidthDp = containerSize.width / density.density

    val robotCenterX = anchorTopLeft.x + anchorSize.width * 0.5f
    val robotCenterY = anchorTopLeft.y + anchorSize.height * 0.5f
    val robotExclX = anchorSize.width * 0.48f + halfBtnW + with(density) { 8.dp.toPx() }
    val robotExclY = anchorSize.height * 0.46f + halfBtnH + with(density) { 8.dp.toPx() }

    fun isInsideRobotExclusion(x: Float, y: Float): Boolean {
        val nx = (x - robotCenterX) / robotExclX
        val ny = (y - robotCenterY) / robotExclY
        return nx * nx + ny * ny < 0.92f
    }

    val cols = when {
        containerWidthDp >= 720f -> 5
        containerWidthDp >= 520f -> 4
        else -> 3
    }
    val baseRows = ceil(count.toFloat() / cols.toFloat()).toInt() + 1
    val parityShiftSign = if (seed % 2 == 0) 1f else -1f

    // 生成覆盖全屏的交错槽位；若因避开助手导致有效槽位不足，则自动加密行数
    var chosenSlots: List<Offset> = emptyList()
    var finalRows = baseRows
    for (rows in baseRows..(baseRows + 5)) {
        finalRows = rows
        val stepX = if (cols > 1) usableW / (cols - 1) else 0f
        val stepY = if (rows > 1) usableH / (rows - 1) else 0f
        val staggerX = min(stepX * 0.14f, with(density) { 14.dp.toPx() })
        val jitterX = min(stepX * 0.08f, with(density) { 8.dp.toPx() })
        val jitterY = min(stepY * 0.18f, with(density) { 13.dp.toPx() })

        val valid = ArrayList<Offset>(rows * cols)
        for (r in 0 until rows) {
            val rowStagger = if (r % 2 == 0) staggerX * parityShiftSign else -staggerX * parityShiftSign
            val baseY = if (rows > 1) minY + r * stepY else (minY + maxY) * 0.5f
            for (c in 0 until cols) {
                val baseX = if (cols > 1) minX + c * stepX else (minX + maxX) * 0.5f
                // 边缘列只向内轻错位，避免被夹紧后贴齐成死板竖直线
                val edgeAdjustedStagger = when (c) {
                    0 -> if (rowStagger > 0f) rowStagger else rowStagger * 0.25f
                    cols - 1 -> if (rowStagger < 0f) rowStagger else rowStagger * 0.25f
                    else -> rowStagger
                }
                val x = (baseX + edgeAdjustedStagger + (rng.nextFloat() - 0.5f) * 2f * jitterX)
                    .coerceIn(minX, maxX)
                val y = (baseY + (rng.nextFloat() - 0.5f) * 2f * jitterY)
                    .coerceIn(minY, maxY)
                if (!isInsideRobotExclusion(x, y)) {
                    valid.add(Offset(x, y))
                }
            }
        }
        if (valid.size >= count) {
            chosenSlots = valid
            break
        }
        chosenSlots = valid
    }

    // 极端窄矮窗口兜底：若仍少于 count，按安全区均匀补足
    if (chosenSlots.size < count) {
        val fallback = ArrayList(chosenSlots)
        while (fallback.size < count) {
            val fx = minX + rng.nextFloat() * usableW
            val fy = minY + rng.nextFloat() * usableH
            fallback.add(Offset(fx, fy))
        }
        chosenSlots = fallback
    }

    // 按到助手手心距离由近到远排序，优先保留最近且舒展的 count 个槽位
    val sortedSlots = chosenSlots
        .sortedBy { slot -> hypot(slot.x - handAnchor.x, slot.y - handAnchor.y) }
        .take(count)

    val xs = FloatArray(count) { sortedSlots[it].x }
    val ys = FloatArray(count) { sortedSlots[it].y }

    val stepXRef = if (cols > 1) usableW / (cols - 1) else usableW
    val stepYRef = if (finalRows > 1) usableH / (finalRows - 1) else usableH
    val sepX = min(with(density) { 116.dp.toPx() }, stepXRef * 0.94f).coerceAtLeast(halfBtnW * 1.45f)
    val sepY = min(with(density) { 46.dp.toPx() }, stepYRef * 0.88f).coerceAtLeast(halfBtnH * 1.65f)

    repeat(18) {
        // 1. 胶囊间椭球斥力（严格防重叠）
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
                    val push = (1f - dist) * 0.48f
                    val px = (nx / dist) * sepX * push
                    val py = (ny / dist) * sepY * push
                    xs[i] -= px
                    ys[i] -= py
                    xs[j] += px
                    ys[j] += py
                }
            }
        }

        // 2. 避开助手自身区域并夹紧在屏幕安全区内
        for (i in 0 until count) {
            var rx = xs[i] - robotCenterX
            var ry = ys[i] - robotCenterY
            if (abs(rx) < 0.5f && abs(ry) < 0.5f) {
                rx = if (robotCenterX > (minX + maxX) * 0.5f) -4f else 4f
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
            ampXPx = with(density) { (2.2f + rng.nextFloat() * 2.0f).dp.toPx() },
            ampYPx = with(density) { (2.8f + rng.nextFloat() * 2.2f).dp.toPx() },
            harmonicY = if (index % 2 == 0) 1 else 2,
        )
    }
}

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

package com.wanbaohe.core.ui.widget.enhanced

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.animation.FancyTransitionEasing
import com.wanbaohe.core.ui.utils.helper.PredictiveBackObserver
import com.wanbaohe.core.ui.utils.provider.ProvideContainerDefaults
import com.wanbaohe.core.ui.widget.modifier.CornerSides
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.drawHorizontalStroke
import com.wanbaohe.core.ui.widget.modifier.materialShadow
import com.wanbaohe.core.ui.widget.modifier.only
import com.t8rin.modalsheet.ModalBottomSheetValue
import com.t8rin.modalsheet.ModalSheet
import com.t8rin.modalsheet.rememberModalBottomSheetState

@Composable
fun EnhancedModalBottomSheet(
    nestedScrollEnabled: Boolean = false,
    cancelable: Boolean = true,
    dragHandle: @Composable ColumnScope.() -> Unit = { EnhancedModalSheetDragHandle() },
    visible: Boolean,
    onDismiss: (Boolean) -> Unit,
    onHidden: (() -> Unit)? = null,
    sheetContent: @Composable ColumnScope.() -> Unit,
) {
    EnhancedModalSheetImpl(
        cancelable = cancelable,
        nestedScrollEnabled = nestedScrollEnabled,
        dragHandle = dragHandle,
        visible = visible,
        onVisibleChange = onDismiss,
        onHidden = onHidden,
        content = sheetContent
    )
}

/**
 * 统一头部重载:顶部 DragHandle + 居中标题 + 右上角关闭(样式对齐图文「编辑文字」面板)。
 * [confirmButton] 非空时在底部追加操作栏(取消/保存等),标题不再占用底栏。
 * [onClose] 覆盖关闭按钮行为;默认 `onDismiss(false)`。
 */
@Composable
fun EnhancedModalBottomSheet(
    visible: Boolean,
    onDismiss: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    showCloseButton: Boolean = true,
    closeEnabled: Boolean = true,
    onClose: (() -> Unit)? = null,
    startContent: @Composable RowScope.() -> Unit = {},
    endContent: @Composable RowScope.() -> Unit = {},
    confirmButton: (@Composable RowScope.() -> Unit)? = null,
    confirmBarModifier: Modifier = Modifier,
    endConfirmButtonPadding: Dp = 16.dp,
    nestedScrollEnabled: Boolean = false,
    cancelable: Boolean = true,
    dragToDismissEnabled: Boolean = true,
    dismissOnBackPress: Boolean = cancelable,
    enableBackHandler: Boolean = true,
    enableGlass: Boolean = true,
    overlayRole: String? = null,
    sheetContent: @Composable ColumnScope.() -> Unit,
) {
    val useGlass = overlayBackdrop(enableGlass) != null

    EnhancedModalSheetImpl(
        enableGlass = enableGlass,
        cancelable = cancelable,
        dragToDismissEnabled = dragToDismissEnabled,
        dismissOnBackPress = dismissOnBackPress,
        nestedScrollEnabled = nestedScrollEnabled,
        dragHandle = {},
        visible = visible,
        onVisibleChange = onDismiss,
        enableBackHandler = enableBackHandler,
        overlayRole = overlayRole,
        sheetModifier = modifier,
        content = {
            EnhancedSheetHeader(
                title = title,
                onClose = onClose ?: { onDismiss(false) },
                closeEnabled = closeEnabled,
                showCloseButton = showCloseButton,
                startContent = startContent,
                endContent = endContent
            )
            Column(
                modifier = Modifier.weight(1f, false),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = sheetContent
            )
            if (confirmButton != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(confirmBarModifier)
                        .then(if (useGlass) Modifier else {
                            Modifier.drawHorizontalStroke(true, autoElevation = 6.dp).background(
                                EnhancedBottomSheetDefaults.barContainerColor
                            )
                        })
                        .padding(16.dp)
                        .navigationBarsPadding()
                        .padding(end = endConfirmButtonPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    confirmButton()
                }
            }
        }
    )
}

@Composable
fun EnhancedModalBottomSheet(
    nestedScrollEnabled: Boolean,
    cancelable: Boolean = true,
    confirmButton: @Composable RowScope.() -> Unit,
    dragHandle: @Composable ColumnScope.() -> Unit = { EnhancedModalSheetDragHandle() },
    title: @Composable () -> Unit,
    endConfirmButtonPadding: Dp = 16.dp,
    visible: Boolean,
    onDismiss: (Boolean) -> Unit,
    enableBackHandler: Boolean = true,
    sheetContent: @Composable ColumnScope.() -> Unit,
) {
    EnhancedModalBottomSheet(
        nestedScrollEnabled = nestedScrollEnabled,
        cancelable = cancelable,
        confirmButton = confirmButton,
        dragHandle = dragHandle,
        title = title,
        endConfirmButtonPadding = endConfirmButtonPadding,
        visible = visible,
        onDismiss = onDismiss,
        enableBackHandler = enableBackHandler,
        enableGlass = true,
        sheetContent = sheetContent
    )
}

@Composable
fun EnhancedModalBottomSheet(
    nestedScrollEnabled: Boolean,
    cancelable: Boolean = true,
    confirmButton: @Composable RowScope.() -> Unit,
    dragHandle: @Composable ColumnScope.() -> Unit = { EnhancedModalSheetDragHandle() },
    title: @Composable () -> Unit,
    endConfirmButtonPadding: Dp = 16.dp,
    visible: Boolean,
    onDismiss: (Boolean) -> Unit,
    enableBackHandler: Boolean = true,
    enableGlass: Boolean,
    sheetContent: @Composable ColumnScope.() -> Unit,
) {
    val useGlass = overlayBackdrop(enableGlass) != null

    EnhancedModalSheetImpl(
        enableGlass = enableGlass,
        cancelable = cancelable,
        nestedScrollEnabled = nestedScrollEnabled,
        dragHandle = dragHandle,
        visible = visible,
        onVisibleChange = onDismiss,
        enableBackHandler = enableBackHandler,
        content = {
            Column(
                modifier = Modifier.weight(1f, false),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = sheetContent
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (useGlass) Modifier else {
                        Modifier.drawHorizontalStroke(true, autoElevation = 6.dp).background(
                            EnhancedBottomSheetDefaults.barContainerColor
                        )
                    })
                    .padding(16.dp)
                    .navigationBarsPadding()
                    .padding(end = endConfirmButtonPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                title()
                Spacer(modifier = Modifier.weight(1f))
                confirmButton()
            }
        }
    )
}

@Composable
fun EnhancedModalBottomSheet(
    nestedScrollEnabled: Boolean = false,
    cancelable: Boolean = true,
    confirmButton: (@Composable RowScope.() -> Unit)? = null,
    dragHandle: @Composable ColumnScope.() -> Unit = { EnhancedModalSheetDragHandle() },
    title: (@Composable RowScope.() -> Unit)? = null,
    visible: Boolean,
    onDismiss: (Boolean) -> Unit,
    enableBackHandler: Boolean = true,
    enableBottomContentWeight: Boolean = true,
    overlayRole: String? = null,
    sheetContent: @Composable ColumnScope.() -> Unit,
) {
    EnhancedModalBottomSheet(
        nestedScrollEnabled = nestedScrollEnabled,
        cancelable = cancelable,
        confirmButton = confirmButton,
        dragHandle = dragHandle,
        title = title,
        visible = visible,
        onDismiss = onDismiss,
        enableBackHandler = enableBackHandler,
        enableBottomContentWeight = enableBottomContentWeight,
        enableGlass = true,
        overlayRole = overlayRole,
        sheetContent = sheetContent
    )
}

@Composable
fun EnhancedModalBottomSheet(
    nestedScrollEnabled: Boolean = false,
    cancelable: Boolean = true,
    confirmButton: (@Composable RowScope.() -> Unit)? = null,
    dragHandle: @Composable ColumnScope.() -> Unit = { EnhancedModalSheetDragHandle() },
    title: (@Composable RowScope.() -> Unit)? = null,
    visible: Boolean,
    onDismiss: (Boolean) -> Unit,
    enableBackHandler: Boolean = true,
    enableBottomContentWeight: Boolean = true,
    enableGlass: Boolean,
    overlayRole: String? = null,
    sheetContent: @Composable ColumnScope.() -> Unit,
) {
    val useGlass = overlayBackdrop(enableGlass) != null

    EnhancedModalSheetImpl(
        enableGlass = enableGlass,
        cancelable = cancelable,
        nestedScrollEnabled = nestedScrollEnabled,
        dragHandle = dragHandle,
        visible = visible,
        onVisibleChange = onDismiss,
        enableBackHandler = enableBackHandler,
        overlayRole = overlayRole,
        content = {
            Column(
                modifier = Modifier.weight(1f, false),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = sheetContent
            )
            if (confirmButton != null && title != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (useGlass) Modifier else Modifier.drawHorizontalStroke(true, autoElevation = 6.dp))
                        .background(if (useGlass) Color.Transparent else EnhancedBottomSheetDefaults.barContainerColor)
                        .navigationBarsPadding()
                        .padding(vertical = 12.dp)
                        .then(
                            if (enableBottomContentWeight) Modifier.padding(end = 16.dp)
                            else Modifier
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.then(
                            if (enableBottomContentWeight) {
                                Modifier.weight(1f)
                            } else Modifier
                        )
                    ) {
                        title()
                    }
                    confirmButton()
                }
            }
        }
    )
}


@Composable
private fun EnhancedModalSheetImpl(
    visible: Boolean,
    onVisibleChange: (Boolean) -> Unit,
    onHidden: (() -> Unit)? = null,
    enableGlass: Boolean = true,
    modifier: Modifier = Modifier,
    dragHandle: @Composable ColumnScope.() -> Unit = { EnhancedModalSheetDragHandle() },
    nestedScrollEnabled: Boolean = false,
    animationSpec: AnimationSpec<Float> = EnhancedBottomSheetDefaults.animationSpec,
    sheetModifier: Modifier = Modifier,
    cancelable: Boolean = true,
    dragToDismissEnabled: Boolean = true,
    dismissOnBackPress: Boolean = cancelable,
    skipHalfExpanded: Boolean = true,
    shape: Shape = ShapeDefaults.extremeLarge.only(CornerSides.Top),
    elevation: Dp = 0.dp,
    containerColor: Color = EnhancedBottomSheetDefaults.containerColor,
    contentColor: Color = contentColorFor(containerColor),
    scrimColor: Color = EnhancedBottomSheetDefaults.scrimColor,
    enableBackHandler: Boolean = true,
    overlayRole: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    val animatedPredictiveBackProgress by animateFloatAsState(predictiveBackProgress)

    val resetPredictiveBack: () -> Unit = { predictiveBackProgress = 0f }

    // Reset the predictive-back scale as soon as the sheet starts hiding. The previous
    // version delayed this by 300ms to hide the scale-up animation behind the slide-down,
    // but that meant a fast "close → re-open" within 300ms would re-launch this effect
    // and cancel the pending reset, leaving predictiveBackProgress at 1.0 and the sheet
    // showing up at 0.8× scale — which the user reports as "the second click does nothing".
    // Letting the scale-up run concurrently with the slide-down is the lesser visual cost.
    LaunchedEffect(visible) {
        if (!visible) {
            resetPredictiveBack()
        }
    }

    // Hold cancelable flag internally and set to true when modal sheet is dismissed via "visible" property in
    // non-cancellable modal sheet. This ensures that "confirmValueChange" will return true when sheet is set to hidden
    // state.
    val internalCancelable = remember { mutableStateOf(cancelable) }
    val sheetState = rememberModalBottomSheetState(
        skipHalfExpanded = skipHalfExpanded,
        initialValue = ModalBottomSheetValue.Hidden,
        animationSpec = animationSpec,
        confirmValueChange = {
            if (it == ModalBottomSheetValue.Hidden && !internalCancelable.value) {
                return@rememberModalBottomSheetState false
            }
            true
        },
    )
    var isAnimating by remember { mutableStateOf(false) }
    var hideRetryTrigger by remember { mutableIntStateOf(0) }
    // 标记是否至少启动过一次 show(): 用来区分「首次入场尚未开始展开」与「用户点遮罩/下滑收起完成」,
    // 从而无需靠 delay(600ms) 猜测首帧展开时机.
    var hasAttemptedShow by remember { mutableStateOf(false) }
    var hasNotifiedHidden by remember { mutableStateOf(false) }
    val currentOnVisibleChange by rememberUpdatedState(onVisibleChange)
    val currentOnHidden by rememberUpdatedState(onHidden)

    LaunchedEffect(visible, cancelable, dragToDismissEnabled, hideRetryTrigger) {
        internalCancelable.value = !visible || (cancelable && dragToDismissEnabled)
        if (visible) {
            hasAttemptedShow = true
            hasNotifiedHidden = false
            hideRetryTrigger = 0
        }
        isAnimating = true
        try {
            if (visible) sheetState.show() else sheetState.hide()
        } finally {
            isAnimating = false
        }
    }

    LaunchedEffect(
        visible,
        isAnimating,
        hasAttemptedShow,
        sheetState.currentValue,
        sheetState.targetValue,
        sheetState.progress,
        sheetState.isAnimationRunning,
    ) {
        val settled = sheetState.progress == 1f &&
            sheetState.currentValue == sheetState.targetValue &&
            !sheetState.isAnimationRunning
        if (!settled || isAnimating) return@LaunchedEffect

        if (!sheetState.isVisible && hasAttemptedShow) {
            if (visible) {
                // 用户点遮罩或下拉收起完成后立即同步 visible=false, 消除 600ms 状态脱节窗口.
                currentOnVisibleChange(false)
            } else if (!hasNotifiedHidden) {
                hasNotifiedHidden = true
                currentOnHidden?.invoke()
            }
        } else if (!visible && sheetState.isVisible && hideRetryTrigger < 3) {
            // 若 hide() 在切 Activity 返回或内容高度变化触发 anchor 重算时被 MutatorMutex 取消,
            // 动画稳定后通过 hideRetryTrigger 触发上面的动画协程补一次收口隐藏,
            // 避免在本 effect 内部直接调 hide() 导致 progress/isAnimationRunning 键变化引发自取消.
            hideRetryTrigger++
        }
    }

    if (!visible && sheetState.currentValue == sheetState.targetValue && !sheetState.isVisible && !isAnimating) return

    val backdrop = overlayBackdrop(enableGlass)
    HoldOverlayBlur(backdrop) { sheetState.visibleFraction }
    val settingsState = LocalSettingsState.current

    ProvideContainerDefaults(
        color = EnhancedBottomSheetDefaults.contentContainerColor
    ) {
        ModalSheet(
            sheetState = sheetState,
            onDismiss = {
                if (cancelable) {
                    onVisibleChange(false)
                }
            },
            dragHandle = dragHandle,
            nestedScrollEnabled = nestedScrollEnabled,
            sheetModifier = sheetModifier
                .statusBarsPadding()
                .graphicsLayer {
                    val sheetOffset = 0f
                    val sheetHeight = size.height
                    if (!sheetOffset.isNaN() && !sheetHeight.isNaN() && sheetHeight != 0f) {
                        val progress = animatedPredictiveBackProgress
                        scaleX = calculatePredictiveBackScaleX(progress)
                        scaleY = calculatePredictiveBackScaleY(progress)
                        transformOrigin = TransformOrigin(
                            pivotFractionX = 0.5f,
                            pivotFractionY = (sheetOffset + sheetHeight) / sheetHeight
                        )
                    }
                }
                // Single shadow pass. elevation stays constant; the inner animateDpAsState
                // inside materialShadow handles the 16dp ↔ 0dp transition when
                // drawContainerShadows toggles, so we don't need an outer Animatable here.
                .materialShadow(
                    shape = shape,
                    elevation = 16.dp,
                    enabled = settingsState.drawContainerShadows,
                    isClipped = true
                )
                .clip(shape)
                .then(if (backdrop != null) Modifier.overlayTint(shape, containerColor, OverlaySurface.Sheet) else Modifier),
            modifier = modifier,
            shape = shape,
            elevation = elevation,
            containerColor = if (backdrop != null) Color.Transparent else containerColor,
            contentColor = contentColor,
            scrimColor = if (backdrop != null) scrimColor.copy(alpha = OverlayScrimAlpha) else scrimColor,
            overlayRole = overlayRole,
            content = {
                PredictiveBackObserver(
                    onProgress = { progress ->
                        if (dismissOnBackPress) predictiveBackProgress = progress
                    },
                    // onClean's only job now is to translate a completed back-gesture into
                    // onVisibleChange(false). The 400ms delay + resetPredictiveBack() were
                    // redundant with the LaunchedEffect(visible) above and actively harmful
                    // for fast close→reopen: the parent state was set visible=false here
                    // (re-arming the 400ms wait), and if the user re-opened within 400ms the
                    // reset was skipped, leaving the sheet at 0.8× scale.
                    onClean = { isCompleted ->
                        if (isCompleted && dismissOnBackPress) {
                            onVisibleChange(false)
                        } else resetPredictiveBack()
                    },
                    enabled = visible && enableBackHandler
                )
                // 底部弹层是独立窗口，组合却继承宿主的 CompositionLocals。宿主有
                // SelectionContainer 时，弹层标题/正文里的 Text 会被注册成宿主选区节点，
                // 布局坐标却属于另一个窗口，宿主下次排序选区就抛
                // "layouts are not part of the same hierarchy"（AI 助手全文 Markdown 弹层
                // 长按标题即可复现）。跨窗口无法选区，这里统一断开；弹层内部若自带
                // SelectionContainer（如 TextSelectionMenuContainer）仍会提供自己的 registrar。
                DisableSelection { content() }
            },
        )
    }
}

private fun GraphicsLayerScope.calculatePredictiveBackScaleX(progress: Float): Float {
    val width = size.width
    return if (width.isNaN() || width == 0f) {
        1f
    } else {
        (1f - progress).coerceAtLeast(0.8f)
    }
}

private fun GraphicsLayerScope.calculatePredictiveBackScaleY(progress: Float): Float {
    val height = size.height
    return if (height.isNaN() || height == 0f) {
        1f
    } else {
        (1f - progress).coerceAtLeast(0.8f)
    }
}

object EnhancedBottomSheetDefaults {
    val barContainerColor: Color
        @Composable
        get() = MaterialTheme.colorScheme.surface

    val containerColor: Color
        @Composable
        get() = MaterialTheme.colorScheme.surface

    val contentContainerColor: Color
        @Composable
        get() = MaterialTheme.colorScheme.surface

    val scrimColor: Color
        @Composable
        get() = MaterialTheme.colorScheme.scrim.copy(0.32f)

    val animationSpec: AnimationSpec<Float> = tween(
        durationMillis = 300,
        easing = FancyTransitionEasing
    )

    val dragHandleHeight: Dp = 4.dp

}

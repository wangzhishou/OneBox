/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignContent
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.helper.PredictiveBackObserver
import com.wanbaohe.core.ui.widget.modifier.alertDialogBorder
import com.wanbaohe.core.ui.widget.modifier.tappable
import com.wanbaohe.core.ui.widget.utils.FullscreenPopup

@Composable
fun EnhancedAlertDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    placeAboveAll: Boolean = false,
    properties: DialogProperties = DialogProperties(),
    shape: Shape = MaterialTheme.shapes.extraLarge,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    overlayRole: String? = null,
) {
    EnhancedAlertDialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        placeAboveAll = placeAboveAll,
        properties = properties,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        enableGlass = true,
        overlayRole = overlayRole,
    )
}

@Composable
fun EnhancedAlertDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    placeAboveAll: Boolean = false,
    properties: DialogProperties = DialogProperties(),
    shape: Shape = MaterialTheme.shapes.extraLarge,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    enableGlass: Boolean,
    overlayRole: String? = null,
) {
    val backdrop = overlayBackdrop(enableGlass)
    val useGlass = backdrop != null

    EnhancedDialogHost(
        visible = visible,
        onDismissRequest = onDismissRequest,
        placeAboveAll = placeAboveAll,
        properties = properties,
        backdrop = backdrop,
        overlayRole = overlayRole,
        content = {
            val isCenterAlignButtons = LocalSettingsState.current.isCenterAlignDialogButtons

            EnhancedAlertDialogContent(
                buttons = {
                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(ButtonsHorizontalSpacing)
                            justifyContent(if (dismissButton != null && isCenterAlignButtons) FlexJustifyContent.Center else FlexJustifyContent.End)
                            rowGap(ButtonsVerticalSpacing)
                            alignContent(if (dismissButton != null && isCenterAlignButtons) FlexAlignContent.Center else FlexAlignContent.End)
                            alignItems(FlexAlignItems.Center)
                        },
                    ) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                },
                icon = icon,
                title = title,
                text = text,
                shape = shape,
                containerColor = containerColor,
                tonalElevation = tonalElevation,
                buttonContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                iconContentColor = iconContentColor,
                titleContentColor = titleContentColor,
                textContentColor = textContentColor,
                modifier = modifier
                    .then(
                        if (useGlass) Modifier
                        else Modifier.alertDialogBorder()
                    )
                    .sizeIn(
                        minWidth = DialogMinWidth,
                        maxWidth = DialogMaxWidth
                    )
                    .then(Modifier.semantics { paneTitle = "Dialog" }),
                enableGlass = useGlass
            )
        }
    )
}

@Composable
fun BasicEnhancedAlertDialog(
    visible: Boolean,
    onDismissRequest: (() -> Unit)?,
    modifier: Modifier = Modifier,
    placeAboveAll: Boolean = false,
    properties: DialogProperties = DialogProperties(),
    content: @Composable BoxScope.() -> Unit
) {
    BasicEnhancedAlertDialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        placeAboveAll = placeAboveAll,
        properties = properties,
        enableGlass = true,
        content = content
    )
}

@Composable
fun BasicEnhancedAlertDialog(
    visible: Boolean,
    onDismissRequest: (() -> Unit)?,
    modifier: Modifier = Modifier,
    placeAboveAll: Boolean = false,
    properties: DialogProperties = DialogProperties(),
    enableGlass: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    EnhancedDialogHost(visible, onDismissRequest, modifier, placeAboveAll, properties,
        backdrop = overlayBackdrop(enableGlass),
        content = content)
}

@Composable
private fun EnhancedDialogHost(
    visible: Boolean,
    onDismissRequest: (() -> Unit)?,
    modifier: Modifier = Modifier,
    placeAboveAll: Boolean,
    properties: DialogProperties,
    backdrop: DialogBackdrop?,
    overlayRole: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = remember { MutableTransitionState(false) }
    transition.targetState = visible
    if (visible || transition.currentState || !transition.isIdle) {
        var scale by remember(visible) { mutableFloatStateOf(1f) }
        val animatedScale = animateFloatAsState(
            targetValue = scale,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        )
        val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        HoldOverlayBlur(backdrop)
        FullscreenPopup(
            placeAboveAll = placeAboveAll,
            overlayRole = overlayRole,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(effectsSpec),
                    exit = fadeOut(effectsSpec),
                ) {
                    val baseScrimAlpha = if (backdrop != null) OverlayScrimAlpha else 0.5f
                    val baseScrim = MaterialTheme.colorScheme.scrim

                    Box(
                        modifier = Modifier
                            .tappable {
                                if (properties.dismissOnClickOutside) {
                                    onDismissRequest?.invoke()
                                }
                            }
                            .drawBehind {
                                drawRect(baseScrim.copy(alpha = baseScrimAlpha * animatedScale.value))
                            }
                            .fillMaxSize()
                    )
                }
                AnimatedVisibility(
                    visibleState = transition,
                    enter = fadeIn(effectsSpec) + scaleIn(spatialSpec, initialScale = .96f),
                    exit = fadeOut(effectsSpec) + scaleOut(effectsSpec, targetScale = .98f),
                    modifier = Modifier.graphicsLayer {
                        val s = animatedScale.value
                        scaleX = s
                        scaleY = s
                    }
                ) {
                    Box(
                        modifier = modifier
                            // 大屏统一上限宽: 直接走 Basic 的弹窗(转盘结果、LUT 下载、加载圈等)
                            // 原来内容 fillMaxWidth 会铺满整块屏幕, 与 EnhancedAlertDialog 的
                            // 480dp 上限不一致。
                            .widthIn(max = DialogMaxWidth)
                            .safeDrawingPadding()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                        content = content
                    )
                }
            }

            if (onDismissRequest != null && properties.dismissOnBackPress) {
                PredictiveBackObserver(
                    onProgress = { progress ->
                        scale = (1f - progress * 1.5f).coerceAtLeast(0.75f)
                    },
                    onClean = { isCompleted ->
                        if (isCompleted) {
                            onDismissRequest()
                        }
                        scale = 1f
                    },
                    enabled = visible
                )
            }
        }
    }
}

@Composable
private fun EnhancedAlertDialogContent(
    buttons: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)?,
    title: (@Composable () -> Unit)?,
    text: @Composable (() -> Unit)?,
    shape: Shape,
    containerColor: Color,
    tonalElevation: Dp,
    buttonContentColor: Color,
    iconContentColor: Color,
    titleContentColor: Color,
    textContentColor: Color,
    enableGlass: Boolean = true
) {
    val settingsState = LocalSettingsState.current
    val useGlass = enableGlass && settingsState.isGlassAlphaEnabled

    Surface(
        modifier = modifier.then(
            if (useGlass) {
                Modifier.overlayTint(shape, containerColor, OverlaySurface.Dialog)
            } else Modifier
        ),
        shape = shape,
        color = if (useGlass) Color.Transparent else containerColor,
        tonalElevation = if (useGlass) 0.dp else tonalElevation,
    ) {
        Column(modifier = Modifier.padding(DialogPadding)) {
            if (icon != null || title != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(TitlePadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(IconTitleSpacing)
                ) {
                    if (icon != null) {
                        CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                            // 与标题同一行时图标要收一号，否则比 titleMedium 的字高出太多
                            Box(modifier = Modifier.size(DialogIconSize)) {
                                icon()
                            }
                        }
                    }
                    if (title != null) {
                        ProvideContentColorTextStyle(
                            contentColor = titleContentColor,
                            textStyle = MaterialTheme.typography.titleMediumEmphasized
                        ) {
                            Box(modifier = Modifier.weight(weight = 1f, fill = false)) {
                                title()
                            }
                        }
                    }
                }
            }
            text?.let {
                val textStyle = MaterialTheme.typography.bodyMedium
                ProvideContentColorTextStyle(
                    contentColor = textContentColor,
                    textStyle = textStyle
                ) {
                    Box(
                        Modifier
                            .weight(weight = 1f, fill = false)
                            .padding(TextPadding)
                            .align(Alignment.Start)
                    ) {
                        text()
                    }
                }
            }
            Box(modifier = Modifier.align(Alignment.End)) {
                val textStyle = MaterialTheme.typography.labelLarge
                ProvideContentColorTextStyle(
                    contentColor = buttonContentColor,
                    textStyle = textStyle,
                    content = buttons
                )
            }
        }
    }
}

@Composable
private fun ProvideContentColorTextStyle(
    contentColor: Color,
    textStyle: TextStyle,
    content: @Composable () -> Unit
) {
    val mergedStyle = LocalTextStyle.current.merge(textStyle)
    CompositionLocalProvider(
        LocalContentColor provides contentColor,
        LocalTextStyle provides mergedStyle,
        content = content
    )
}

private val DialogMinWidth = 280.dp
private val DialogMaxWidth = 480.dp

private val ButtonsHorizontalSpacing = 8.dp
private val ButtonsVerticalSpacing = 12.dp

// Paddings for each of the dialog's parts.
private val DialogPadding = PaddingValues(all = 24.dp)
private val DialogIconSize = 20.dp
private val IconTitleSpacing = 12.dp
private val TitlePadding = PaddingValues(bottom = 16.dp)
private val TextPadding = PaddingValues(bottom = 24.dp)

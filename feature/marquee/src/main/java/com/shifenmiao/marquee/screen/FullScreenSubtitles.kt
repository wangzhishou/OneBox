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

package com.shifenmiao.marquee.screen

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.shifenmiao.core.R
import com.shifenmiao.marquee.screen.components.FireworksBackground
import com.shifenmiao.marquee.screenLogic.MarqueeComponent
import com.wanbaohe.core.ui.utils.provider.LocalScreenSize
import com.shifenmiao.marquee.R as MarqueeR
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.alertDialogBorder
import com.wanbaohe.core.ui.widget.other.LockScreenOrientation
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScreenRotation
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlin.math.PI
import kotlin.math.cos

@Composable
fun FullScreenSubtitles(
    onGoBack: () -> Unit,
    component: MarqueeComponent
) {
    // 进入全屏时强制从本地刷新一次（避免跨 Activity 的 retained 组件 state 不是最新）
    LaunchedEffect(Unit) {
        component.reloadFromLocalStore()
    }

    val marqueeSettingsState by component.marqueeSettingsState.collectAsState()
    val activity = LocalActivity.current
    val window = activity?.window

    // Fullscreen immersive + keep screen on
    ImmersiveFullscreenEffect(window = window, keepScreenOn = true)
    MarqueeWindowBrightnessEffect(window = window, targetBrightness = 0.96f)

    // Default: lock landscape (preferred). If user unlocks, allow sensor-based rotation.
    if (marqueeSettingsState.lockLandscapeInFullscreen) {
        LockScreenOrientation(mode = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
    } else {
        LockScreenOrientation(mode = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    val derivedFontSizeValue by remember(marqueeSettingsState) {
        derivedStateOf { marqueeSettingsState.marqueeTextSize }
    }

    var sliderFontSizeValue by remember(derivedFontSizeValue) {
        mutableFloatStateOf(derivedFontSizeValue)
    }

    val localScreenSize = LocalScreenSize.current

    // 使用屏幕短边来计算字号范围（横屏时短边是高度）
    val screenMinDimension = remember(localScreenSize) {
        minOf(localScreenSize.width.value, localScreenSize.height.value)
    }

    val minFontSizeSp = remember(screenMinDimension) {
        // 保持可读性，但允许较小字体
        (screenMinDimension * 0.05f).coerceAtLeast(16f)
    }
    val maxFontSizeSp = remember(screenMinDimension) {
        // 允许字体接近短边高度，让单个字符能铺满屏幕
        // 考虑系统 UI 和字体 metrics，使用 0.95 的系数
        (screenMinDimension * 0.95f)
    }

    var showExitDialog by rememberSaveable { mutableStateOf(false) }

    // Tap overlay
    var showControls by rememberSaveable { mutableStateOf(false) }
    var lastTapAtMs by rememberSaveable { mutableStateOf(0L) }
    var tapCount by rememberSaveable { mutableStateOf(0) }

    // We postpone the single-tap action slightly so a double-tap doesn't also toggle controls.
    @Suppress("UNUSED_VARIABLE")
    val scope = rememberCoroutineScope()
    var singleTapJob by remember { mutableStateOf<Job?>(null) }

    val multiTapWindowMs = 300L

    fun toggleRotationLock() {
        component.onLockLandscapeInFullscreenChange(!marqueeSettingsState.lockLandscapeInFullscreen)
        showControls = true
    }

    fun fitTextToScreen() {
        sliderFontSizeValue = maxFontSizeSp
        showControls = true
    }

    // Auto-hide controls after inactivity
    LaunchedEffect(showControls) {
        if (showControls) {
            delay(2500)
            showControls = false
        }
    }

    val blinkAlphaState = remember { mutableFloatStateOf(1f) }
    val backgroundBlinkAlphaState = remember { mutableFloatStateOf(1f) }
    LaunchedEffect(
        marqueeSettingsState.marqueeBlinkEnabled,
        marqueeSettingsState.backgroundBlinkEnabled,
        marqueeSettingsState.marqueeBlinkSpeed,
    ) {
        if (!marqueeSettingsState.marqueeBlinkEnabled && !marqueeSettingsState.backgroundBlinkEnabled) {
            blinkAlphaState.floatValue = 1f
            backgroundBlinkAlphaState.floatValue = 1f
            return@LaunchedEffect
        }
        var startNanos = -1L
        while (isActive) {
            val now = withFrameNanos { it }
            if (startNanos < 0L) startNanos = now
            val phase = ((now - startNanos) / 1_000_000_000f) * marqueeSettingsState.marqueeBlinkSpeed * 2f * PI.toFloat()
            blinkAlphaState.floatValue = if (marqueeSettingsState.marqueeBlinkEnabled) {
                0.3f + 0.7f * (0.5f + 0.5f * cos(phase))
            } else 1f
            backgroundBlinkAlphaState.floatValue = if (marqueeSettingsState.backgroundBlinkEnabled) {
                0.5f + 0.5f * (0.5f + 0.5f * cos(phase))
            } else 1f
        }
    }

    val backgroundColor = remember(marqueeSettingsState.marqueeBackgroundColor) {
        Color(marqueeSettingsState.marqueeBackgroundColor)
    }
    val animatedBackgroundColor = backgroundColor.copy(
        red = backgroundColor.red * backgroundBlinkAlphaState.floatValue,
        green = backgroundColor.green * backgroundBlinkAlphaState.floatValue,
        blue = backgroundColor.blue * backgroundBlinkAlphaState.floatValue,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(animatedBackgroundColor)
            .combinedClickable(
                onClick = {
                    val now = System.currentTimeMillis()
                    val withinWindow = (now - lastTapAtMs) in 1..multiTapWindowMs
                    if (!withinWindow) {
                        tapCount = 0
                    }
                    tapCount += 1
                    lastTapAtMs = now

                    // Cancel pending single-tap action; we'll decide once we know tapCount.
                    singleTapJob?.cancel()
                    singleTapJob = null

                    when (tapCount) {
                        1 -> {
                            // Delay single-tap so it won't run if user double/triple taps.
                            singleTapJob = scope.launch {
                                delay(multiTapWindowMs)
                                showControls = !showControls
                                tapCount = 0
                            }
                        }

                        2 -> {
                            toggleRotationLock()
                            tapCount = 0
                        }

                        3 -> {
                            fitTextToScreen()
                            tapCount = 0
                        }

                        else -> {
                            // If user taps very fast many times, just reset.
                            tapCount = 0
                        }
                    }
                },
                onLongClick = { showExitDialog = true },
            )
            .pointerInput(Unit) {
                detectTransformGestures(
                    onGesture = { _, _, gestureZoom, _ ->
                        val newSize = sliderFontSizeValue * gestureZoom
                        val finalSize = newSize.coerceIn(minFontSizeSp..maxFontSizeSp)
                        sliderFontSizeValue = finalSize
                    }
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        // 烟花背景效果
        if (marqueeSettingsState.fireworksEnabled) {
            FireworksBackground(
                modifier = Modifier.fillMaxSize(),
                backgroundColor = Color(marqueeSettingsState.marqueeBackgroundColor)
            )
        }

        FullScreenMarqueeRenderer(
            marqueeSettings = marqueeSettingsState,
            fontSizeSp = sliderFontSizeValue,
            blinkAlpha = blinkAlphaState.floatValue,
            modifier = Modifier.fillMaxSize()
        )

        if (showControls) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .wrapContentSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isLocked = marqueeSettingsState.lockLandscapeInFullscreen

                    GlassIconButton(
                        modifier = Modifier.size(44.dp),
                        onClick = { toggleRotationLock() },
                        style = GlassStyle.Regular,
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Outlined.LineLock else Icons.Outlined.LineScreenRotation,
                            contentDescription = stringResource(
                                if (isLocked) MarqueeR.string.marquee_fullscreen_landscape_locked
                                else MarqueeR.string.marquee_fullscreen_follow_rotation
                            ),
                        )
                    }

                    Spacer(modifier = Modifier.size(10.dp))

                    GlassSurface(
                        style = GlassStyle.Regular,
                        shape = ThemeCorners(999.dp),
                        borderWidth = 0.dp,
                    ) {
                        Text(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            text = stringResource(
                                if (isLocked) MarqueeR.string.marquee_fullscreen_landscape_locked_label
                                else MarqueeR.string.marquee_fullscreen_follow_rotation
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showExitDialog) {
        ShowExitAlertDialog(
            onGoBack = onGoBack,
            onDismiss = { showExitDialog = false }
        )
    }
    BackHandler {
        onGoBack()
    }
}

@Composable
fun ShowExitAlertDialog(
    onGoBack: () -> Unit,
    onDismiss: () -> Unit
) {
    EnhancedAlertDialog(
        visible = true,
        modifier = Modifier.alertDialogBorder(),
        onDismissRequest = {
        },
        confirmButton = {
            ConfirmButton(onClick = onGoBack)
        },

        dismissButton = {
            CancelButton(onClick = onDismiss)
        },

        title = { Text(stringResource(R.string.marquee_exit_toast)) }
    )
}

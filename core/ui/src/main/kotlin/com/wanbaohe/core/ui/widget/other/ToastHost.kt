/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.core.ui.widget.other

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Error
import com.t8rin.imagetoolbox.core.resources.icons.Folder
import com.t8rin.imagetoolbox.core.resources.icons.Memory
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.theme.ImageToolboxThemeForPreview
import com.wanbaohe.core.ui.theme.blend
import com.wanbaohe.core.ui.theme.harmonizeWithPrimary
import com.wanbaohe.core.ui.theme.outlineVariant
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils.requestStoragePermission
import com.wanbaohe.core.ui.utils.helper.EnPreview
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.provider.LocalScreenSize
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopSheetDefaults
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.icon_shape.IconShapeContainer
import com.wanbaohe.core.ui.widget.modifier.autoElevatedBorder
import com.t8rin.imagetoolbox.core.utils.extractMessage
import com.t8rin.modalsheet.FullscreenPopup
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMemory

@Composable
fun ToastHost(
    hostState: ToastHostState = AppToastHost.state,
    modifier: Modifier = Modifier.fillMaxSize(),
    alignment: Alignment = Alignment.BottomCenter,
    transitionSpec: AnimatedContentTransitionScope<ToastData?>.() -> ContentTransform = { ToastDefaults.transition },
    toast: @Composable (ToastData) -> Unit = {
        if (it.visuals is ActionToastVisuals) ActionToast(it) else Toast(it)
    },
    enableSwipes: Boolean = true
) {
    val screenSize = LocalScreenSize.current
    val sizeMin = screenSize.width.coerceAtMost(screenSize.height)

    val currentToastData = hostState.currentToastData
    val accessibilityManager = LocalAccessibilityManager.current
    val activity = LocalActivity.current
    LaunchedEffect(currentToastData) {
        if (currentToastData != null) {
            if (currentToastData.visuals.message == AppToastHost.PERMISSION) {
                activity?.requestStoragePermission()
                return@LaunchedEffect
            }

            val duration = currentToastData.visuals.duration.toMillis(accessibilityManager)
            delay(duration.milliseconds)
            currentToastData.dismiss()
        }
    }

    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val alpha = remember { Animatable(1f) }
    val threshold = 300f

    FullscreenPopup(
        placeAboveAll = true
    ) {
        AnimatedContent(
            modifier = Modifier.zIndex(100f),
            targetState = currentToastData,
            transitionSpec = transitionSpec
        ) { data ->
            if (enableSwipes) {
                val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                val reset: CoroutineScope.() -> Unit = {
                    launch {
                        alpha.animateTo(
                            targetValue = 1f,
                            animationSpec = effectsSpec
                        )
                    }
                    launch {
                        offsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = spatialSpec
                        )
                    }
                }

                LaunchedEffect(data) {
                    reset()
                }

                Box(modifier = modifier) {
                    data?.let { toastData ->
                        Box(
                            modifier = Modifier
                                .align(alignment)
                                .padding(
                                    // 至少让出底栏高度，避免操作提示压住「进行中」这类标签
                                    bottom = (sizeMin * 0.2f).coerceAtLeast(
                                        AppTheme.dimens.navigationHeight + 24.dp
                                    ),
                                    top = 24.dp,
                                    start = 12.dp,
                                    end = 12.dp
                                )
                                .imePadding()
                                .systemBarsPadding()
                                .graphicsLayer {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                    this.alpha = alpha.value
                                    translationX = offsetX.value
                                }
                                .pointerInput(toastData) {
                                    detectHorizontalDragGestures(
                                        onHorizontalDrag = { _, drag ->
                                            scope.launch {
                                                val new = offsetX.value + drag

                                                launch {
                                                    offsetX.snapTo(
                                                        targetValue = new
                                                    )
                                                }

                                                launch {
                                                    alpha.snapTo(
                                                        targetValue = lerp(
                                                            start = 1f,
                                                            stop = 0.35f,
                                                            fraction = (abs(new) / threshold).fastCoerceIn(
                                                                0f,
                                                                1f
                                                            )
                                                        )
                                                    )
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            scope.launch {
                                                if (abs(offsetX.value) > threshold) {
                                                    toastData.dismiss()
                                                    reset()
                                                } else {
                                                    reset()
                                                }
                                            }
                                        }
                                    )
                                }
                        ) {
                            toast(toastData)
                        }
                    }
                }
            } else {
                Box(modifier = modifier) {
                    Box(modifier = Modifier.align(alignment)) {
                        data?.let { toast(it) }
                    }
                }
            }
        }
    }
}

@Composable
fun Toast(
    toastData: ToastData,
    modifier: Modifier = Modifier,
    shape: Shape = ToastDefaults.shape,
    containerColor: Color = ToastDefaults.color,
    contentColor: Color = ToastDefaults.contentColor,
) {
    GlassCard(
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(max = ToastDefaults.maxWidth)
            .autoElevatedBorder(
                color = MaterialTheme.colorScheme
                    .outlineVariant(0.3f, contentColor)
                    .copy(alpha = 0.92f),
                shape = shape,
                autoElevation = animateDpAsState(
                    if (LocalSettingsState.current.drawContainerShadows) 6.dp
                    else 0.dp
                ).value
            ),
        shape = shape,
        style = GlassStyle.None,
        borderWidth = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            toastData.visuals.icon?.let { icon ->
                IconShapeContainer(
                    containerColor = containerColor
                        .blend(MaterialTheme.colorScheme.onSecondaryContainer, 0.5f)
                        .blend(MaterialTheme.colorScheme.primaryContainer, 0.05f),
                    contentColor = contentColor
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                style = MaterialTheme.typography.bodySmall,
                text = toastData.visuals.message,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ActionToast(
    toastData: ToastData,
    modifier: Modifier = Modifier,
    shape: Shape = ToastDefaults.shape,
    containerColor: Color = ToastDefaults.color,
    contentColor: Color = ToastDefaults.contentColor,
) {
    val visuals = toastData.visuals as? ActionToastVisuals
    if (visuals == null) {
        Toast(toastData = toastData, modifier = modifier, shape = shape)
        return
    }

    GlassCard(
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(max = ToastDefaults.maxWidth)
            .autoElevatedBorder(
                color = MaterialTheme.colorScheme
                    .outlineVariant(0.3f, contentColor)
                    .copy(alpha = 0.92f),
                shape = shape,
                autoElevation = animateDpAsState(
                    if (LocalSettingsState.current.drawContainerShadows) 6.dp
                    else 0.dp
                ).value
            ),
        shape = shape,
        style = GlassStyle.None,
        borderWidth = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(
                start = 16.dp,
                top = 6.dp,
                bottom = 6.dp,
                end = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            toastData.visuals.icon?.let { icon ->
                IconShapeContainer(
                    containerColor = containerColor
                        .blend(MaterialTheme.colorScheme.onSecondaryContainer, 0.5f)
                        .blend(MaterialTheme.colorScheme.primaryContainer, 0.05f),
                    contentColor = contentColor
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodySmall,
                text = visuals.message
            )
            TextButton(
                onClick = {
                    visuals.onAction()
                    toastData.dismiss()
                }
            ) {
                Text(
                    text = visuals.actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.inversePrimary
                )
            }
        }
    }
}

@EnPreview
@Composable
private fun Preview() = ImageToolboxThemeForPreview(
    isDarkTheme = false,
    keyColor = Color.Yellow,
    mapSettings = {
        it.copy(drawContainerShadows = false)
    }
) {
    Toast(
        object : ToastData {
            override val visuals: ToastVisuals
                get() = object : ToastVisuals {
                    override val message: String
                        get() = "File successfully saved to Documents/OneBox"
                    override val icon: ImageVector
                        get() = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder
                    override val duration: ToastDuration
                        get() = ToastDuration.Long
                }

            override fun dismiss() = Unit
        }
    )
}

@Stable
@Immutable
open class ToastHostState {

    private val mutex = Mutex()

    var currentToastData by mutableStateOf<ToastData?>(null)
        private set

    suspend fun showToast(
        message: String,
        icon: ImageVector? = null,
        duration: ToastDuration = ToastDuration.Short
    ) = showToast(ToastVisualsImpl(message, icon, duration))

    suspend fun showToast(visuals: ToastVisuals) = mutex.withLock {
        try {
            suspendCancellableCoroutine { continuation ->
                currentToastData = ToastDataImpl(visuals, continuation)
            }
        } finally {
            currentToastData = null
        }
    }

    private class ToastVisualsImpl(
        override val message: String,
        override val icon: ImageVector? = null,
        override val duration: ToastDuration
    ) : ToastVisuals {

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || this::class != other::class) return false

            other as ToastVisualsImpl

            if (message != other.message) return false
            if (icon != other.icon) return false
            return duration == other.duration
        }

        override fun hashCode(): Int {
            var result = message.hashCode()
            result = 31 * result + icon.hashCode()
            result = 31 * result + duration.hashCode()
            return result
        }
    }

    private class ToastDataImpl(
        override val visuals: ToastVisuals,
        private val continuation: CancellableContinuation<Unit>
    ) : ToastData {

        override fun dismiss() {
            if (continuation.isActive) continuation.resume(Unit)
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || this::class != other::class) return false

            other as ToastDataImpl

            if (visuals != other.visuals) return false
            return continuation == other.continuation
        }

        override fun hashCode(): Int {
            var result = visuals.hashCode()
            result = 31 * result + continuation.hashCode()
            return result
        }
    }
}

@Stable
@Immutable
interface ToastData {
    val visuals: ToastVisuals
    fun dismiss()
}

@Stable
@Immutable
interface ToastVisuals {
    val message: String
    val icon: ImageVector?
    val duration: ToastDuration
}

@Stable
@Immutable
interface ActionToastVisuals : ToastVisuals {
    val actionLabel: String
    val onAction: () -> Unit
}

@Stable
@Immutable
open class ToastDuration(val time: kotlin.Long) {
    object Short : ToastDuration(3500L)
    object Long : ToastDuration(6500L)
}

@Stable
@Immutable
object ToastDefaults {
    val transition: ContentTransform
        get() = fadeIn(tween(300)) + scaleIn(
            animationSpec = spring(
                dampingRatio = 0.65f,
                stiffness = Spring.StiffnessMediumLow
            ),
            transformOrigin = TransformOrigin(0.5f, 1f)
        ) + slideInVertically(
            spring(
                stiffness = Spring.StiffnessHigh
            )
        ) { it / 2 } togetherWith fadeOut(tween(250)) + slideOutVertically(
            tween(500)
        ) { it / 2 } + scaleOut(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            transformOrigin = TransformOrigin(0.5f, 1f)
        )
    val contentColor: Color
        @Composable
        get() = MaterialTheme.colorScheme.inverseOnSurface.harmonizeWithPrimary()

    val color: Color
        @Composable
        get() = MaterialTheme.colorScheme.inverseSurface.harmonizeWithPrimary()

    val shape: Shape @Composable get() = MaterialTheme.shapes.large

    /**
     * Toast 的最大宽度 —— [Toast] / [ActionToast] 共用的唯一宽度上限。
     *
     * 宽度不再铺满整屏:短文案按内容收成窄胶囊,长文案到这个上限才折行。
     * 上限与大号浮层 EnhancedModalTopSheet 取同一个值(640dp),平板/横屏上
     * Toast 与抽屉等宽;窄屏由 [ToastHost] 两侧的 12dp 边距自然收窄,不会贴边。
     */
    val maxWidth: Dp = EnhancedTopSheetDefaults.maxWidth
}

private fun ToastDuration.toMillis(
    accessibilityManager: AccessibilityManager?
): Long {
    val original = this.time
    return accessibilityManager?.calculateRecommendedTimeoutMillis(
        original,
        containsIcons = true,
        containsText = true
    ) ?: original
}

suspend fun ToastHostState.showFailureToast(
    throwable: Throwable
) = showFailureToast(
    message = throwable.extractMessage(),
    icon = if (throwable is OutOfMemoryError) {
        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMemory
    } else {
        null
    }
)

suspend fun ToastHostState.showFailureToast(
    message: String,
    icon: ImageVector? = null
) = showToast(
    message = message,
    icon = icon ?: com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineError,
    duration = ToastDuration.Long
)
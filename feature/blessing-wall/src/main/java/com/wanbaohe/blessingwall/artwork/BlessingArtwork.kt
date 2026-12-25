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

package com.wanbaohe.blessingwall.artwork

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI

/**
 * 标记当前是否处于列表封面/记录小图等静态预览态。
 * 为 true 时 [rememberBlessingMotionSampler] 不启动任何无限动画，保证列表滚动零额外重绘开销。
 */
internal val LocalBlessingStaticPreview = staticCompositionLocalOf { false }

/**
 * 标记当前舞台底层是否已挂载 OpenGL ES 3.0 静室光影舞台。
 * 为 true 时矢量渲染器自动跳过冗余全屏扁平底晕与生硬射线，交由 GLES 体积光/涟漪/粒子承担，避免双层重影与额外填充开销。
 */
internal val LocalBlessingUseGlBackdrop = staticCompositionLocalOf { false }

/**
 * 祈福墙原生 Canvas / SVG 渲染器接口。
 *
 * - 实现类在 `drawWithCache` 中预缓存所有几何 Path、Brush、Stroke，每帧零分配；
 * - 动画状态仅在 `onDrawBehind` 阶段采样，保证 60/120fps 运行时零 Compose 重组。
 */
@Stable
interface BlessingArtworkRenderer {
    val type: BlessingType

    @Composable
    fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    )
}

/**
 * 统一的柔焦光龛衬底绘制助手：
 * - 以圆形径向完全渐隐至透明（半径严控在容器边界内），彻底消除旧 `drawRect` 在卡片内被切出方形硬边雾斑的问题；
 * - 浅色模式下为白衣/浅色圣物提供温润低饱和衬底对比，杜绝主体融进淡色背景。
 */
internal fun DrawScope.drawSanctuaryAlcove(
    center: Offset,
    radius: Float,
    tint: Color,
    isDark: Boolean,
    rimHighlight: Boolean = false,
    alphaScale: Float = 1f,
) {
    if (radius <= 1f || alphaScale <= 0.01f) return
    val coreAlpha = (if (isDark) 0.24f else 0.18f) * alphaScale
    val midAlpha = (if (isDark) 0.10f else 0.08f) * alphaScale
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to tint.copy(alpha = coreAlpha.coerceIn(0f, 0.5f)),
            0.55f to tint.copy(alpha = midAlpha.coerceIn(0f, 0.3f)),
            1.0f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
    if (rimHighlight) {
        drawCircle(
            color = tint.copy(alpha = (if (isDark) 0.16f else 0.22f) * alphaScale),
            radius = radius * 0.68f,
            center = center,
            style = Stroke(width = (radius * 0.012f).coerceAtLeast(1f)),
        )
    }
}

/**
 * 通用祈福动画采样器：仅持有动画 [State]，由 Canvas `onDrawBehind` 在绘制阶段读取，避免触发重组。
 */
@Stable
internal class BlessingMotionSampler(
    private val idlePhaseState: State<Float>,
    private val blinkPhaseState: State<Float>,
    private val tapProgressAnim: Animatable<Float, *>,
) {
    val idlePhase: Float get() = idlePhaseState.value

    val blinkOpenness: Float
        get() {
            val t = blinkPhaseState.value
            return when {
                t < 0.94f -> 1f
                t < 0.97f -> 1f - ((t - 0.94f) / 0.03f) * 0.88f
                else -> 0.12f + ((t - 0.97f) / 0.03f) * 0.88f
            }
        }

    val tapProgress: Float get() = tapProgressAnim.value

    val isTapAnimating: Boolean get() = tapProgressAnim.value in 0.001f..0.999f
}

private val StaticZeroFloatState: State<Float> = mutableFloatStateOf(0f)

@Composable
internal fun rememberBlessingMotionSampler(
    interactionTrigger: Int,
    interactive: Boolean,
    idleDurationMs: Int = 3200,
    tapDurationMs: Int = 620,
): BlessingMotionSampler {
    if (LocalBlessingStaticPreview.current) {
        return remember {
            BlessingMotionSampler(
                idlePhaseState = StaticZeroFloatState,
                blinkPhaseState = StaticZeroFloatState,
                tapProgressAnim = Animatable(0f),
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "blessingArtworkLoop")
    val idlePhase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = idleDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "blessingIdlePhase",
    )
    val blinkPhase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "blessingBlinkPhase",
    )
    val tapProgress = remember { Animatable(0f) }

    LaunchedEffect(interactionTrigger, interactive) {
        if (!interactive || interactionTrigger <= 0) return@LaunchedEffect
        tapProgress.snapTo(0.001f)
        tapProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = tapDurationMs, easing = FastOutSlowInEasing),
        )
        tapProgress.snapTo(0f)
    }

    return remember(idlePhase, blinkPhase, tapProgress) {
        BlessingMotionSampler(
            idlePhaseState = idlePhase,
            blinkPhaseState = blinkPhase,
            tapProgressAnim = tapProgress,
        )
    }
}

/**
 * 祈福自绘渲染器注册表（已全量覆盖 12 个祈福主题）。
 */
object BlessingArtworkRegistry {
    private val renderers: Map<BlessingType, BlessingArtworkRenderer> = mapOf(
        BlessingType.WOODEN_FISH to WoodenFishArtworkRenderer,
        BlessingType.WEALTH_GOD to WealthGodArtworkRenderer,
        BlessingType.GUANYIN to GuanyinArtworkRenderer,
        BlessingType.INCENSE to IncenseArtworkRenderer,
        BlessingType.HAMSA to HamsaArtworkRenderer,
        BlessingType.CUPID to CupidArtworkRenderer,
        BlessingType.CLOVER to CloverArtworkRenderer,
        BlessingType.ANGEL to AngelArtworkRenderer,
        BlessingType.LUCKY_CAT to LuckyCatArtworkRenderer,
        BlessingType.DREAMCATCHER to DreamcatcherArtworkRenderer,
        BlessingType.WISHBONE to WishboneArtworkRenderer,
        BlessingType.HORSESHOE to HorseshoeArtworkRenderer,
    )

    fun rendererFor(type: BlessingType): BlessingArtworkRenderer? = renderers[type]
}

@Composable
fun BlessingArtworkCanvas(
    renderer: BlessingArtworkRenderer,
    interactionTrigger: Int,
    modifier: Modifier = Modifier,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    interactive: Boolean = true,
) {
    renderer.Render(
        interactionTrigger = interactionTrigger,
        modifier = modifier,
        colorScheme = colorScheme,
        interactive = interactive,
    )
}

/**
 * 静态零动画矢量/SVG 缩略图，用于祈福墙首页封面与记录列表图标。
 */
@Composable
fun BlessingArtworkThumbnail(
    type: BlessingType,
    modifier: Modifier = Modifier,
    scaleFactor: Float = 1.18f,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
) {
    val renderer = remember(type) { BlessingArtworkRegistry.rendererFor(type) } ?: return
    CompositionLocalProvider(
        LocalBlessingStaticPreview provides true,
        LocalBlessingUseGlBackdrop provides false,
    ) {
        Box(modifier = modifier.clipToBounds()) {
            BlessingArtworkCanvas(
                renderer = renderer,
                interactionTrigger = 0,
                interactive = false,
                colorScheme = colorScheme,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scaleFactor
                        scaleY = scaleFactor
                        transformOrigin = TransformOrigin(0.5f, 0.45f)
                    },
            )
        }
    }
}

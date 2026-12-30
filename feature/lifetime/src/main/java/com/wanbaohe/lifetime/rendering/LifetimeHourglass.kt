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

package com.wanbaohe.lifetime.rendering

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.min
import kotlinx.coroutines.isActive

@Composable
internal fun LifetimeHourglass(
    progress: Float,
    modifier: Modifier = Modifier,
    remaining: Boolean = false,
    animate: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val material = remember(scheme) { HourglassMaterial(scheme) }
    val fill = remember(progress) { HourglassGeometry.Fill(progress) }
    val future = animateFloatAsState(if (remaining) 1f else 0f, tween(220), label = "sand_light")
    Box(modifier) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            opticalFrame { material.draw(this, fill, progress, future.value) }
        }
        if (animate && progress < 1f) {
            FallingSand(fill.peak, material.sand)
        }
    }
}

@Composable
private fun FallingSand(peak: Float, color: Color) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember { mutableStateOf(false) }
    val motion = rememberCoroutineScope().coroutineContext[MotionDurationScale]
    val enabled = motion?.scaleFactor != 0f
    var frame by remember { mutableLongStateOf(0) }
    LaunchedEffect(lifecycle, visible, enabled) {
        if (!visible || !enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) withFrameNanos { frame = it }
        }
    }
    Canvas(
        Modifier.fillMaxSize().graphicsLayer()
            .onVisibilityChanged(minFractionVisible = 0f) { visible = it }
    ) {
        opticalFrame {
            val phase = (frame % 940_000_000L) / 940_000_000f
            drawLine(color, Offset(120f, 133f), Offset(120f, peak), .8f, alpha = .46f)
            for (i in 0 until 17) {
                val t = (phase + i / 17f) % 1f
                val x = 120f + ((i * 7 % 11) - 5) * (.09f + t * .21f)
                val y = 134f + (peak - 134f) * t * (.32f + .68f * t)
                drawCircle(color, if (i % 3 == 0) 1.1f else .78f, Offset(x, y))
            }
        }
    }
}

private inline fun DrawScope.opticalFrame(draw: DrawScope.() -> Unit) {
    val factor = min(size.width / 240f, size.height / 276f)
    withTransform({
        translate(center.x - 120f * factor, center.y - 138f * factor)
        scale(factor, factor, Offset.Zero)
    }, draw)
}

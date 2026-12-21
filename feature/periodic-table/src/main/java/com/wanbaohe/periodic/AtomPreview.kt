package com.wanbaohe.periodic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.wanbaohe.core.interfaces.chemistry.Element
import com.wanbaohe.core.interfaces.chemistry.Phase
import com.wanbaohe.engine.android.EngineCommands
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.surface.GameTextureView
import java.nio.ByteBuffer
import java.nio.ByteOrder

@Composable
internal fun AtomPreview(
    element: Element,
    phase: Phase?,
    kelvin: Int,
    tone: Tone,
    accent: Color,
    modifier: Modifier,
) {
    val engine = remember { EngineController("periodic-table") }
    DisposableEffect(engine) { onDispose { engine.close() } }
    LifecycleResumeEffect(engine) {
        engine.setPaused(false)
        onPauseOrDispose { engine.setPaused(true) }
    }
    var replay by remember { mutableIntStateOf(0) }
    val mode = if (phase == null || phase == Phase.Unknown) 0 else phase.ordinal + 1
    LaunchedEffect(element, mode, tone, accent, kelvin, replay) {
        val payload = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
        payload.putInt(mode).putInt(element.shells.size)
        repeat(7) { payload.putInt(element.shells.getOrElse(it) { 0 }) }
        fun putRgb(color: Color) {
            payload.putFloat(color.red).putFloat(color.green).putFloat(color.blue)
        }
        putRgb(tone.ink)
        putRgb(accent)
        payload.putInt(kelvin)
        engine.dispatch(EngineCommands.GAME_SPECIFIC, payload.array())
    }

    val halo = remember(tone) {
        Brush.radialGradient(listOf(tone.ink.copy(alpha = 0.13f), Color.Transparent))
    }
    Box(modifier) {
        if (mode == 0) Canvas(Modifier.fillMaxSize()) {
            drawCircle(halo)
            val stroke = Stroke(1.dp.toPx())
            val count = element.shells.size
            for (i in 1..count) {
                drawCircle(
                    color = tone.ink.copy(alpha = 0.32f),
                    radius = size.minDimension * (0.09f + 0.36f * i / count),
                    style = stroke
                )
            }
        }
        // No game snapshot polling. The native scene sleeps until a new model arrives.
        AndroidView(
            factory = { GameTextureView(it).apply { attach(engine) } },
            modifier = Modifier.fillMaxSize(),
            onRelease = { it.release() },
            update = {}
        )
        Box(Modifier.fillMaxSize().clickable { replay++ })
    }
}

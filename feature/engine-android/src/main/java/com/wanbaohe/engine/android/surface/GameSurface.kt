package com.wanbaohe.engine.android.surface

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot

interface GameRenderView {
    val androidView: View
    fun dispatchHaptics(eventSequence: Int, strength: Float)
    fun release()
}

@Composable
fun GameSurface(
    controller: EngineController,
    modifier: Modifier = Modifier,
    onSnapshot: (EngineSnapshot) -> Unit,
    translucent: Boolean = false,
    hapticsStrength: Int = 1,
    handleTouchInView: Boolean = true,
    onViewReady: ((View) -> Unit)? = null,
) {
    val context = LocalContext.current
    val currentOnSnapshot by rememberUpdatedState(onSnapshot)
    val currentHapticsStrength by rememberUpdatedState(hapticsStrength)
    val currentOnViewReady by rememberUpdatedState(onViewReady)
    val view: GameRenderView = remember(controller, translucent) {
        if (translucent) {
            GameTextureView(context).apply {
                attach(controller)
                setHandleTouchInView(handleTouchInView)
            }
        } else {
            GameSurfaceView(context).apply {
                attach(controller)
                setHandleTouchInView(handleTouchInView)
            }
        }
    }
    LaunchedEffect(view, handleTouchInView) {
        when (view) {
            is GameSurfaceView -> view.setHandleTouchInView(handleTouchInView)
            is GameTextureView -> view.setHandleTouchInView(handleTouchInView)
        }
        currentOnViewReady?.invoke(view.androidView)
    }
    AndroidView(
        factory = { view.androidView },
        modifier = modifier,
    )
    LaunchedEffect(view) {
        var lastSequence = 0L
        var lastHapticSequence = 0
        while (true) {
            withFrameNanos { }
            val snapshot = controller.readSnapshotIfChanged(lastSequence) ?: continue
            lastSequence = snapshot.sequence
            currentOnSnapshot(snapshot)
            if (snapshot.eventSequence != lastHapticSequence) {
                lastHapticSequence = snapshot.eventSequence
                val level = currentHapticsStrength
                if (level > 0) {
                    val scaled = when (level) {
                        1 -> (snapshot.eventStrength * 0.65f).coerceIn(0.05f, 1f)
                        else -> (snapshot.eventStrength * 1.25f).coerceIn(0.1f, 1f)
                    }
                    view.dispatchHaptics(snapshot.eventSequence, scaled)
                }
            }
        }
    }
    DisposableEffect(view) {
        onDispose(view::release)
    }
}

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

package com.shifenmiao.marquee.screen

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.shifenmiao.marquee.screen.ui.MarqueeLampMaterial
import com.shifenmiao.marquee.screen.ui.MarqueeLampStage
import com.shifenmiao.model.marquee.MarqueeSettings
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle

@Composable
internal fun PureMarqueeOverlay(
    settings: MarqueeSettings,
    material: MarqueeLampMaterial,
    fallbackText: String,
    isPlaying: Boolean,
    foreground: Boolean,
    primaryColor: Color,
    onExit: () -> Unit,
    onTogglePlay: () -> Unit,
    onVelocityDelta: (Float) -> Unit,
    onPinchZoom: (Float) -> Unit,
) {
    val activity = LocalActivity.current
    val window = activity?.window

    MarqueeWindowBrightnessEffect(window = window, targetBrightness = 0.98f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(settings.marqueeBackgroundColor)),
    ) {
        MarqueeLampStage(
            settings = settings,
            material = material,
            fallbackText = fallbackText,
            isPlaying = isPlaying,
            active = foreground,
            trialPulseTick = 0,
            primaryColor = primaryColor,
            stageContentDescription = stringResource(ResR.string.ui_marquee_stage_desc),
            modifier = Modifier.fillMaxSize(),
            onTapStage = onTogglePlay,
            onVelocityDelta = onVelocityDelta,
            onPinchZoom = onPinchZoom,
        )

        GlassIconButton(
            onClick = onExit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(20.dp)
                .graphicsLayer { alpha = 0.36f },
            style = GlassStyle.Regular,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineClose,
                contentDescription = stringResource(ResR.string.ui_marquee_exit_pure),
            )
        }
    }

    BackHandler { onExit() }
}

@Composable
internal fun MarqueeWindowBrightnessEffect(
    window: Window?,
    targetBrightness: Float,
) {
    if (window == null) return
    DisposableEffect(window, targetBrightness) {
        val original = window.attributes.screenBrightness
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        val originalLightStatus = controller.isAppearanceLightStatusBars
        val originalLightNav = controller.isAppearanceLightNavigationBars

        val params = window.attributes
        params.screenBrightness = targetBrightness
        window.attributes = params

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            val restore = window.attributes
            restore.screenBrightness = original
            window.attributes = restore
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = originalLightStatus
            controller.isAppearanceLightNavigationBars = originalLightNav
        }
    }
}

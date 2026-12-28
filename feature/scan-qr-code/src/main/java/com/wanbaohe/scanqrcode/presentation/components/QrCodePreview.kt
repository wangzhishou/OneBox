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

package com.wanbaohe.scanqrcode.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.shifenmiao.core.R as AppR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
internal fun QrCodePreview(
    artwork: QrArtwork,
    empty: Boolean,
    onInput: () -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    // Keep the empty stage visible until the first QR frame (or error) is ready so there is no blank flash.
    val showEmptyState = empty || (artwork.preview == null && artwork.error == null)
    AnimatedContent(
        targetState = showEmptyState,
        transitionSpec = {
            (fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = .97f))
                .togetherWith(fadeOut(motion.fastEffectsSpec()))
        },
        modifier = modifier.padding(horizontal = OneBoxDesignSystem.screenPadding, vertical = 12.dp),
        contentAlignment = Alignment.Center,
        label = "qrStage",
    ) { showEmpty ->
        when {
            showEmpty -> QrEmptyState(onInput, onPaste)
            artwork.error != null -> Text(
                text = stringResource(artwork.error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            artwork.preview != null -> Image(
                bitmap = remember(artwork.preview) { artwork.preview.asImageBitmap() },
                contentDescription = stringResource(R.string.qr_code),
                contentScale = ContentScale.Fit,
                modifier = Modifier.widthIn(max = 480.dp).fillMaxSize(.92f),
            )
        }
    }
}

@Composable
private fun QrEmptyState(onInput: () -> Unit, onPaste: () -> Unit) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val edge = min(min(maxWidth * .58f, maxHeight - 84.dp), 208.dp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (edge >= 76.dp) {
                QrGlassMark(
                    Modifier
                        .size(edge)
                        .graphicsLayer {
                            val progress = entrance.value
                            alpha = progress
                            val scale = 0.94f + 0.06f * progress
                            scaleX = scale
                            scaleY = scale
                        }
                        .clickable(
                            onClickLabel = stringResource(AppR.string.qr_studio_hint),
                            onClick = onInput,
                        )
                )
            }
            if (this@BoxWithConstraints.maxHeight >= 48.dp) {
                GlassButton(
                    onClick = onPaste,
                    shape = OneBoxDesignSystem.pillShape,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.LineContentPaste, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(AppR.string.qr_studio_paste), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

/** Decorative finder shapes only. No payload, camera permission or continuously animated layer. */
@Composable
private fun QrGlassMark(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val isLight = scheme.surface.luminance() > 0.5f
    val glass = LocalSettingsState.current.isGlassAlphaEnabled
    Spacer(modifier.drawWithCache {
        val unit = size.minDimension / 208f
        fun tint(light: Color, dark: Color) = Brush.linearGradient(
            listOf(lerp(light, scheme.surfaceContainerLowest, .2f), lerp(light, dark, .55f), dark),
            start = Offset.Zero, end = Offset(54f, 72f) * unit,
        )
        val primary = tint(scheme.primaryContainer, scheme.primary)
        val secondary = tint(scheme.tertiaryContainer, scheme.tertiary)
        val accent = tint(
            lerp(scheme.primaryContainer, scheme.tertiaryContainer, .5f),
            lerp(scheme.primary, scheme.tertiary, .5f),
        )
        val edge = Stroke(width = 1.6f * unit)
        val rimHighlight = Color.White.copy(alpha = if (isLight) .92f else .52f)
        val rimTail = (if (isLight) scheme.onTertiary else scheme.tertiary).copy(alpha = if (isLight) .72f else .28f)
        val rim = Brush.linearGradient(
            listOf(rimHighlight, Color.Transparent, rimTail),
            end = Offset(62f, 64f) * unit,
        )
        val ring = Path().apply {
            fillType = PathFillType.EvenOdd
            fun band(inset: Float, radius: Float) {
                val l = inset * unit
                val r = (72f - inset) * unit
                addRoundRect(RoundRect(l, l, r, r, CornerRadius(radius * unit)))
            }
            band(0f, 18f)
            band(13f, 8f)
            band(24f, 6f)
        }
        val dots = Path().apply {
            for (row in -7..7) for (column in -7..7) {
                if (row * row + column * column !in 40..53) continue
                val center = Offset(104f + column * 14f, 104f + row * 14f) * unit
                addOval(androidx.compose.ui.geometry.Rect(center, 1.05f * unit))
            }
        }
        onDrawBehind {
            drawPath(dots, scheme.primary, alpha = .16f)
            fun anchor(x: Float, y: Float, brush: Brush) = translate(x * unit, y * unit) {
                if (glass) translate(top = 3f * unit) { drawPath(ring, brush, alpha = .22f) }
                drawPath(ring, brush)
                drawPath(ring, rim, style = edge, alpha = if (glass) .9f else .58f)
            }
            fun tile(x: Float, y: Float, side: Float, brush: Brush) = translate(x * unit, y * unit) {
                val radius = CornerRadius(side * unit * .26f)
                val tileSize = Size(side * unit, side * unit)
                drawRoundRect(brush, size = tileSize, cornerRadius = radius)
                if (glass) drawRoundRect(rim, size = tileSize, cornerRadius = radius, alpha = .36f)
            }
            anchor(22f, 22f, primary)
            anchor(112f, 22f, secondary)
            anchor(22f, 112f, accent)
            tile(112f, 112f, 27f, primary)
            tile(160f, 110f, 17f, secondary)
            tile(112f, 164f, 17f, secondary)
            tile(152f, 151f, 30f, primary)
            tile(190f, 94f, 10f, accent)
        }
    })
}

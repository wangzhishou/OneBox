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

package com.shifenmiao.marquee.screen.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import androidx.compose.ui.graphics.asImageBitmap
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.marquee.screen.FullScreenMarqueeRenderer
import com.shifenmiao.marquee.screen.components.FireworksBackground
import com.shifenmiao.model.marquee.MarqueePresentationMode
import com.shifenmiao.model.marquee.MarqueeSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import androidx.compose.runtime.withFrameNanos
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

private class LampLayers(
    val core: ImageBitmap,
    val halo: ImageBitmap?,
    val srcSize: IntSize,
    val dstSize: IntSize,
    val padXLogical: Float,
    val centerYLogical: Float,
    val advanceLogical: Float,
    val dimGridPaint: android.graphics.Paint? = null,
)

private fun resolveLampTypeface(bold: Boolean, material: MarqueeLampMaterial): Typeface {
    val weight = when {
        material == MarqueeLampMaterial.EDITORIAL -> 800
        bold || material == MarqueeLampMaterial.LED_MATRIX -> Typeface.BOLD
        material == MarqueeLampMaterial.NEON -> 600
        else -> Typeface.NORMAL
    }
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Typeface.create(Typeface.DEFAULT, weight, false)
    } else {
        if (weight >= Typeface.BOLD) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
}

private fun createTextPaint(fontSizePx: Float, letterSpacingPx: Float, bold: Boolean, material: MarqueeLampMaterial): TextPaint =
    TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = fontSizePx
        color = android.graphics.Color.WHITE
        typeface = resolveLampTypeface(bold, material)
        letterSpacing = (letterSpacingPx / fontSizePx.coerceAtLeast(1f)).coerceIn(-0.2f, 1.0f)
    }

private fun buildLampLayers(
    rawText: String,
    fontSizePx: Float,
    letterSpacingPx: Float,
    bold: Boolean,
    material: MarqueeLampMaterial,
): LampLayers {
    val text = rawText.ifBlank { "OneBox" }.take(MAX_STAGE_CHARS)
    val fontPx = fontSizePx.coerceIn(12f, 900f)
    val paint = createTextPaint(fontPx, letterSpacingPx, bold, material)

    if (material == MarqueeLampMaterial.LED_MATRIX) {
        return buildLedLayers(text, paint, fontPx)
    }

    val measureLayout = buildSingleLineLayout(text, paint, fontPx)
    val lineWidth = measureLayout.getLineWidth(0).toFloat().coerceAtLeast(fontPx * 0.5f)
    val layoutHeight = measureLayout.height.toFloat().coerceAtLeast(fontPx)

    val glowRadius = if (material == MarqueeLampMaterial.NEON) fontPx * 0.19f else 0f
    val padX = (if (glowRadius > 0f) glowRadius * 3.0f else fontPx * 0.14f).coerceAtLeast(10f)
    val padY = (if (glowRadius > 0f) glowRadius * 2.8f else fontPx * 0.22f).coerceAtLeast(10f)

    val fullW = (lineWidth + padX * 2f).coerceAtLeast(fontPx)
    val fullH = (layoutHeight + padY * 2f).coerceAtLeast(fontPx)
    val bakeScale = minOf(1f, MAX_BITMAP_DIM / fullW, MAX_BITMAP_DIM / fullH)

    val bmpW = (fullW * bakeScale).roundToInt().coerceAtLeast(2)
    val bmpH = (fullH * bakeScale).roundToInt().coerceAtLeast(2)

    val coreBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val coreCanvas = android.graphics.Canvas(coreBitmap)
    coreCanvas.scale(bakeScale, bakeScale)
    coreCanvas.translate(padX, padY)
    measureLayout.draw(coreCanvas)

    val haloBitmap: Bitmap? = if (material == MarqueeLampMaterial.NEON && glowRadius > 1f) {
        Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).also { halo ->
            val haloCanvas = android.graphics.Canvas(halo)
            haloCanvas.scale(bakeScale, bakeScale)
            haloCanvas.translate(padX, padY)
            val haloPaint = TextPaint(paint).apply {
                alpha = 205
                maskFilter = BlurMaskFilter(glowRadius * 1.9f, BlurMaskFilter.Blur.NORMAL)
            }
            val wideLayout = buildSingleLineLayout(text, haloPaint, fontPx)
            wideLayout.draw(haloCanvas)
            haloPaint.maskFilter = BlurMaskFilter(glowRadius * 0.7f, BlurMaskFilter.Blur.NORMAL)
            haloPaint.alpha = 235
            val tightLayout = buildSingleLineLayout(text, haloPaint, fontPx)
            tightLayout.draw(haloCanvas)
        }
    } else null

    return LampLayers(
        core = coreBitmap.asImageBitmap(),
        halo = haloBitmap?.asImageBitmap(),
        srcSize = IntSize(bmpW, bmpH),
        dstSize = IntSize(bmpW, bmpH),
        padXLogical = padX,
        centerYLogical = padY + layoutHeight / 2f,
        advanceLogical = lineWidth + letterSpacingPx.coerceAtLeast(0f),
    )
}

private fun buildLedLayers(text: String, paint: TextPaint, fontPx: Float): LampLayers {
    val ledPaint = TextPaint(paint).apply { textSize = fontPx }
    val layout = buildSingleLineLayout(text, ledPaint, fontPx)
    val lineWidth = layout.getLineWidth(0).toFloat().coerceAtLeast(fontPx * 0.5f)
    val layoutHeight = layout.height.toFloat().coerceAtLeast(fontPx)

    val pitchPx = (fontPx / 13.5f).coerceIn(4.5f, 26f)
    val cols = (ceil(lineWidth / pitchPx).toInt() + 1).coerceIn(2, 900)
    val rows = (ceil(layoutHeight / pitchPx).toInt() + 1).coerceIn(2, 64)

    val maskBitmap = Bitmap.createBitmap(cols, rows, Bitmap.Config.ARGB_8888)
    val maskCanvas = android.graphics.Canvas(maskBitmap)
    maskCanvas.scale(1f / pitchPx, 1f / pitchPx)
    layout.draw(maskCanvas)

    val pad = pitchPx * 1.7f
    val fullW = cols * pitchPx + pad * 2f
    val fullH = rows * pitchPx + pad * 2f
    val bakeScale = minOf(1f, MAX_BITMAP_DIM / fullW, MAX_BITMAP_DIM / fullH)

    val bmpW = (fullW * bakeScale).roundToInt().coerceAtLeast(2)
    val bmpH = (fullH * bakeScale).roundToInt().coerceAtLeast(2)

    val coreBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val coreCanvas = android.graphics.Canvas(coreBitmap)
    coreCanvas.scale(bakeScale, bakeScale)

    val haloBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val haloCanvas = android.graphics.Canvas(haloBitmap)
    haloCanvas.scale(bakeScale, bakeScale)
    val haloDotPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        maskFilter = BlurMaskFilter(pitchPx * 0.42f, BlurMaskFilter.Blur.NORMAL)
    }
    val dotPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
    }
    val dotRadius = pitchPx * 0.38f

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val alpha = android.graphics.Color.alpha(maskBitmap.getPixel(c, r))
            if (alpha >= 105) {
                val cx = pad + (c + 0.5f) * pitchPx
                val cy = pad + (r + 0.5f) * pitchPx
                coreCanvas.drawCircle(cx, cy, dotRadius, dotPaint)
                haloCanvas.drawCircle(cx, cy, dotRadius, haloDotPaint)
            }
        }
    }

    val tileCells = 16
    val tileSide = (tileCells * pitchPx).roundToInt().coerceIn(64, 512)
    val tileBitmap = Bitmap.createBitmap(tileSide, tileSide, Bitmap.Config.ARGB_8888)
    val tileCanvas = android.graphics.Canvas(tileBitmap)
    val tileScale = tileSide.toFloat() / (tileCells * pitchPx)
    tileCanvas.scale(tileScale, tileScale)
    val dimDotPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(38, 255, 255, 255)
    }
    for (r in 0 until tileCells) {
        for (c in 0 until tileCells) {
            tileCanvas.drawCircle(
                (c + 0.5f) * pitchPx,
                (r + 0.5f) * pitchPx,
                pitchPx * 0.26f,
                dimDotPaint,
            )
        }
    }
    val shader = android.graphics.BitmapShader(
        tileBitmap,
        Shader.TileMode.REPEAT,
        Shader.TileMode.REPEAT,
    )
    val dimGridPaint = android.graphics.Paint().apply { this.shader = shader }

    return LampLayers(
        core = coreBitmap.asImageBitmap(),
        halo = haloBitmap.asImageBitmap(),
        srcSize = IntSize(bmpW, bmpH),
        dstSize = IntSize(bmpW, bmpH),
        padXLogical = pad,
        centerYLogical = pad + rows * pitchPx * 0.5f,
        advanceLogical = cols * pitchPx,
        dimGridPaint = dimGridPaint,
    )
}

private fun buildSingleLineLayout(text: String, paint: TextPaint, fontPx: Float): StaticLayout {
    val width = (paint.measureText(text) + fontPx * 0.6f).toInt().coerceAtLeast(fontPx.toInt() * 2)
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setMaxLines(1)
        .setLineSpacing(0f, 1f)
        .setIncludePad(true)
        .build()
}

@Composable
internal fun MarqueeLampStage(
    settings: MarqueeSettings,
    material: MarqueeLampMaterial,
    fallbackText: String,
    isPlaying: Boolean,
    active: Boolean,
    primaryColor: Color,
    stageContentDescription: String,
    modifier: Modifier = Modifier,
    onTapStage: () -> Unit = {},
    onVelocityDelta: (Float) -> Unit = {},
    onPinchZoom: (Float) -> Unit = {},
) {
    val density = LocalDensity.current
    val displayText = remember(settings.marqueeText, fallbackText) {
        (settings.marqueeText.ifBlank { fallbackText })
            .replace("\n", " ")
            .replace("\r", "")
            .trim()
            .ifBlank { fallbackText }
            .take(MAX_STAGE_CHARS)
    }
    val fontSizePx = with(density) { settings.marqueeTextSize.sp.toPx() }
    val letterSpacingPx = with(density) { settings.letterSpacing.sp.toPx() }
    val isClassic = settings.presentationMode == MarqueePresentationMode.ClassicMarquee

    val layers by produceState<LampLayers?>(
        null,
        isClassic,
        displayText,
        fontSizePx,
        letterSpacingPx,
        settings.marqueeBoldEnabled,
        material,
    ) {
        if (!isClassic) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            runCatching {
                buildLampLayers(displayText, fontSizePx, letterSpacingPx, settings.marqueeBoldEnabled, material)
            }.getOrNull()
        }
    }

    val textColor = Color(settings.marqueeTextColor)
    val boardColor = Color(settings.marqueeBackgroundColor)
    val running = isPlaying && active

    val offsetPx = remember { mutableFloatStateOf(0f) }
    val blinkAlpha = remember { mutableFloatStateOf(1f) }
    val bgFlashAlpha = remember { mutableFloatStateOf(0f) }

    val currentVelocityValue by rememberUpdatedState(settings.marqueeTextVelocity)
    val currentBlinkEnabled by rememberUpdatedState(settings.marqueeBlinkEnabled)
    val currentBgBlinkEnabled by rememberUpdatedState(settings.backgroundBlinkEnabled)
    val currentBlinkSpeed by rememberUpdatedState(settings.marqueeBlinkSpeed)
    val velocityPxPerSec = velocityUnitToPxPerSec(currentVelocityValue, density.density)
    val currentVelocityPx by rememberUpdatedState(velocityPxPerSec)
    val spacingPx = with(density) { settings.marqueeTextSpacing.dp.toPx() }

    val currentOffsetScrolling by rememberUpdatedState(isPlaying && active && isClassic)
    LaunchedEffect(running) {
        if (!running) {
            blinkAlpha.floatValue = 1f
            bgFlashAlpha.floatValue = 0f
            return@LaunchedEffect
        }
        var lastFrameNanos = 0L
        var blinkPhase = 0f
        while (isActive) {
            val now = withFrameNanos { it }
            if (lastFrameNanos != 0L) {
                val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
                if (currentOffsetScrolling) {
                    offsetPx.floatValue += currentVelocityPx * dt
                }
                if (currentBlinkEnabled || currentBgBlinkEnabled) {
                    blinkPhase += dt * currentBlinkSpeed.coerceIn(0.2f, 10f) * 2f * PI.toFloat()
                    blinkAlpha.floatValue = if (currentBlinkEnabled) {
                        0.45f + 0.55f * (0.5f + 0.5f * sin(blinkPhase))
                    } else {
                        1f
                    }
                    bgFlashAlpha.floatValue = if (currentBgBlinkEnabled) {
                        0.08f + 0.18f * (0.5f + 0.5f * sin(blinkPhase + 1.2f))
                    } else {
                        0f
                    }
                } else {
                    if (blinkAlpha.floatValue != 1f) blinkAlpha.floatValue = 1f
                    if (bgFlashAlpha.floatValue != 0f) bgFlashAlpha.floatValue = 0f
                }
            }
            lastFrameNanos = now
        }
    }

    LaunchedEffect(settings.marqueeBlinkEnabled) {
        if (!settings.marqueeBlinkEnabled) blinkAlpha.floatValue = 1f
    }

    LaunchedEffect(settings.backgroundBlinkEnabled) {
        if (!settings.backgroundBlinkEnabled) bgFlashAlpha.floatValue = 0f
    }

    val coreFilterNeon = remember(textColor) {
        ColorFilter.tint(lerp(textColor, Color.White, 0.58f), BlendMode.SrcIn)
    }
    val haloFilterNeon = remember(textColor) {
        ColorFilter.tint(textColor, BlendMode.SrcIn)
    }
    val coreFilterEditorial = remember(textColor) {
        ColorFilter.tint(textColor, BlendMode.SrcIn)
    }
    val ledCoreFilter = remember(textColor, primaryColor) {
        ColorFilter.tint(lerp(primaryColor, Color.White, 0.28f), BlendMode.SrcIn)
    }
    val ledHaloFilter = remember(primaryColor) {
        ColorFilter.tint(primaryColor, BlendMode.SrcIn)
    }


    Box(
        modifier = modifier
            .semantics { contentDescription = stageContentDescription }
            .background(boardColor)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTapStage() })
            }
            .pointerInput(material) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (zoom.isFinite() && zoom != 1f) onPinchZoom(zoom)
                    if (pan.x != 0f) onVelocityDelta(pan.x)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (settings.fireworksEnabled) {
            FireworksBackground(
                modifier = Modifier.fillMaxSize(),
                backgroundColor = boardColor,
            )
        }

        if (isClassic) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = if (settings.marqueeMirrorEnabled) -1f else 1f
                    },
            ) {
                val currentLayers = layers ?: return@Canvas
                if (material == MarqueeLampMaterial.LED_MATRIX) {
                    currentLayers.dimGridPaint?.let { gridPaint ->
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, gridPaint)
                        }
                    }
                }

                val bgFlash = bgFlashAlpha.floatValue
                if (bgFlash > 0.005f) {
                    drawRect(color = primaryColor, alpha = bgFlash)
                }

                val cycleWidth = (currentLayers.advanceLogical + spacingPx)
                    .coerceAtLeast(size.width * 0.45f)
                    .coerceAtLeast(48f)
                val offset = if (cycleWidth > 0f) {
                    ((offsetPx.floatValue % cycleWidth) + cycleWidth) % cycleWidth
                } else 0f
                val baseY = (size.height * 0.5f - currentLayers.centerYLogical).roundToInt()

                val blinkAlphaValue = blinkAlpha.floatValue
                var x = -offset
                while (x < size.width) {
                    val dstOffset = IntOffset((x - currentLayers.padXLogical).roundToInt(), baseY)
                    when (material) {
                        MarqueeLampMaterial.NEON -> {
                            currentLayers.halo?.let { halo ->
                                drawImage(
                                    image = halo,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = currentLayers.srcSize,
                                    dstOffset = dstOffset,
                                    dstSize = currentLayers.dstSize,
                                    alpha = 0.92f * blinkAlphaValue,
                                    colorFilter = haloFilterNeon,
                                )
                            }
                            drawImage(
                                image = currentLayers.core,
                                srcOffset = IntOffset.Zero,
                                srcSize = currentLayers.srcSize,
                                dstOffset = dstOffset,
                                dstSize = currentLayers.dstSize,
                                alpha = blinkAlphaValue,
                                colorFilter = coreFilterNeon,
                            )
                        }

                        MarqueeLampMaterial.LED_MATRIX -> {
                            currentLayers.halo?.let { halo ->
                                drawImage(
                                    image = halo,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = currentLayers.srcSize,
                                    dstOffset = dstOffset,
                                    dstSize = currentLayers.dstSize,
                                    alpha = 0.88f * blinkAlphaValue,
                                    colorFilter = ledHaloFilter,
                                )
                            }
                            drawImage(
                                image = currentLayers.core,
                                srcOffset = IntOffset.Zero,
                                srcSize = currentLayers.srcSize,
                                dstOffset = dstOffset,
                                dstSize = currentLayers.dstSize,
                                alpha = blinkAlphaValue,
                                colorFilter = ledCoreFilter,
                            )
                        }

                        MarqueeLampMaterial.EDITORIAL -> {
                            drawImage(
                                image = currentLayers.core,
                                srcOffset = IntOffset.Zero,
                                srcSize = currentLayers.srcSize,
                                dstOffset = dstOffset,
                                dstSize = currentLayers.dstSize,
                                alpha = blinkAlphaValue,
                                colorFilter = coreFilterEditorial,
                            )
                        }
                    }
                    x += cycleWidth
                }

                if (material == MarqueeLampMaterial.EDITORIAL) {
                    val stripWidth = size.width * 0.76f
                    val stripLeft = (size.width - stripWidth) * 0.5f
                    val stripTop = (size.height * 0.5f + settings.marqueeTextSize.sp.toPx() * 0.92f)
                        .coerceAtMost(size.height - 14.dp.toPx())
                    drawRect(
                        color = primaryColor,
                        topLeft = androidx.compose.ui.geometry.Offset(stripLeft, stripTop - 4.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(stripWidth, 10.dp.toPx()),
                        alpha = 0.16f,
                    )
                    drawRect(
                        color = primaryColor,
                        topLeft = androidx.compose.ui.geometry.Offset(stripLeft, stripTop),
                        size = androidx.compose.ui.geometry.Size(stripWidth, 2.dp.toPx()),
                        alpha = 0.92f,
                    )
                }

            }
        } else {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val stageWidthPx = constraints.maxWidth
                val stageHeightPx = constraints.maxHeight
                val fittedFontSp = remember(
                    settings.presentationMode,
                    displayText,
                    stageWidthPx,
                    stageHeightPx,
                    settings.marqueeTextSize,
                    settings.clockShowSeconds,
                    settings.countdownShowMillis,
                    density.density,
                    density.fontScale,
                ) {
                    fitStageFontSizeSp(
                        mode = settings.presentationMode,
                        text = displayText,
                        stageWidthPx = stageWidthPx,
                        stageHeightPx = stageHeightPx,
                        preferredSizeSp = settings.marqueeTextSize,
                        clockShowSeconds = settings.clockShowSeconds,
                        countdownShowMillis = settings.countdownShowMillis,
                        density = density.density,
                        fontScale = density.fontScale,
                    )
                }

                val stageTextColorArgb = when (material) {
                    MarqueeLampMaterial.NEON -> lerp(textColor, Color.White, 0.58f)
                    MarqueeLampMaterial.LED_MATRIX -> lerp(primaryColor, Color.White, 0.28f)
                    MarqueeLampMaterial.EDITORIAL -> textColor
                }.toArgb()

                val rendererSettings = remember(settings, displayText, stageTextColorArgb) {
                    settings.copy(
                        marqueeText = displayText,
                        marqueeTextColor = stageTextColorArgb,
                        marqueeBlinkEnabled = false,
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val flash = bgFlashAlpha.floatValue
                    if (flash > 0.005f) {
                        drawRect(color = primaryColor, alpha = flash)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = if (settings.marqueeBlinkEnabled) blinkAlpha.floatValue else 1f
                        },
                ) {
                    FullScreenMarqueeRenderer(
                        marqueeSettings = rendererSettings,
                        fontSizeSp = fittedFontSp,
                        blinkAlpha = 1f,
                        isPlaying = isPlaying && active,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

private fun fitStageFontSizeSp(
    mode: MarqueePresentationMode,
    text: String,
    stageWidthPx: Int,
    stageHeightPx: Int,
    preferredSizeSp: Float,
    clockShowSeconds: Boolean,
    countdownShowMillis: Boolean,
    density: Float,
    fontScale: Float,
): Float {
    if (stageWidthPx <= 0 || stageHeightPx <= 0 || density <= 0f || fontScale <= 0f) return 36f
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val targetW: Float
    val targetH: Float
    val probe: String
    when (mode) {
        MarqueePresentationMode.OneCharPerScreen -> {
            targetW = stageWidthPx * 0.72f
            targetH = stageHeightPx * 0.76f
            probe = if (text.isNotEmpty()) {
                String(Character.toChars(text.codePointAt(0)))
            } else {
                "字"
            }
        }

        MarqueePresentationMode.Clock -> {
            targetW = stageWidthPx * 0.86f
            targetH = stageHeightPx * 0.62f
            probe = if (clockShowSeconds) "00:00:00" else "00:00"
        }

        MarqueePresentationMode.Countdown -> {
            targetW = stageWidthPx * 0.86f
            targetH = stageHeightPx * 0.62f
            probe = if (countdownShowMillis) "00:00.00" else "00:00"
        }

        MarqueePresentationMode.Paged -> {
            targetW = stageWidthPx * 0.88f
            targetH = stageHeightPx * 0.42f
            probe = "abcdefghij"
        }

        MarqueePresentationMode.Bouncing -> {
            targetW = stageWidthPx * 0.78f
            targetH = stageHeightPx * 0.48f
            probe = text.take(6).ifBlank { "字" }
        }

        else -> {
            targetW = stageWidthPx * 0.88f
            targetH = stageHeightPx * 0.55f
            probe = text.take(6).ifBlank { "字" }
        }
    }

    paint.textSize = 100f
    val measuredW = paint.measureText(probe).coerceAtLeast(1f)
    val fm = paint.fontMetrics
    val measuredH = (fm.bottom - fm.top).coerceAtLeast(1f)
    val fittedPx = minOf(targetW / measuredW, targetH / measuredH) * 100f
    val fittedSp = fittedPx / (density * fontScale)
    return minOf(preferredSizeSp, fittedSp).coerceIn(14f, 200f)
}

private fun velocityUnitToPxPerSec(velocity: Float, density: Float): Float =
    (velocity.coerceIn(500f, 2000f) * 0.24f) * density

private const val MAX_STAGE_CHARS = 260
private const val MAX_BITMAP_DIM = 4096f

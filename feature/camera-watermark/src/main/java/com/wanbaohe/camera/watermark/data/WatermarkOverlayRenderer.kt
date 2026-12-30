/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.camera.watermark.data

import com.wanbaohe.watermark.template.domain.WatermarkHandoffConfig
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import androidx.camera.effects.Frame
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.t8rin.imagetoolbox.core.resources.R as CoreResourcesR
import com.wanbaohe.camera.watermark.R
import com.wanbaohe.camera.watermark.domain.CameraWatermarkStyle
import com.wanbaohe.watermark.template.domain.WatermarkOpticalEmblem
import com.wanbaohe.watermark.template.render.WatermarkPaperGrain
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.min

data class WatermarkOverlayState(
    val style: CameraWatermarkStyle = CameraWatermarkStyle.NONE,
    val emblem: WatermarkOpticalEmblem = WatermarkOpticalEmblem.LEICA,
    val darkClassicBand: Boolean = false,
    val signatureText: String = "",
    val deviceName: String = "",
    val deviceNameUpper: String = deviceName.uppercase(Locale.ROOT),
    val cameraParameters: String = "",
    val locationLabel: String = "",
    val coordinatesLabel: String = "",
    val altitudeLabel: String = "",
    val weatherLabel: String = "",
    val weatherDetailsLabel: String = "",
    val showLocation: Boolean = false,
    val showAltitude: Boolean = true,
    val showWeather: Boolean = true,
    val showTimestamp: Boolean = true,
    val showCameraParameters: Boolean = true,
    val hideUnavailableInfo: Boolean = false,
    /** 全画幅拍照取景时底部控制栏占取景画面高度的比例；录像与照片输出恒定为 0，确保成片不被 UI 边距影响。 */
    val previewBottomInsetFraction: Float = 0f,
    /** 全画幅拍照取景时顶部状态栏占取景画面高度的比例。 */
    val previewTopInsetFraction: Float = 0.08f,
    /** true 表示当前帧同时流向视频编码器，使用成片自然边距而非取景 UI 避让比例，防止录制成片水印跳动。 */
    val isVideoOutput: Boolean = false,
)

/**
 * 光学暗房与杂志级排版水印渲染器（实时取景 + 照片落盘共用）：
 * - 预览线程（overlayThread）与照片合成线程（ioExecutor）完全隔离各自的 [RenderScratch]
 *   （含独立 Paint/RectF/FontMetrics/DateFormat/Shader/Drawable 副本），零锁竞争且无并发覆盖；
 * - 复用内置 Montserrat 字体 + tnum 等宽数字与精细字距；
 * - 严格按开关控制位置/时间渲染，关闭位置后绝不泄露坐标。
 */
class WatermarkOverlayRenderer @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val appContext = context.applicationContext

    private val montserratRegular: Typeface = runCatching {
        ResourcesCompat.getFont(appContext, CoreResourcesR.font.montserrat_regular)
    }.getOrNull() ?: Typeface.SANS_SERIF

    private val montserratSemiBold: Typeface = runCatching {
        val base = ResourcesCompat.getFont(appContext, CoreResourcesR.font.montserrat_variable)
            ?: montserratRegular
        Typeface.create(base, Typeface.BOLD)
    }.getOrNull() ?: Typeface.DEFAULT_BOLD

    private val locationUnavailableText: String = appContext.getString(R.string.camera_location_not_available)
    private val weatherUnavailableText: String = appContext.getString(R.string.camera_weather_unavailable)
    private val weatherDetailsUnavailableText: String = appContext.getString(R.string.camera_weather_details_unavailable)
    private val altitudeUnavailableText: String = appContext.getString(R.string.camera_altitude_unavailable)

    // 预览与照片导出使用完全独立的线程专属绘图缓存，彻底避免并发竞争且不阻塞取景器
    private val previewScratch by lazy(LazyThreadSafetyMode.NONE) { RenderScratch(appContext) }
    private val viewfinderScratch by lazy(LazyThreadSafetyMode.NONE) { RenderScratch(appContext) }
    private val photoScratch by lazy(LazyThreadSafetyMode.NONE) { RenderScratch(appContext) }

    @Volatile
    private var topLuminance = 0.35f

    @Volatile
    private var bottomLuminance = 0.35f

    fun updateLuminance(top: Float, bottom: Float) {
        topLuminance = top.coerceIn(0f, 1f)
        bottomLuminance = bottom.coerceIn(0f, 1f)
    }

    /** 仅在 CameraX `overlayThread` 单线程调用。 */
    fun draw(frame: Frame, state: WatermarkOverlayState): Boolean {
        val canvas = frame.overlayCanvas
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (state.style == CameraWatermarkStyle.NONE) return true
        val scratch = previewScratch
        scratch.updateTime()
        val crop = frame.cropRect
        val saveCount = canvas.save()
        canvas.clipRect(crop)
        canvas.translate(crop.exactCenterX(), crop.exactCenterY())
        canvas.rotate(-frame.rotationDegrees.toFloat())
        if (frame.isMirroring) canvas.scale(-1f, 1f)
        val rotated = frame.rotationDegrees == 90 || frame.rotationDegrees == 270
        val width = (if (rotated) crop.height() else crop.width()).toFloat()
        val height = (if (rotated) crop.width() else crop.height()).toFloat()
        scratch.reusableBounds.set(-width / 2f, -height / 2f, width / 2f, height / 2f)
        drawContent(
            canvas = canvas,
            bounds = scratch.reusableBounds,
            state = state,
            scratch = scratch,
            topLuminance = topLuminance,
            bottomLuminance = bottomLuminance,
            usePreviewInsets = !state.isVideoOutput,
        )
        canvas.restoreToCount(saveCount)
        return true
    }

    /** 仅在 `ioExecutor` 单线程调用。 */
    fun drawPhoto(canvas: Canvas, bitmap: Bitmap, state: WatermarkOverlayState) {
        if (state.style == CameraWatermarkStyle.NONE) return
        val scratch = photoScratch
        scratch.updateTime()
        scratch.reusableBounds.set(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        drawContent(
            canvas = canvas,
            bounds = scratch.reusableBounds,
            state = state,
            scratch = scratch,
            topLuminance = sampleBitmapLuminance(bitmap, 0.02f, 0.16f),
            bottomLuminance = sampleBitmapLuminance(bitmap, 0.80f, 0.98f),
            usePreviewInsets = false,
        )
    }

    /** The viewfinder redraws on metadata/time changes independently of the camera stream. */
    fun drawPreview(canvas: Canvas, width: Float, height: Float, state: WatermarkOverlayState) {
        if (state.style == CameraWatermarkStyle.NONE) return
        val scratch = viewfinderScratch
        scratch.updateTime()
        scratch.reusableBounds.set(0f, 0f, width, height)
        drawContent(canvas, scratch.reusableBounds, state, scratch, topLuminance, bottomLuminance, !state.isVideoOutput)
    }

    private fun drawContent(
        canvas: Canvas,
        bounds: RectF,
        state: WatermarkOverlayState,
        scratch: RenderScratch,
        topLuminance: Float,
        bottomLuminance: Float,
        usePreviewInsets: Boolean,
    ) {
        when (state.style) {
            CameraWatermarkStyle.NONE -> Unit
            CameraWatermarkStyle.LEICA -> drawClassicBand(canvas, bounds, state, scratch, usePreviewInsets)
            CameraWatermarkStyle.TIMESTAMP -> drawFieldStamp(canvas, bounds, state, scratch, bottomLuminance, usePreviewInsets)
            CameraWatermarkStyle.MINIMAL -> drawHorizonMinimal(
                canvas = canvas,
                bounds = bounds,
                state = state,
                scratch = scratch,
                topLuminance = topLuminance,
                bottomLuminance = bottomLuminance,
                usePreviewInsets = usePreviewInsets,
            )
            CameraWatermarkStyle.COORDINATES -> drawQuartzTravel(canvas, bounds, state, scratch, usePreviewInsets)
            CameraWatermarkStyle.SIGNATURE -> drawAuthorSignature(canvas, bounds, state, scratch, bottomLuminance, usePreviewInsets)
        }
    }

    private fun drawClassicBand(
        canvas: Canvas,
        bounds: RectF,
        state: WatermarkOverlayState,
        scratch: RenderScratch,
        usePreviewInsets: Boolean,
    ) {
        val width = bounds.width()
        val height = bounds.height()
        val bandHeight = if (usePreviewInsets) width * WatermarkHandoffConfig.CLASSIC_BAND_RATIO
        else min(width * 0.128f, height * 0.22f)
        val previewBottomInset = if (usePreviewInsets) height * state.previewBottomInsetFraction else 0f
        val bandBottom = bounds.bottom - previewBottomInset
        scratch.bandRect.set(bounds.left, bandBottom - bandHeight, bounds.right, bandBottom)
        val bandRect = scratch.bandRect

        val isDark = state.darkClassicBand
        val bandBg = if (isDark) COLOR_DARKROOM_BAND else COLOR_PAPER_BAND
        val primaryInk = if (isDark) COLOR_DARKROOM_PRIMARY else COLOR_PAPER_PRIMARY
        val secondaryInk = if (isDark) COLOR_DARKROOM_SECONDARY else COLOR_PAPER_SECONDARY
        val dividerInk = if (isDark) COLOR_DARKROOM_DIVIDER else COLOR_PAPER_DIVIDER

        scratch.fillPaint.color = bandBg
        canvas.drawRect(bandRect, scratch.fillPaint)
        WatermarkPaperGrain.draw(
            canvas = canvas,
            left = bandRect.left,
            top = bandRect.top,
            right = bandRect.right,
            bottom = bandRect.bottom,
            isDarkSurface = isDark,
        )

        scratch.linePaint.color = dividerInk
        scratch.linePaint.strokeWidth = (bandHeight * 0.008f).coerceAtLeast(1f)
        canvas.drawLine(bandRect.left, bandRect.top, bandRect.right, bandRect.top, scratch.linePaint)

        val horizontalPadding = bandHeight * 0.30f
        val primarySize = bandHeight * 0.215f
        val secondarySize = bandHeight * 0.142f
        val left = bandRect.left + horizontalPadding
        val rightSectionWidth = bandRect.width() * 0.33f
        val dividerX = bandRect.right - rightSectionWidth - horizontalPadding
        val logoSize = bandHeight * 0.44f
        val logoCenterX = dividerX - bandHeight * 0.48f
        val centerY = bandRect.centerY()

        scratch.emblemDrawables[state.emblem]?.let { logo ->
            val ratio = if (logo.intrinsicHeight > 0) {
                logo.intrinsicWidth.toFloat() / logo.intrinsicHeight
            } else {
                1f
            }
            val logoWidth = logoSize * ratio
            if (state.emblem.adaptStrokeOnDarkBand) {
                DrawableCompat.setTint(logo, if (isDark) COLOR_DARKROOM_PRIMARY else COLOR_PAPER_PRIMARY)
            } else {
                DrawableCompat.setTintList(logo, null)
            }
            logo.setBounds(
                (logoCenterX - logoWidth / 2f).toInt(),
                (centerY - logoSize / 2f).toInt(),
                (logoCenterX + logoWidth / 2f).toInt(),
                (centerY + logoSize / 2f).toInt(),
            )
            logo.draw(canvas)
        }

        scratch.linePaint.color = dividerInk
        scratch.linePaint.strokeWidth = (bandHeight * 0.010f).coerceAtLeast(1f)
        canvas.drawLine(
            dividerX,
            bandRect.top + bandHeight * 0.24f,
            dividerX,
            bandRect.bottom - bandHeight * 0.24f,
            scratch.linePaint,
        )

        val leftWidth = (logoCenterX - logoSize * 0.72f - left - horizontalPadding * 0.5f).coerceAtLeast(0f)
        val primaryBaseline = bandRect.top + bandHeight * 0.44f
        val secondaryBaseline = bandRect.top + bandHeight * 0.71f

        drawEditorialText(
            canvas = canvas,
            scratch = scratch,
            text = state.deviceNameUpper,
            x = left,
            y = primaryBaseline,
            maxWidth = leftWidth,
            textSize = primarySize,
            color = primaryInk,
            bold = true,
            letterSpacing = 0.06f,
        )
        if (state.showTimestamp) {
            drawEditorialText(
                canvas = canvas,
                scratch = scratch,
                text = scratch.timestamp,
                x = left,
                y = secondaryBaseline,
                maxWidth = leftWidth,
                textSize = secondarySize,
                color = secondaryInk,
                bold = false,
                letterSpacing = 0.05f,
            )
        }

        val rightX = dividerX + horizontalPadding * 0.85f
        val rightAvailable = (bandRect.right - rightX - horizontalPadding).coerceAtLeast(0f)
        if (state.showCameraParameters) {
            drawEditorialText(
                canvas = canvas,
                scratch = scratch,
                text = state.cameraParameters.displayValue("--", state),
                x = rightX,
                y = primaryBaseline,
                maxWidth = rightAvailable,
                textSize = primarySize,
                color = primaryInk,
                bold = true,
                letterSpacing = 0.05f,
            )
        }
        if (state.showLocation) {
            val loc = state.locationLabel.ifBlank { state.coordinatesLabel }
                .displayValue(locationUnavailableText, state)
            drawEditorialText(
                canvas = canvas,
                scratch = scratch,
                text = loc,
                x = rightX,
                y = secondaryBaseline,
                maxWidth = rightAvailable,
                textSize = secondarySize,
                color = secondaryInk,
                bold = false,
                letterSpacing = 0.04f,
            )
        }
    }

    private fun drawHorizonMinimal(
        canvas: Canvas,
        bounds: RectF,
        state: WatermarkOverlayState,
        scratch: RenderScratch,
        topLuminance: Float,
        bottomLuminance: Float,
        usePreviewInsets: Boolean,
    ) {
        val width = bounds.width()
        val height = bounds.height()
        val sideMargin = width * 0.042f
        val textRef = if (usePreviewInsets) width else minOf(width, height)
        val primarySize = (textRef * 0.028f).coerceAtLeast(11f)
        val secondarySize = primarySize * 0.80f

        val topEdge = bounds.top + if (usePreviewInsets) height * state.previewTopInsetFraction else sideMargin * 0.85f
        val bottomEdge = bounds.bottom - if (usePreviewInsets) {
            height * state.previewBottomInsetFraction + sideMargin * 0.6f
        } else {
            sideMargin * 0.9f
        }

        val hasTop = state.showWeather || state.showAltitude || state.showLocation
        val hasBottom = state.showLocation || state.showTimestamp || state.showCameraParameters

        val topLightBg = topLuminance > 0.66f
        val bottomLightBg = bottomLuminance > 0.66f

        if (hasTop) {
            drawEdgeFeatherScrim(
                canvas = canvas,
                scratch = scratch,
                bounds = bounds,
                edgeY = topEdge,
                depth = primarySize * 4.4f,
                fromTop = true,
                lightBackground = topLightBg,
            )
        }
        if (hasBottom) {
            drawEdgeFeatherScrim(
                canvas = canvas,
                scratch = scratch,
                bounds = bounds,
                edgeY = bottomEdge,
                depth = primarySize * 4.8f,
                fromTop = false,
                lightBackground = bottomLightBg,
            )
        }

        val topInk = if (topLightBg) COLOR_INK_ON_BRIGHT else COLOR_INK_ON_DARK
        val topSubInk = if (topLightBg) COLOR_SUB_ON_BRIGHT else COLOR_SUB_ON_DARK
        val topShadow = if (topLightBg) COLOR_SHADOW_ON_BRIGHT else COLOR_SHADOW_ON_DARK

        val bottomInk = if (bottomLightBg) COLOR_INK_ON_BRIGHT else COLOR_INK_ON_DARK
        val bottomSubInk = if (bottomLightBg) COLOR_SUB_ON_BRIGHT else COLOR_SUB_ON_DARK
        val bottomShadow = if (bottomLightBg) COLOR_SHADOW_ON_BRIGHT else COLOR_SHADOW_ON_DARK

        val topBaseline = topEdge + primarySize * 1.2f
        if (state.showWeather) {
            val primary = state.weatherLabel.displayValue(weatherUnavailableText, state)
            val secondary = state.weatherDetailsLabel.displayValue(weatherDetailsUnavailableText, state)
            drawFloatingMetricBlock(
                canvas = canvas,
                scratch = scratch,
                anchorX = bounds.left + sideMargin,
                baselineY = topBaseline,
                maxWidth = width * 0.44f,
                primary = primary,
                secondary = secondary,
                primaryIcon = scratch.weatherIconFor(state.weatherLabel),
                secondaryIcon = scratch.windIcon,
                primarySize = primarySize,
                secondarySize = secondarySize,
                primaryColor = topInk,
                secondaryColor = topSubInk,
                shadowColor = topShadow,
                alignEnd = false,
                bottomUp = false,
            )
        }
        if (state.showAltitude || state.showLocation) {
            val altitude = if (state.showAltitude) {
                state.altitudeLabel.displayValue(altitudeUnavailableText, state)
            } else {
                ""
            }
            val coordinates = if (state.showLocation) {
                state.coordinatesLabel.displayValue("--°N --°E", state)
            } else {
                ""
            }
            drawFloatingMetricBlock(
                canvas = canvas,
                scratch = scratch,
                anchorX = bounds.right - sideMargin,
                baselineY = topBaseline,
                maxWidth = width * 0.40f,
                primary = altitude,
                secondary = coordinates,
                primaryIcon = scratch.altitudeIcon,
                secondaryIcon = scratch.coordinatesIcon,
                primarySize = primarySize,
                secondarySize = secondarySize,
                primaryColor = topInk,
                secondaryColor = topSubInk,
                shadowColor = topShadow,
                alignEnd = true,
                bottomUp = false,
            )
        }

        if (state.showLocation || state.showTimestamp) {
            val location = if (state.showLocation) {
                state.locationLabel.ifBlank { state.coordinatesLabel }.displayValue(locationUnavailableText, state)
            } else {
                ""
            }
            val time = if (state.showTimestamp) scratch.displayTimestamp else ""
            drawFloatingMetricBlock(
                canvas = canvas,
                scratch = scratch,
                anchorX = bounds.left + sideMargin,
                baselineY = bottomEdge,
                maxWidth = width * 0.54f,
                primary = location.ifBlank { time },
                secondary = if (location.isNotBlank()) time else "",
                primaryIcon = if (location.isNotBlank()) scratch.locationIcon else scratch.timeIcon,
                secondaryIcon = if (location.isNotBlank() && time.isNotBlank()) scratch.timeIcon else null,
                primarySize = primarySize,
                secondarySize = secondarySize,
                primaryColor = bottomInk,
                secondaryColor = bottomSubInk,
                shadowColor = bottomShadow,
                alignEnd = false,
                bottomUp = true,
            )
        }
        if (state.showCameraParameters) {
            drawFloatingMetricBlock(
                canvas = canvas,
                scratch = scratch,
                anchorX = bounds.right - sideMargin,
                baselineY = bottomEdge,
                maxWidth = width * 0.36f,
                primary = state.cameraParameters.displayValue("--", state),
                secondary = state.deviceNameUpper,
                primaryIcon = scratch.apertureIcon,
                secondaryIcon = null,
                primarySize = primarySize * 0.92f,
                secondarySize = secondarySize * 0.90f,
                primaryColor = bottomInk,
                secondaryColor = bottomSubInk,
                shadowColor = bottomShadow,
                alignEnd = true,
                bottomUp = true,
            )
        }
    }

    /**
     * 时间地点（Field Stamp）：严格遵守 showTimestamp 与 showLocation 开关，
     * 关闭位置后绝不回落输出经纬度或地址。
     */
    private fun drawFieldStamp(
        canvas: Canvas,
        bounds: RectF,
        state: WatermarkOverlayState,
        scratch: RenderScratch,
        bottomLuminance: Float,
        usePreviewInsets: Boolean,
    ) {
        val locationText = if (state.showLocation) {
            state.locationLabel.ifBlank { state.coordinatesLabel }
                .displayValue(locationUnavailableText, state)
        } else {
            ""
        }
        val primary = when {
            state.showTimestamp -> scratch.displayTimestamp
            state.showLocation -> locationText
            else -> ""
        }
        val secondary = when {
            state.showTimestamp && state.showLocation -> locationText
            primary.isNotBlank() && state.showCameraParameters -> state.deviceNameUpper
            else -> ""
        }
        if (primary.isBlank() && secondary.isBlank()) return

        val width = bounds.width()
        val height = bounds.height()
        val margin = width * 0.045f
        val bottomEdge = bounds.bottom - if (usePreviewInsets) {
            height * state.previewBottomInsetFraction + margin * 0.7f
        } else {
            margin
        }
        val textRef = if (usePreviewInsets) width else minOf(width, height)
        val primarySize = (textRef * 0.030f).coerceAtLeast(12f)
        val secondarySize = primarySize * 0.76f
        val lightBg = bottomLuminance > 0.68f

        drawEdgeFeatherScrim(
            canvas = canvas,
            scratch = scratch,
            bounds = bounds,
            edgeY = bottomEdge,
            depth = primarySize * 4.5f,
            fromTop = false,
            lightBackground = lightBg,
        )

        val primaryColor = if (lightBg) COLOR_INK_ON_BRIGHT else COLOR_INK_ON_DARK
        val secondaryColor = if (lightBg) COLOR_SUB_ON_BRIGHT else COLOR_SUB_ON_DARK
        val shadowColor = if (lightBg) COLOR_SHADOW_ON_BRIGHT else COLOR_SHADOW_ON_DARK

        val lineGap = primarySize * 0.42f
        val hasTwoLines = primary.isNotBlank() && secondary.isNotBlank()
        val totalHeight = if (hasTwoLines) primarySize + lineGap + secondarySize else primarySize
        val blockTop = bottomEdge - totalHeight

        val barWidth = (primarySize * 0.095f).coerceAtLeast(2f)
        val barLeft = bounds.left + margin
        scratch.accentRect.set(barLeft, blockTop + primarySize * 0.12f, barLeft + barWidth, bottomEdge - primarySize * 0.06f)
        scratch.fillPaint.color = COLOR_OPTICAL_AMBER
        canvas.drawRoundRect(scratch.accentRect, barWidth / 2f, barWidth / 2f, scratch.fillPaint)

        val textX = barLeft + barWidth + primarySize * 0.45f
        val maxWidth = width * 0.78f
        if (primary.isNotBlank()) {
            drawSoftShadowText(
                canvas = canvas,
                scratch = scratch,
                text = primary,
                x = textX,
                y = blockTop + primarySize * 0.92f,
                maxWidth = maxWidth,
                textSize = primarySize,
                color = primaryColor,
                shadowColor = shadowColor,
                bold = true,
                letterSpacing = 0.06f,
            )
        }
        if (secondary.isNotBlank()) {
            drawSoftShadowText(
                canvas = canvas,
                scratch = scratch,
                text = secondary,
                x = textX,
                y = bottomEdge - primarySize * 0.05f,
                maxWidth = maxWidth,
                textSize = secondarySize,
                color = secondaryColor,
                shadowColor = shadowColor,
                bold = false,
                letterSpacing = 0.05f,
            )
        }
    }

    private fun drawQuartzTravel(
        canvas: Canvas,
        bounds: RectF,
        state: WatermarkOverlayState,
        scratch: RenderScratch,
        usePreviewInsets: Boolean,
    ) {
        val width = bounds.width()
        val height = bounds.height()
        val margin = width * 0.048f
        val bottomEdge = bounds.bottom - if (usePreviewInsets) {
            height * state.previewBottomInsetFraction + margin * 0.75f
        } else {
            margin
        }
        val textRef = if (usePreviewInsets) width else minOf(width, height)
        val dateSize = (textRef * 0.032f).coerceAtLeast(12f)
        val coordSize = dateSize * 0.66f

        val dateLine = when {
            state.showTimestamp -> scratch.quartzDate
            state.showCameraParameters -> state.deviceNameUpper
            else -> ""
        }
        val coordLine = if (state.showLocation) {
            state.coordinatesLabel.ifBlank { state.locationLabel }.displayValue("--°N --°E", state)
        } else {
            ""
        }
        if (dateLine.isBlank() && coordLine.isBlank()) return

        if (dateLine.isNotBlank()) {
            scratch.primaryTextPaint.apply {
                color = COLOR_QUARTZ_AMBER
                textSize = dateSize
                typeface = montserratSemiBold
                letterSpacing = 0.14f
                textAlign = Paint.Align.RIGHT
                setShadowLayer(dateSize * 0.30f, 0f, 0f, COLOR_QUARTZ_GLOW)
            }
            val y = if (coordLine.isNotBlank()) bottomEdge - coordSize * 1.45f else bottomEdge
            canvas.drawText(dateLine, bounds.right - margin, y, scratch.primaryTextPaint)
            scratch.primaryTextPaint.clearShadowLayer()
            scratch.primaryTextPaint.textAlign = Paint.Align.LEFT
        }
        if (coordLine.isNotBlank()) {
            scratch.secondaryTextPaint.apply {
                color = COLOR_QUARTZ_SUB
                textSize = coordSize
                typeface = montserratRegular
                letterSpacing = 0.10f
                textAlign = Paint.Align.RIGHT
                setShadowLayer(coordSize * 0.24f, 0f, 1f, COLOR_SHADOW_ON_DARK)
            }
            val fitted = TextUtils.ellipsize(
                coordLine,
                scratch.secondaryTextPaint,
                width * 0.65f,
                TextUtils.TruncateAt.END,
            ).toString()
            canvas.drawText(fitted, bounds.right - margin, bottomEdge, scratch.secondaryTextPaint)
            scratch.secondaryTextPaint.clearShadowLayer()
            scratch.secondaryTextPaint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawAuthorSignature(
        canvas: Canvas,
        bounds: RectF,
        state: WatermarkOverlayState,
        scratch: RenderScratch,
        bottomLuminance: Float,
        usePreviewInsets: Boolean,
    ) {
        val text = scratch.formatSignature(state.signatureText, state.showTimestamp)
        val width = bounds.width()
        val height = bounds.height()
        val margin = width * 0.044f
        val textRef = if (usePreviewInsets) width else minOf(width, height)
        val textSize = (textRef * 0.024f).coerceAtLeast(11f)
        val bottomEdge = bounds.bottom - if (usePreviewInsets) {
            height * state.previewBottomInsetFraction + margin * 0.7f
        } else {
            margin
        }
        val lightBg = bottomLuminance > 0.68f
        scratch.primaryTextPaint.apply {
            color = if (lightBg) COLOR_INK_ON_BRIGHT else COLOR_INK_ON_DARK
            this.textSize = textSize
            typeface = montserratRegular
            letterSpacing = 0.14f
            textAlign = Paint.Align.RIGHT
            setShadowLayer(
                textSize * 0.22f,
                0f,
                textSize * 0.06f,
                if (lightBg) COLOR_SHADOW_ON_BRIGHT else COLOR_SHADOW_ON_DARK,
            )
        }
        val fitted = TextUtils.ellipsize(text, scratch.primaryTextPaint, width * 0.82f, TextUtils.TruncateAt.END).toString()
        canvas.drawText(fitted, bounds.right - margin, bottomEdge, scratch.primaryTextPaint)
        scratch.primaryTextPaint.clearShadowLayer()
        scratch.primaryTextPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawEdgeFeatherScrim(
        canvas: Canvas,
        scratch: RenderScratch,
        bounds: RectF,
        edgeY: Float,
        depth: Float,
        fromTop: Boolean,
        lightBackground: Boolean,
    ) {
        val startColor = if (lightBackground) {
            Color.argb(36, 250, 249, 246)
        } else {
            Color.argb(72, 8, 10, 14)
        }
        val topY = if (fromTop) bounds.top else (edgeY - depth).coerceAtLeast(bounds.top)
        val bottomY = if (fromTop) (edgeY + depth).coerceAtMost(bounds.bottom) else bounds.bottom
        val key = (topY.toInt().toLong() shl 32) xor
            (bottomY.toInt().toLong() shl 2) xor
            (if (lightBackground) 1L else 0L)
        val shader = if (fromTop) {
            if (key != scratch.lastTopScrimKey || scratch.topScrimShader == null) {
                scratch.lastTopScrimKey = key
                scratch.topScrimShader = LinearGradient(
                    0f, topY, 0f, bottomY,
                    startColor, Color.TRANSPARENT, Shader.TileMode.CLAMP,
                )
            }
            scratch.topScrimShader
        } else {
            if (key != scratch.lastBottomScrimKey || scratch.bottomScrimShader == null) {
                scratch.lastBottomScrimKey = key
                scratch.bottomScrimShader = LinearGradient(
                    0f, bottomY, 0f, topY,
                    startColor, Color.TRANSPARENT, Shader.TileMode.CLAMP,
                )
            }
            scratch.bottomScrimShader
        }
        scratch.scrimPaint.shader = shader
        scratch.scrimRect.set(bounds.left, topY, bounds.right, bottomY)
        canvas.drawRect(scratch.scrimRect, scratch.scrimPaint)
        scratch.scrimPaint.shader = null
    }

    private fun drawFloatingMetricBlock(
        canvas: Canvas,
        scratch: RenderScratch,
        anchorX: Float,
        baselineY: Float,
        maxWidth: Float,
        primary: String,
        secondary: String,
        primaryIcon: Drawable?,
        secondaryIcon: Drawable?,
        primarySize: Float,
        secondarySize: Float,
        primaryColor: Int,
        secondaryColor: Int,
        shadowColor: Int,
        alignEnd: Boolean,
        bottomUp: Boolean,
    ) {
        val hasPrimary = primary.isNotBlank()
        val hasSecondary = secondary.isNotBlank()
        if (!hasPrimary && !hasSecondary) return
        val lineStep = primarySize * 1.28f
        val primaryY = if (bottomUp && hasSecondary) baselineY - lineStep else baselineY
        val secondaryY = if (bottomUp) baselineY else baselineY + lineStep

        if (hasPrimary) {
            drawSingleMetricLine(
                canvas = canvas,
                scratch = scratch,
                text = primary,
                icon = primaryIcon,
                anchorX = anchorX,
                baselineY = primaryY,
                maxWidth = maxWidth,
                textSize = primarySize,
                color = primaryColor,
                shadowColor = shadowColor,
                bold = true,
                alignEnd = alignEnd,
            )
        }
        if (hasSecondary) {
            drawSingleMetricLine(
                canvas = canvas,
                scratch = scratch,
                text = secondary,
                icon = secondaryIcon,
                anchorX = anchorX,
                baselineY = secondaryY,
                maxWidth = maxWidth,
                textSize = secondarySize,
                color = secondaryColor,
                shadowColor = shadowColor,
                bold = false,
                alignEnd = alignEnd,
            )
        }
    }

    private fun drawSingleMetricLine(
        canvas: Canvas,
        scratch: RenderScratch,
        text: String,
        icon: Drawable?,
        anchorX: Float,
        baselineY: Float,
        maxWidth: Float,
        textSize: Float,
        color: Int,
        shadowColor: Int,
        bold: Boolean,
        alignEnd: Boolean,
    ) {
        val paint = if (bold) scratch.primaryTextPaint else scratch.secondaryTextPaint
        paint.color = color
        paint.textSize = textSize
        paint.typeface = if (bold) montserratSemiBold else montserratRegular
        paint.letterSpacing = 0.04f
        paint.textAlign = Paint.Align.LEFT
        paint.setShadowLayer(textSize * 0.22f, 0f, textSize * 0.06f, shadowColor)

        val iconSlot = if (icon != null) textSize * 1.32f else 0f
        val availableText = (maxWidth - iconSlot).coerceAtLeast(0f)
        if (availableText <= 0f) return
        val fitted = TextUtils.ellipsize(text, paint, availableText, TextUtils.TruncateAt.END).toString()
        val measured = paint.measureText(fitted)
        val totalWidth = iconSlot + measured
        val startX = if (alignEnd) anchorX - totalWidth else anchorX

        if (icon != null) {
            drawWatermarkIcon(canvas, scratch, icon, startX, baselineY, textSize, color, paint)
        }
        canvas.drawText(fitted, startX + iconSlot, baselineY, paint)
        paint.clearShadowLayer()
    }

    private fun drawWatermarkIcon(
        canvas: Canvas,
        scratch: RenderScratch,
        icon: Drawable,
        x: Float,
        baseline: Float,
        textSize: Float,
        color: Int,
        paint: TextPaint,
    ) {
        val iconSize = textSize * 0.96f
        paint.getFontMetrics(scratch.fontMetrics)
        val textCenter = baseline + (scratch.fontMetrics.ascent + scratch.fontMetrics.descent) / 2f
        val left = x.toInt()
        val top = (textCenter - iconSize / 2f).toInt()
        DrawableCompat.setTint(icon, color)
        icon.setBounds(left, top, left + iconSize.toInt(), top + iconSize.toInt())
        icon.draw(canvas)
    }

    private fun drawEditorialText(
        canvas: Canvas,
        scratch: RenderScratch,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        textSize: Float,
        color: Int,
        bold: Boolean,
        letterSpacing: Float,
    ) {
        if (text.isBlank() || maxWidth <= 0f) return
        val paint = if (bold) scratch.primaryTextPaint else scratch.secondaryTextPaint
        paint.clearShadowLayer()
        paint.color = color
        paint.textSize = textSize
        paint.typeface = if (bold) montserratSemiBold else montserratRegular
        paint.letterSpacing = letterSpacing
        paint.textAlign = Paint.Align.LEFT
        // Keep exposure values intact, even on devices reporting long model names.
        val width = paint.measureText(text)
        if (width > maxWidth) {
            paint.textSize = textSize * (maxWidth / width).coerceAtLeast(0.78f)
        }
        var end = text.length
        while (end > 0 && paint.measureText(text, 0, end) > maxWidth) {
            val boundary = text.lastIndexOf(' ', end - 1)
            if (boundary <= 0) {
                val fitted = TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END)
                canvas.drawText(fitted, 0, fitted.length, x, y, paint)
                return
            }
            end = boundary
        }
        canvas.drawText(text, 0, end, x, y, paint)
    }

    private fun drawSoftShadowText(
        canvas: Canvas,
        scratch: RenderScratch,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        textSize: Float,
        color: Int,
        shadowColor: Int,
        bold: Boolean,
        letterSpacing: Float,
    ) {
        if (text.isBlank() || maxWidth <= 0f) return
        val paint = if (bold) scratch.primaryTextPaint else scratch.secondaryTextPaint
        paint.color = color
        paint.textSize = textSize
        paint.typeface = if (bold) montserratSemiBold else montserratRegular
        paint.letterSpacing = letterSpacing
        paint.textAlign = Paint.Align.LEFT
        paint.setShadowLayer(textSize * 0.22f, 0f, textSize * 0.06f, shadowColor)
        val fitted = TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(fitted, x, y, paint)
        paint.clearShadowLayer()
    }

    private fun sampleBitmapLuminance(bitmap: Bitmap, startFraction: Float, endFraction: Float): Float {
        val startY = (bitmap.height * startFraction).toInt().coerceIn(0, bitmap.height - 1)
        val endY = (bitmap.height * endFraction).toInt().coerceIn(startY + 1, bitmap.height)
        val stepY = ((endY - startY) / 8).coerceAtLeast(1)
        val stepX = (bitmap.width / 12).coerceAtLeast(1)
        var sum = 0L
        var count = 0
        for (y in startY until endY step stepY) {
            for (x in 0 until bitmap.width step stepX) {
                val color = bitmap.getPixel(x, y)
                sum += (Color.red(color) * 0.2126 + Color.green(color) * 0.7152 + Color.blue(color) * 0.0722).toLong()
                count++
            }
        }
        return if (count == 0) 0.35f else sum.toFloat() / count / 255f
    }

    private fun String.displayValue(placeholder: String, state: WatermarkOverlayState): String =
        ifBlank { if (state.hideUnavailableInfo) "" else placeholder }

    /**
     * 线程独占渲染工作区：预览线程与照片合成线程各自持有一份，避免跨线程共享可变状态。
     */
    private class RenderScratch(appContext: Context) {
        val emblemDrawables: Map<WatermarkOpticalEmblem, Drawable?> =
            WatermarkOpticalEmblem.entries.associateWith { emblem ->
                ContextCompat.getDrawable(appContext, emblem.drawableRes)?.constantState?.newDrawable()?.mutate()
                    ?: ContextCompat.getDrawable(appContext, emblem.drawableRes)?.mutate()
            }
        val sunIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_sun)
        val cloudIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_cloud)
        val rainIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_rain)
        val snowIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_snow)
        val windIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_wind)
        val altitudeIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_altitude)
        val locationIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_location)
        val coordinatesIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_coordinates)
        val timeIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_time)
        val apertureIcon: Drawable? = freshDrawable(appContext, R.drawable.ic_watermark_aperture)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val primaryTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            fontFeatureSettings = "tnum"
        }
        val secondaryTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            fontFeatureSettings = "tnum"
        }
        val fontMetrics = Paint.FontMetrics()
        val bandRect = RectF()
        val scrimRect = RectF()
        val accentRect = RectF()
        val reusableBounds = RectF()

        private val timestampFormat = SimpleDateFormat("yyyy.MM.dd  HH:mm", Locale.US)
        private val displayTimestampFormat = SimpleDateFormat("yyyy.MM.dd · HH:mm", Locale.US)
        private val quartzDateFormat = SimpleDateFormat("''yy  MM  dd", Locale.US)
        private val signatureDateFormat = SimpleDateFormat("yyyy.MM.dd", Locale.US)
        private val reusableDate = Date()

        var lastTimestampSecond = -1L
        var timestamp = ""
        var displayTimestamp = ""
        var quartzDate = ""
        var signatureDate = ""

        private var cachedSigInput: String? = null
        private var cachedSigWithTime = false
        private var cachedSigDate = ""
        private var cachedSigFormatted = ""

        var lastBottomScrimKey = 0L
        var bottomScrimShader: LinearGradient? = null
        var lastTopScrimKey = 0L
        var topScrimShader: LinearGradient? = null

        fun updateTime() {
            val now = System.currentTimeMillis()
            val second = now / 1000L
            if (second == lastTimestampSecond) return
            lastTimestampSecond = second
            reusableDate.time = now
            timestamp = timestampFormat.format(reusableDate)
            displayTimestamp = displayTimestampFormat.format(reusableDate)
            quartzDate = quartzDateFormat.format(reusableDate)
            signatureDate = signatureDateFormat.format(reusableDate)
        }

        fun formatSignature(signatureText: String, showTimestamp: Boolean): String {
            if (signatureText == cachedSigInput &&
                showTimestamp == cachedSigWithTime &&
                signatureDate == cachedSigDate
            ) {
                return cachedSigFormatted
            }
            cachedSigInput = signatureText
            cachedSigWithTime = showTimestamp
            cachedSigDate = signatureDate
            val author = signatureText.trim().ifBlank { "ONEBOX" }.uppercase(Locale.ROOT)
            cachedSigFormatted = if (showTimestamp) {
                "© $author  ·  $signatureDate"
            } else {
                "© $author"
            }
            return cachedSigFormatted
        }

        fun weatherIconFor(label: String): Drawable? = when {
            label.contains("雪") || label.contains("snow", ignoreCase = true) -> snowIcon
            label.contains("雨") || label.contains("雷") ||
                label.contains("rain", ignoreCase = true) ||
                label.contains("storm", ignoreCase = true) -> rainIcon
            label.contains("云") || label.contains("阴") ||
                label.contains("cloud", ignoreCase = true) ||
                label.contains("overcast", ignoreCase = true) -> cloudIcon
            else -> sunIcon
        }

        private fun freshDrawable(context: Context, resId: Int): Drawable? =
            ContextCompat.getDrawable(context, resId)?.constantState?.newDrawable()?.mutate()
                ?: ContextCompat.getDrawable(context, resId)?.mutate()
    }

    private companion object {
        val COLOR_PAPER_BAND = Color.rgb(250, 249, 246)
        val COLOR_PAPER_PRIMARY = Color.rgb(26, 25, 24)
        val COLOR_PAPER_SECONDARY = Color.rgb(115, 112, 107)
        val COLOR_PAPER_DIVIDER = Color.rgb(227, 224, 218)

        val COLOR_DARKROOM_BAND = Color.rgb(20, 20, 22)
        val COLOR_DARKROOM_PRIMARY = Color.rgb(242, 240, 236)
        val COLOR_DARKROOM_SECONDARY = Color.rgb(142, 142, 147)
        val COLOR_DARKROOM_DIVIDER = Color.rgb(46, 46, 52)

        val COLOR_INK_ON_DARK = Color.rgb(248, 246, 241)
        val COLOR_SUB_ON_DARK = Color.argb(214, 240, 237, 230)
        val COLOR_SHADOW_ON_DARK = Color.argb(110, 0, 0, 0)

        val COLOR_INK_ON_BRIGHT = Color.rgb(24, 26, 29)
        val COLOR_SUB_ON_BRIGHT = Color.argb(205, 36, 39, 44)
        val COLOR_SHADOW_ON_BRIGHT = Color.argb(95, 255, 255, 255)

        val COLOR_OPTICAL_AMBER = Color.rgb(232, 184, 109)
        val COLOR_QUARTZ_AMBER = Color.rgb(245, 179, 88)
        val COLOR_QUARTZ_SUB = Color.argb(228, 248, 232, 200)
        val COLOR_QUARTZ_GLOW = Color.argb(140, 232, 128, 30)
    }
}

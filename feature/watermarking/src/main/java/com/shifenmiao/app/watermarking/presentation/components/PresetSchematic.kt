/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.shifenmiao.app.watermarking.presentation.components

import com.shifenmiao.app.watermarking.domain.model.WatermarkFrame
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.shifenmiao.app.watermarking.domain.model.WatermarkContent
import com.shifenmiao.app.watermarking.domain.model.WatermarkElement
import com.shifenmiao.app.watermarking.domain.model.kind
import com.shifenmiao.app.watermarking.domain.preset.BuiltinWatermarkPresets
import com.shifenmiao.app.watermarking.domain.preset.WatermarkPreset
import com.shifenmiao.app.watermarking.presentation.model.sampleText
import com.shifenmiao.app.watermarking.presentation.model.title
import com.shifenmiao.app.watermarking.presentation.panels.PhotoMountThumbnail
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoAwesomeMosaic
import com.wanbaohe.watermark.template.domain.BuiltinTemplateId
import com.wanbaohe.watermark.template.domain.WatermarkSampleBackdrop
import kotlin.math.roundToInt

private val EditorialMontserratFont = FontFamily(
    Font(R.font.montserrat_regular, FontWeight.Normal),
)

/**
 * 策展级预设预览：供引导画廊首屏、焦点预览台和编辑器「模板」面板共用。
 * 使用精选低饱和摄影样片 + 真实杂志级微排版，彻底告别刺眼草地底图与粗糙灰框占位。
 */
@Composable
fun PresetSchematic(
    preset: WatermarkPreset,
    modifier: Modifier = Modifier,
    height: Dp = 82.dp,
    isHero: Boolean = false,
) {
    preset.document.mount?.let { mount ->
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .background(
                    MaterialTheme.colorScheme.surfaceContainer,
                ),
            contentAlignment = Alignment.Center,
        ) {
            PhotoMountThumbnail(mount = mount, height = if (isHero) height - 20.dp else height - 8.dp)
        }
        return
    }
    if (preset.id == BuiltinTemplateId.LEICA_CLASSIC.id) {
        LeicaPresetSchematic(preset = preset, modifier = modifier, height = height, isHero = isHero)
        return
    }
    if (preset.id == BuiltinTemplateId.PRIVACY_REDACTION.id) {
        SchematicBackdrop(
            backdropRes = WatermarkSampleBackdrop.STUDIO_STILL.drawableRes,
            modifier = modifier,
            height = height,
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (isHero) 56.dp else 40.dp)
                    .background(Color(0x660A0B0D), MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineAutoAwesomeMosaic,
                    contentDescription = null,
                    tint = Color(0xFFF8F6F1),
                    modifier = Modifier.size(if (isHero) 28.dp else 22.dp),
                )
            }
        }
        return
    }
    val elements = preset.document.elements.take(3)
    val documentSample = preset.id == BuiltinWatermarkPresets.DOCUMENT_USE
    val backdropRes = WatermarkSampleBackdrop.forPresetId(preset.id).drawableRes
    SchematicBackdrop(
        backdropRes = backdropRes,
        modifier = modifier,
        height = height,
        documentSample = documentSample,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            elements.forEach { element ->
                val spots = if (element.layout.isRepeated) {
                    listOf(
                        -0.04f to 0.16f, 0.36f to 0.16f, 0.76f to 0.16f,
                        0.16f to 0.48f, 0.56f to 0.48f, 0.96f to 0.48f,
                        -0.04f to 0.80f, 0.36f to 0.80f, 0.76f to 0.80f,
                    )
                } else {
                    listOf(element.transform.centerX to element.transform.centerY)
                }
                val isSignature = preset.id == BuiltinWatermarkPresets.SIGNATURE
                spots.forEach { (x, y) ->
                    SchematicLabel(
                        text = presetLabel(element),
                        color = if (documentSample) {
                            Color(0xFF424A57).copy(alpha = 0.50f)
                        } else {
                            Color(element.style.color).copy(
                                alpha = (Color(element.style.color).alpha * element.transform.alpha)
                                    .coerceIn(0.28f, 0.96f),
                            )
                        },
                        x = x,
                        y = y,
                        rotation = element.transform.rotation,
                        width = maxWidth,
                        height = maxHeight,
                        labelWidth = when {
                            documentSample -> maxWidth * 0.54f
                            isSignature -> maxWidth * 0.62f
                            isHero -> maxWidth * 0.58f
                            else -> 84.dp
                        },
                        fontSize = when {
                            isSignature && isHero -> 12.sp
                            isHero -> 12.sp
                            else -> 9.5.sp
                        },
                        letterSpacing = if (isSignature) 0.12.sp else 0.03.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun LeicaPresetSchematic(
    preset: WatermarkPreset,
    modifier: Modifier,
    height: Dp,
    isHero: Boolean,
) {
    val band = (preset.document.frame as? WatermarkFrame.BottomBand)?.color
    val paper = Color(band ?: 0xFFFAF9F6.toInt())
    val dark = paper.luminance() < 0.4f
    val ink = if (dark) Color(0xFFF2F0EC) else Color(0xFF1A1918)
    val secondary = if (dark) Color(0xFFBBBBBE) else Color(0xFF625F5C)
    val emblem = preset.document.elements.firstOrNull { it.content is WatermarkContent.Image }
    val logo = (emblem?.content as? WatermarkContent.Image)?.builtinResId ?: 0
    val bandHeight = if (isHero) 54.dp else 24.dp
    val titleSize = 12.sp
    val subSize = 10.sp
    val logoSize = if (isHero) 21.dp else 14.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            CuratedSampleImage(
                drawableRes = WatermarkSampleBackdrop.GOLDEN_HOUR.drawableRes,
                targetHeight = height - bandHeight,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(bandHeight)
                .background(paper)
                .padding(horizontal = if (isHero) 12.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isHero) {
                BandLines(ink, Modifier.weight(1f))
            } else Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "ONEBOX M11",
                    fontFamily = EditorialMontserratFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = titleSize,
                    lineHeight = titleSize * 1.15f,
                    letterSpacing = 0.4.sp,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "2026.12.29  16:40",
                    fontFamily = EditorialMontserratFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = subSize,
                    lineHeight = subSize * 1.15f,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (logo != 0) Image(
                painter = painterResource(logo),
                colorFilter = emblem?.style?.color?.takeIf { it != 0 }?.let { ColorFilter.tint(Color(it)) },
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(logoSize),
            )
            Spacer(Modifier.width(if (isHero) 8.dp else 5.dp))
            Box(
                Modifier
                    .width(0.75.dp)
                    .height(if (isHero) 20.dp else 12.dp)
                    .background(Color(0xFFE3E0DA)),
            )
            Spacer(Modifier.width(if (isHero) 8.dp else 5.dp))
            if (!isHero) {
                BandLines(ink, Modifier.weight(0.75f))
            } else Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "35mm  f/1.4",
                    fontFamily = EditorialMontserratFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = titleSize,
                    lineHeight = titleSize * 1.15f,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "1/250s  ISO100",
                    fontFamily = EditorialMontserratFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = subSize,
                    lineHeight = subSize * 1.15f,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BandLines(ink: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Spacer(Modifier.fillMaxWidth(0.8f).height(2.dp).background(ink))
        Spacer(Modifier.fillMaxWidth(0.58f).height(1.dp).background(ink))
    }
}

@Composable
private fun SchematicBackdrop(
    backdropRes: Int,
    modifier: Modifier,
    height: Dp,
    documentSample: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds(),
    ) {
        if (documentSample) {
            DocumentCardWireframe(Modifier.fillMaxSize())
        } else {
            CuratedSampleImage(
                drawableRes = backdropRes,
                targetHeight = height,
                modifier = Modifier.fillMaxSize(),
            )
            // 极克制的底缘柔光压暗，保留画面层次同时确保浅色落款清晰
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x140A0B0D),
                            0.55f to Color.Transparent,
                            1f to Color(0x420A0B0D),
                        ),
                    ),
            )
        }
        content()
    }
}

/** 0 KB 极简抽象证件矢量线框：克制、精密、不含任何真实个人资料。 */
@Composable
private fun DocumentCardWireframe(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Color(0xFFF3F1EC))
        val w = size.width
        val h = size.height
        val padX = w * 0.11f
        val padY = h * 0.14f
        val cardW = w - padX * 2f
        val cardH = h - padY * 2f
        val radius = CornerRadius(cardH * 0.10f, cardH * 0.10f)

        // 卡片纸面与极细边框
        drawRoundRect(
            color = Color(0xFFFAF9F6),
            topLeft = Offset(padX, padY),
            size = Size(cardW, cardH),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = Color(0xFFDAD5CC),
            topLeft = Offset(padX, padY),
            size = Size(cardW, cardH),
            cornerRadius = radius,
            style = Stroke(width = 1.dp.toPx()),
        )
        // 左侧微缩人像安全框
        val photoLeft = padX + cardW * 0.08f
        val photoTop = padY + cardH * 0.22f
        val photoW = cardW * 0.24f
        val photoH = cardH * 0.56f
        drawRoundRect(
            color = Color(0xFFE7E4DC),
            topLeft = Offset(photoLeft, photoTop),
            size = Size(photoW, photoH),
            cornerRadius = CornerRadius(cardH * 0.05f, cardH * 0.05f),
        )
        val silhouette = Color(0xFFC7C2B8)
        drawCircle(
            color = silhouette,
            radius = photoW * 0.22f,
            center = Offset(photoLeft + photoW * 0.5f, photoTop + photoH * 0.36f),
        )
        drawRoundRect(
            color = silhouette,
            topLeft = Offset(photoLeft + photoW * 0.18f, photoTop + photoH * 0.62f),
            size = Size(photoW * 0.64f, photoH * 0.28f),
            cornerRadius = CornerRadius(photoW * 0.32f, photoW * 0.32f),
        )
        // 右侧信息微横线
        val lineLeft = photoLeft + photoW + cardW * 0.09f
        val barInk = Color(0xFFD4CFC5)
        val lineH = (cardH * 0.065f).coerceAtLeast(2f)
        listOf(0.42f to 0.28f, 0.34f to 0.46f, 0.48f to 0.64f).forEach { (ratio, yFrac) ->
            drawRoundRect(
                color = barInk,
                topLeft = Offset(lineLeft, padY + cardH * yFrac),
                size = Size(cardW * ratio, lineH),
                cornerRadius = CornerRadius(lineH / 2f, lineH / 2f),
            )
        }
    }
}

@Composable
internal fun CuratedSampleImage(
    drawableRes: Int,
    targetHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val targetPx = remember(targetHeight, density) {
        with(density) { (targetHeight.toPx() * 1.6f).roundToInt().coerceIn(220, 720) }
    }
    val request = remember(context, drawableRes, targetPx) {
        ImageRequest.Builder(context)
            .data(drawableRes)
            .size(targetPx)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
private fun SchematicLabel(
    text: String,
    color: Color,
    x: Float,
    y: Float,
    rotation: Float,
    width: Dp,
    height: Dp,
    labelWidth: Dp = 84.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 10.sp,
    letterSpacing: androidx.compose.ui.unit.TextUnit = 0.03.sp,
) {
    Text(
        text = text,
        color = color,
        fontFamily = EditorialMontserratFont,
        fontWeight = FontWeight.Medium,
        fontSize = fontSize,
        letterSpacing = letterSpacing,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .offset(x = width * x - labelWidth / 2, y = height * y - 8.dp)
            .width(labelWidth)
            .graphicsLayer { rotationZ = rotation },
    )
}

@Composable
private fun presetLabel(element: WatermarkElement): String {
    val content = element.content
    if (content is WatermarkContent.Image && content.imageData.isBlank() && content.builtinResId == 0) {
        return stringResource(R.string.watermark_pick_logo)
    }
    return content.sampleText()
}

@Composable
internal fun presetTypeNames(preset: WatermarkPreset): String = stringResource(
    com.wanbaohe.privacy.redaction.R.string.privacy_redaction_subtitle
).takeIf { preset.id == BuiltinTemplateId.PRIVACY_REDACTION.id }
    ?: preset.document.elements.map { it.content.kind.title() }.joinToString(" · ")

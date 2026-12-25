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
 */

package com.wanbaohe.blessingwall.screen

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.artwork.BlessingArtworkCanvas
import com.wanbaohe.blessingwall.artwork.BlessingArtworkRegistry
import com.wanbaohe.blessingwall.artwork.LocalBlessingStaticPreview
import com.wanbaohe.blessingwall.artwork.LocalBlessingUseGlBackdrop
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.blessingwall.ui.BlessingStageProtocol
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

internal enum class BlessingPosterStyle {
    GILDED_SLIP,
    AMULET_CARD,
}

/**
 * 收藏级祈福分享签（素笺流金 / 雅韵御守）：
 * - 融合实时截取的 OpenGL ES 3.0 静室光影底帧（有则叠加，无则优雅退回柔和径向光晕）；
 * - 细金双框藏书票比例 + 雅致心愿签文 + 等宽印章式计数落款。
 */
@Composable
internal fun BlessingSharePoster(
    type: BlessingType,
    title: String,
    count: Int,
    wish: String,
    fallbackWish: String,
    containerColor: Color,
    contentColor: Color,
    style: BlessingPosterStyle,
    backdropBitmap: Bitmap?,
    modifier: Modifier = Modifier,
) {
    val renderer = remember(type) { BlessingArtworkRegistry.rendererFor(type) }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainer
    val displayWish = wish.trim().ifBlank { fallbackWish.trim() }
    val backdropImage = remember(backdropBitmap) {
        backdropBitmap?.takeIf { !it.isRecycled }?.asImageBitmap()
    }

    val bgBrush = remember(style, containerColor, surfaceColor, surfaceContainer) {
        when (style) {
            BlessingPosterStyle.GILDED_SLIP -> Brush.verticalGradient(
                colors = listOf(
                    surfaceColor,
                    surfaceContainer,
                    containerColor,
                ),
            )
            BlessingPosterStyle.AMULET_CARD -> Brush.verticalGradient(
                colors = listOf(
                    containerColor,
                    surfaceContainer,
                    containerColor,
                ),
            )
        }
    }

    Box(
        modifier = modifier
            .width(340.dp)
            .height(580.dp)
            .background(brush = bgBrush),
    ) {
        // 叠加实时 OpenGL ES 3.0 氛围光影 / 3D 器物帧
        val has3DCapture = backdropImage != null && BlessingStageProtocol.is3DArtifact(type)
        if (backdropImage != null) {
            Image(
                bitmap = backdropImage,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = if (has3DCapture) 1.0f else if (style == BlessingPosterStyle.AMULET_CARD) 0.78f else 0.62f,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 藏书票/御守细金双框装饰线
        Canvas(modifier = Modifier.fillMaxSize()) {
            val insetOuter = 14.dp.toPx()
            val insetInner = 20.dp.toPx()
            val radiusOuter = 20.dp.toPx()
            val radiusInner = 16.dp.toPx()
            drawRoundRect(
                color = contentColor.copy(alpha = 0.18f),
                topLeft = Offset(insetOuter, insetOuter),
                size = Size(size.width - insetOuter * 2f, size.height - insetOuter * 2f),
                cornerRadius = CornerRadius(radiusOuter, radiusOuter),
                style = Stroke(width = 1.dp.toPx()),
            )
            if (style == BlessingPosterStyle.AMULET_CARD) {
                drawRoundRect(
                    color = contentColor.copy(alpha = 0.10f),
                    topLeft = Offset(insetInner, insetInner),
                    size = Size(size.width - insetInner * 2f, size.height - insetInner * 2f),
                    cornerRadius = CornerRadius(radiusInner, radiusInner),
                    style = Stroke(width = 0.75.dp.toPx()),
                )
            }
        }

        // 底层大号半透明祝福次数水印
        if (count > 0) {
            Text(
                text = count.toString(),
                color = contentColor.copy(alpha = 0.065f),
                fontSize = posterWatermarkFontSize(count),
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 16.dp),
            )
        }

        // 居中圣物主体（3D 器物已由实时 GLES 帧直接呈现，避免重影叠加）
        if (!has3DCapture && renderer != null) {
            CompositionLocalProvider(
                LocalBlessingStaticPreview provides true,
                LocalBlessingUseGlBackdrop provides (backdropImage != null),
            ) {
                BlessingArtworkCanvas(
                    renderer = renderer,
                    interactionTrigger = 0,
                    interactive = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 84.dp),
                )
            }
        }

        // 顶部极轻雅致殿堂名签
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor.copy(alpha = 0.72f),
            letterSpacing = 2.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 30.dp),
        )

        // 底部心愿签文 + 印章式计数
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (displayWish.isNotBlank()) {
                GlassSurface(
                    style = GlassStyle.Regular,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = displayWish,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = contentColor,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                GlassSurface(
                    style = GlassStyle.Dense,
                    color = containerColor,
                    shape = ThemeCorners(50),
                ) {
                    Text(
                        text = stringResource(R.string.blessing_total_count, count),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

private fun posterWatermarkFontSize(count: Int) = when {
    count >= 10_000 -> 80.sp
    count >= 1_000 -> 104.sp
    count >= 100 -> 132.sp
    else -> 160.sp
}

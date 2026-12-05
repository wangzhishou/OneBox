/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.scanqrcode.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.extendedcolors.util.roundToTwoDigits
import com.t8rin.imagetoolbox.core.domain.utils.ListUtils.toggle
import com.t8rin.imagetoolbox.core.domain.utils.safeCast
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.TopLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePadding
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoSizeLarge
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRoundedCorner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShuffle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableRows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewColumn
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.controls.selection.ImageSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButtonGroup
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSliderItem
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.other.QrCodeParams
import com.wanbaohe.core.ui.widget.other.QrCodeParams.BallShape
import com.wanbaohe.core.ui.widget.other.QrCodeParams.ErrorCorrectionLevel
import com.wanbaohe.core.ui.widget.other.QrCodeParams.FrameShape
import com.wanbaohe.core.ui.widget.other.QrCodeParams.FrameShape.Corners.CornerSide
import com.wanbaohe.core.ui.widget.other.QrCodeParams.MaskPattern
import com.wanbaohe.core.ui.widget.other.QrCodeParams.PixelShape
import com.wanbaohe.core.ui.widget.other.defaultQrColors
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlin.math.roundToInt

@Composable
internal fun QrColorsSection(
    value: QrCodeParams,
    onValueChange: (QrCodeParams) -> Unit,
) {
    val (bg, fg) = defaultQrColors()

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        ColorRowSelector(
            value = value.foregroundColor ?: fg,
            onValueChange = {
                onValueChange(value.copy(foregroundColor = it))
            },
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.dark_color),
        )
        ColorRowSelector(
            value = value.backgroundColor ?: bg,
            onValueChange = {
                onValueChange(value.copy(backgroundColor = it))
            },
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.light_color),
        )
    }
}

@Composable
internal fun QrShapeSection(
    value: QrCodeParams,
    onValueChange: (QrCodeParams) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EnhancedButtonGroup(
            modifier = Modifier
                .fillMaxWidth()
                .glassBackground(
                    style = OneBoxDesignSystem.rowGlassStyle,
                    shape = ShapeDefaults.default,
                    borderWidth = 0.dp,
                ),
            entries = PixelShape.entries,
            value = value.pixelShape,
            itemContent = { it.Content() },
            onValueChange = {
                onValueChange(value.copy(pixelShape = it))
            },
            title = stringResource(R.string.pixel_shape),
            inactiveButtonColor = MaterialTheme.colorScheme.surfaceContainerLow,
            activeButtonColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )

        val frameShape = value.frameShape
        val frameShapes by remember(frameShape) {
            derivedStateOf {
                FrameShape.entries.map {
                    if (it is FrameShape.Corners && frameShape is FrameShape.Corners) {
                        it.copy(sides = frameShape.sides)
                    } else it
                }
            }
        }
        EnhancedButtonGroup(
            modifier = Modifier
                .fillMaxWidth()
                .glassBackground(
                    style = OneBoxDesignSystem.rowGlassStyle,
                    shape = ShapeDefaults.default,
                    borderWidth = 0.dp,
                ),
            entries = frameShapes,
            value = value.frameShape,
            itemContent = { it.Content() },
            onValueChange = {
                onValueChange(
                    value.copy(
                        frameShape = if (it is FrameShape.Corners && it.percent <= 0f) {
                            it.copy(sides = CornerSide.entries)
                        } else it
                    )
                )
            },
            title = stringResource(R.string.frame_shape),
            inactiveButtonColor = MaterialTheme.colorScheme.surfaceContainerLow,
            activeButtonColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )

        AnimatedVisibility(
            visible = frameShape is FrameShape.Corners && frameShape.percent > 0f,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val shape = frameShape.safeCast<FrameShape.Corners>()
            EnhancedButtonGroup(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassBackground(
                        style = OneBoxDesignSystem.rowGlassStyle,
                        shape = ShapeDefaults.default,
                        borderWidth = 0.dp,
                    ),
                entries = CornerSide.entries,
                values = shape?.sides ?: emptyList(),
                itemContent = { it.Content() },
                onValueChange = {
                    shape?.apply {
                        val newCorners = shape.sides.toggle(it)
                        if (newCorners.isNotEmpty()) {
                            onValueChange(
                                value.copy(frameShape = shape.copy(sides = newCorners))
                            )
                        }
                    }
                },
                title = stringResource(R.string.corners),
                inactiveButtonColor = MaterialTheme.colorScheme.surfaceContainerLow,
                activeButtonColor = MaterialTheme.colorScheme.tertiaryContainer,
            )
        }

        EnhancedButtonGroup(
            modifier = Modifier
                .fillMaxWidth()
                .glassBackground(
                    style = OneBoxDesignSystem.rowGlassStyle,
                    shape = ShapeDefaults.default,
                    borderWidth = 0.dp,
                ),
            entries = BallShape.entries,
            value = value.ballShape,
            itemContent = { it.Content() },
            onValueChange = {
                onValueChange(value.copy(ballShape = it))
            },
            title = stringResource(R.string.ball_shape),
            inactiveButtonColor = MaterialTheme.colorScheme.surfaceContainerLow,
            activeButtonColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
internal fun QrAdvancedSection(
    value: QrCodeParams,
    onValueChange: (QrCodeParams) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EnhancedButtonGroup(
            modifier = Modifier
                .fillMaxWidth()
                .glassBackground(
                    style = OneBoxDesignSystem.rowGlassStyle,
                    shape = ShapeDefaults.default,
                    borderWidth = 0.dp,
                ),
            entries = ErrorCorrectionLevel.entries,
            value = value.errorCorrectionLevel,
            itemContent = {
                Text(
                    text = when (it) {
                        ErrorCorrectionLevel.Auto -> stringResource(R.string.auto)
                        else -> it.name
                    }
                )
            },
            onValueChange = {
                onValueChange(value.copy(errorCorrectionLevel = it))
            },
            title = stringResource(R.string.error_correction_level),
            inactiveButtonColor = MaterialTheme.colorScheme.surfaceContainerLow,
            activeButtonColor = MaterialTheme.colorScheme.secondaryContainer,
        )
        EnhancedButtonGroup(
            modifier = Modifier
                .fillMaxWidth()
                .glassBackground(
                    style = OneBoxDesignSystem.rowGlassStyle,
                    shape = ShapeDefaults.default,
                    borderWidth = 0.dp,
                ),
            entries = MaskPattern.entries,
            value = value.maskPattern,
            itemContent = {
                Text(
                    text = when (it) {
                        MaskPattern.Auto -> stringResource(R.string.auto)
                        else -> it.name.removePrefix("P_")
                    }
                )
            },
            onValueChange = {
                onValueChange(value.copy(maskPattern = it))
            },
            title = stringResource(R.string.mask_pattern),
            inactiveButtonColor = MaterialTheme.colorScheme.surfaceContainerLow,
            activeButtonColor = MaterialTheme.colorScheme.secondaryContainer,
        )
    }
}

@Composable
internal fun QrLogoSection(
    value: QrCodeParams,
    onValueChange: (QrCodeParams) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val logoParamsSize = 4
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ImageSelector(
                value = value.logo,
                title = stringResource(R.string.logo),
                subtitle = stringResource(R.string.qr_logo_image),
                onValueChange = {
                    onValueChange(value.copy(logo = it))
                },
                modifier = Modifier.weight(1f),
                shape = if (value.logo == null) {
                    ShapeDefaults.default
                } else {
                    ShapeDefaults.topStart
                },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            )

            BoxAnimatedVisibility(visible = value.logo != null) {
                val interactionSource = remember { MutableInteractionSource() }
                GlassSurface(
                    onClick = {
                        onValueChange(value.copy(logo = null))
                    },
                    style = GlassStyle.Thin,
                    shape = shapeByInteraction(
                        shape = ShapeDefaults.topEnd,
                        pressedShape = ShapeDefaults.pressed,
                        interactionSource = interactionSource,
                    ),
                    color = MaterialTheme.colorScheme.errorContainer,
                    borderWidth = 0.dp,
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        BoxAnimatedVisibility(
            visible = value.logo != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EnhancedSliderItem(
                    value = value.logoPadding,
                    title = stringResource(R.string.logo_padding),
                    valueRange = 0f..1f,
                    internalStateTransformation = { it.roundToTwoDigits() },
                    onValueChange = {
                        onValueChange(value.copy(logoPadding = it.roundToTwoDigits()))
                    },
                    containerColor = Color.Unspecified,
                    icon = CoreIcons.Outlined.LinePadding,
                    shape = ShapeDefaults.byIndex(index = 1, size = logoParamsSize),
                )
                EnhancedSliderItem(
                    value = value.logoSize,
                    title = stringResource(R.string.logo_size),
                    valueRange = 0f..1f,
                    internalStateTransformation = { it.roundToTwoDigits() },
                    onValueChange = {
                        onValueChange(value.copy(logoSize = it.roundToTwoDigits()))
                    },
                    icon = CoreIcons.Outlined.LinePhotoSizeLarge,
                    containerColor = Color.Unspecified,
                    shape = ShapeDefaults.byIndex(index = 2, size = logoParamsSize),
                )
                EnhancedSliderItem(
                    value = value.logoCorners,
                    title = stringResource(R.string.logo_corners),
                    valueRange = 0f..1f,
                    internalStateTransformation = { it.roundToTwoDigits() },
                    onValueChange = {
                        onValueChange(value.copy(logoCorners = it.roundToTwoDigits()))
                    },
                    icon = CoreIcons.Outlined.LineRoundedCorner,
                    containerColor = Color.Unspecified,
                    shape = ShapeDefaults.byIndex(index = 3, size = logoParamsSize),
                )
            }
        }
    }
}

@Composable
private fun CornerSide.Content() {
    Icon(
        imageVector = CoreIcons.Outlined.TopLeft,
        contentDescription = null,
        modifier = Modifier
            .size(24.dp)
            .rotate(90f * ordinal),
    )
}

@Composable
private fun PixelShape.Content() {
    when (this) {
        is PixelShape.Predefined -> {
            when (this) {
                PixelShape.Square -> Spacer(
                    modifier = Modifier
                        .size(18.dp)
                        .background(
                            color = LocalContentColor.current,
                            shape = RectangleShape,
                        )
                )

                PixelShape.RoundSquare -> Icon(
                    imageVector = CoreIcons.Outlined.LineRoundedCorner,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )

                PixelShape.Circle -> Icon(
                    imageVector = CoreIcons.Outlined.LineCircle,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )

                PixelShape.Vertical -> Icon(
                    imageVector = CoreIcons.Outlined.LineViewColumn,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )

                PixelShape.Horizontal -> Icon(
                    imageVector = CoreIcons.Outlined.LineTableRows,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        is PixelShape.Random -> {
            Icon(
                imageVector = CoreIcons.Outlined.LineShuffle,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        }

        is PixelShape.Shaped -> {
            Spacer(
                modifier = Modifier
                    .size(20.dp)
                    .background(
                        color = LocalContentColor.current,
                        shape = shape,
                    )
            )
        }
    }
}

@Composable
private fun FrameShape.Content() {
    when (this) {
        is FrameShape.Corners -> {
            val percent = (percent * 100).roundToInt()
            Spacer(
                modifier = Modifier
                    .size(20.dp)
                    .border(
                        width = 2.dp,
                        color = LocalContentColor.current,
                        shape = if (isCut) {
                            CutCornerShape(
                                topStartPercent = if (topLeft) percent else 0,
                                topEndPercent = if (topRight) percent else 0,
                                bottomStartPercent = if (bottomLeft) percent else 0,
                                bottomEndPercent = if (bottomRight) percent else 0,
                            )
                        } else {
                            ThemeCorners(
                                topStartPercent = if (topLeft) percent else 0,
                                topEndPercent = if (topRight) percent else 0,
                                bottomStartPercent = if (bottomLeft) percent else 0,
                                bottomEndPercent = if (bottomRight) percent else 0,
                            )
                        },
                    )
            )
        }
    }
}

@Composable
private fun BallShape.Content() {
    when (this) {
        is BallShape.Predefined -> {
            when (this) {
                BallShape.Square -> Spacer(
                    modifier = Modifier
                        .size(18.dp)
                        .background(
                            color = LocalContentColor.current,
                            shape = RectangleShape,
                        )
                )

                BallShape.Circle -> Icon(
                    imageVector = CoreIcons.Outlined.LineCircle,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        is BallShape.Shaped -> {
            Spacer(
                modifier = Modifier
                    .size(20.dp)
                    .background(
                        color = LocalContentColor.current,
                        shape = shape,
                    )
            )
        }
    }
}

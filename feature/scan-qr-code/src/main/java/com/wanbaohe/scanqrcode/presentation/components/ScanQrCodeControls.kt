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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.extendedcolors.util.roundToTwoDigits
import com.t8rin.imagetoolbox.core.domain.model.QrType
import com.t8rin.imagetoolbox.core.domain.model.copy
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.MiniEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRoundedCorner
import com.wanbaohe.core.ui.theme.mixedContainer
import com.wanbaohe.core.ui.theme.onMixedContainer
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.controls.selection.FontSelector
import com.wanbaohe.core.ui.widget.controls.selection.ImageSelector
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSliderItem
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.other.BarcodeType
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.other.LinkPreviewList
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanQrCodeComponent
import kotlin.math.roundToInt

/**
 * 底部「内容」面板：纯文本编辑、结构化条码编辑器入口与解析信息展示。
 */
@Composable
internal fun QrContentPanel(
    component: ScanQrCodeComponent,
    onOpenEditSheet: () -> Unit,
) {
    val params by rememberUpdatedState(component.params)
    val noContent = params.content.raw.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassOutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = params.content.raw,
            onValueChange = {
                component.updateParams(
                    params.copy(
                        content = params.content.copy(it.take(2500))
                    )
                )
            },
            singleLine = false,
            maxLines = 4,
            supportingText = if (!noContent) {
                {
                    AnimatedContent(
                        targetState = params.content,
                        contentKey = { it::class.simpleName },
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "qrContentTypeBadge",
                    ) { content ->
                        Text(
                            text = stringResource(content.name),
                            color = MaterialTheme.colorScheme.onMixedContainer,
                            modifier = Modifier
                                .glassBackground(
                                    style = GlassStyle.Thin,
                                    color = MaterialTheme.colorScheme.mixedContainer,
                                    shape = ShapeDefaults.small,
                                    borderWidth = 0.dp,
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            } else null,
            label = {
                Text(stringResource(id = R.string.code_content))
            },
            keyboardOptions = KeyboardOptions(),
        )

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenEditSheet,
            style = OneBoxDesignSystem.rowGlassStyle,
            shape = ShapeDefaults.default,
            color = MaterialTheme.colorScheme.secondaryContainer,
            borderWidth = 0.dp,
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = CoreIcons.Rounded.MiniEdit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (params.content is QrType.Complex) R.string.edit_barcode else R.string.create_barcode
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        if (!noContent) {
            LinkPreviewList(
                text = params.content.raw,
                externalLinks = remember(params.content) {
                    (params.content as? QrType.Url)?.let { listOf(it.url) }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            QrTypeInfoItem(
                qrType = params.content,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * 底部「样式」面板：按码制/颜色、点阵形状、纠错与掩码分栏呈现。
 */
@Composable
internal fun QrStylePanel(
    component: ScanQrCodeComponent,
) {
    val params by rememberUpdatedState(component.params)
    val isQrType = params.type == BarcodeType.QR_CODE

    val colorLabel = stringResource(R.string.color)
    val shapeLabel = stringResource(R.string.shape)
    val optionsLabel = stringResource(R.string.options)
    val tabs = remember(isQrType, colorLabel, shapeLabel, optionsLabel) {
        if (isQrType) {
            listOf(
                EditorPanelTab(id = "basic", label = colorLabel),
                EditorPanelTab(id = "shape", label = shapeLabel),
                EditorPanelTab(id = "advanced", label = optionsLabel),
            )
        } else {
            listOf(
                EditorPanelTab(id = "basic", label = colorLabel),
            )
        }
    }

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
    ) { page ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (page) {
                0 -> {
                    DataSelector(
                        value = params.type,
                        onValueChange = {
                            component.updateParams(params.copy(type = it))
                        },
                        spanCount = 2,
                        entries = BarcodeType.entries,
                        title = stringResource(R.string.barcode_type),
                        titleIcon = CoreIcons.Outlined.LineQrCode,
                        itemContentText = {
                            remember(it) { it.name.replace("_", " ") }
                        },
                        containerColor = Color.Unspecified,
                    )
                    BoxAnimatedVisibility(
                        visible = !params.type.isSquare || params.type == BarcodeType.DATA_MATRIX,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        EnhancedSliderItem(
                            value = params.heightRatio,
                            title = stringResource(R.string.height_ratio),
                            valueRange = 1f..4f,
                            onValueChange = {},
                            onValueChangeFinished = {
                                component.updateParams(params.copy(heightRatio = it))
                            },
                            internalStateTransformation = { it.roundToTwoDigits() },
                        )
                    }
                    QrColorsSection(
                        value = params.qrParams,
                        onValueChange = {
                            component.updateParams(params.copy(qrParams = it))
                        },
                    )
                }

                1 -> {
                    QrShapeSection(
                        value = params.qrParams,
                        onValueChange = {
                            component.updateParams(params.copy(qrParams = it))
                        },
                    )
                }

                else -> {
                    QrAdvancedSection(
                        value = params.qrParams,
                        onValueChange = {
                            component.updateParams(params.copy(qrParams = it))
                        },
                    )
                }
            }
        }
    }
}

/**
 * 底部「装饰」面板：中心 Logo、顶部头图、底部说明文字与字体、整体圆角。
 */
@Composable
internal fun QrDecorPanel(
    component: ScanQrCodeComponent,
) {
    val params by rememberUpdatedState(component.params)
    val isQrType = params.type == BarcodeType.QR_CODE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isQrType) {
            QrLogoSection(
                value = params.qrParams,
                onValueChange = {
                    component.updateParams(params.copy(qrParams = it))
                },
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ImageSelector(
                value = params.imageUri,
                subtitle = stringResource(id = R.string.qr_code_top_image),
                onValueChange = {
                    component.updateParams(params.copy(imageUri = it))
                },
                modifier = Modifier.weight(1f),
                shape = ShapeDefaults.extraLarge,
            )
            BoxAnimatedVisibility(visible = params.imageUri != null) {
                GlassSurface(
                    onClick = {
                        component.updateParams(params.copy(imageUri = null))
                    },
                    style = GlassStyle.Thin,
                    shape = ShapeDefaults.default,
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

        GlassOutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = params.description,
            onValueChange = {
                component.updateParams(params.copy(description = it))
            },
            singleLine = false,
            maxLines = 3,
            label = {
                Text(stringResource(id = R.string.qr_description))
            },
        )

        BoxAnimatedVisibility(
            visible = params.description.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FontSelector(
                value = params.descriptionFont,
                onValueChange = {
                    component.updateParams(params.copy(descriptionFont = it))
                },
                containerColor = Color.Unspecified,
                shape = ShapeDefaults.default,
            )
        }

        EnhancedSliderItem(
            value = params.cornersSize,
            title = stringResource(R.string.corners),
            valueRange = 0f..36f,
            onValueChange = {
                component.updateParams(params.copy(cornersSize = it.toInt()))
            },
            internalStateTransformation = { it.roundToInt() },
            icon = CoreIcons.Outlined.LineRoundedCorner,
            steps = 22,
        )
    }
}

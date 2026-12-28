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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as AppR
import com.smarttoolfactory.extendedcolors.util.roundToTwoDigits
import com.t8rin.imagetoolbox.core.domain.model.QrType
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBrush
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCenterFocusStrong
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContacts
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRoundedCorner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWifi
import com.wanbaohe.core.ui.widget.controls.selection.FontSelector
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSliderItem
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.other.BarcodeType
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.other.LinkPreviewList
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanQrCodeComponent
import kotlin.math.roundToInt

/**
 * 底部「内容」面板：纯文本编辑、结构化条码编辑器入口与解析信息展示。
 */
@Composable
internal fun QrContentPanel(
    component: ScanQrCodeComponent,
    onOpenEditSheet: (QrType.Complex?) -> Unit,
    onPaste: () -> Unit,
    requestFocus: Boolean,
    onFocused: () -> Unit,
) {
    val params = component.params
    val focus = remember { FocusRequester() }
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            focus.requestFocus()
            onFocused()
        }
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        QrTextField(
            value = params.content.raw,
            hint = stringResource(AppR.string.qr_studio_hint),
            onChange = { component.updateParams(component.params.copy(content = QrType.Plain(it))) },
            modifier = Modifier.focusRequester(focus),
            onPaste = onPaste,
        )
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                columnGap(4.dp)
            },
        ) {
            if (params.content is QrType.Complex) {
                QrAction(CoreIcons.Outlined.LineBrush, stringResource(AppR.string.qr_studio_edit),
                    onClick = { onOpenEditSheet(null) })
            } else {
                QrAction(CoreIcons.Outlined.LineWifi, stringResource(R.string.qr_type_wifi),
                    onClick = { onOpenEditSheet(QrType.Wifi()) })
                QrAction(CoreIcons.Outlined.LineContacts, stringResource(AppR.string.qr_studio_contact),
                    onClick = { onOpenEditSheet(QrType.Contact()) })
                QrAction(CoreIcons.Outlined.LineGridOn, stringResource(AppR.string.qr_studio_more),
                    onClick = { onOpenEditSheet(null) })
            }
        }
        if (params.content.raw.isNotEmpty()) {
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
    val params = component.params
    val isQrType = params.type == BarcodeType.QR_CODE

    val colorLabel = stringResource(R.string.color)
    val shapeLabel = stringResource(R.string.shape)
    val optionsLabel = stringResource(R.string.params)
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
                    QrFormatSelector(params.type) {
                        component.updateParams(params.copy(type = it))
                    }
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
    val params = component.params
    val isQrType = params.type == BarcodeType.QR_CODE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QrOptionPair(
            first = if (isQrType) { modifier ->
                QrImageSlot(
                    modifier, stringResource(AppR.string.qr_studio_logo),
                    CoreIcons.Outlined.LineCenterFocusStrong, params.qrParams.logo,
                ) { component.updateParams(params.copy(qrParams = params.qrParams.copy(logo = it))) }
            } else null,
        ) { modifier ->
            QrImageSlot(
                modifier, stringResource(AppR.string.qr_studio_header),
                CoreIcons.Outlined.LineImage, params.imageUri,
            ) { component.updateParams(params.copy(imageUri = it)) }
        }
        BoxAnimatedVisibility(
            visible = isQrType && params.qrParams.logo != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            QrLogoSection(params.qrParams) { component.updateParams(params.copy(qrParams = it)) }
        }
        QrTextField(
            value = params.description,
            hint = stringResource(AppR.string.qr_studio_caption),
            onChange = { component.updateParams(component.params.copy(description = it)) },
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
                component.updateParams(params.copy(cornersSize = it.roundToInt()))
            },
            internalStateTransformation = { it.roundToInt() },
            icon = CoreIcons.Outlined.LineRoundedCorner,
            steps = 35,
        )
    }
}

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
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import coil3.request.ImageRequest
import coil3.size.Precision
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.core.ui.theme.ProvideTypography
import com.wanbaohe.core.ui.utils.capturable.CaptureController
import com.wanbaohe.core.ui.utils.capturable.capturable
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.rememberPrevious
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.other.QrCode
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
internal fun QrCodePreview(
    captureController: CaptureController,
    params: QrPreviewParams,
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val hasContent = params.content.raw.isNotEmpty()
        val hasTopImage = params.imageUri != null && hasContent
        val hasDescription = params.description.isNotEmpty() && hasContent
        val needsGlassContainer = hasTopImage || hasDescription

        // 根据预览舞台的可用宽高动态计算码体尺寸，保证底部面板展开/收起时均完整显示
        val horizontalOverhead = if (needsGlassContainer) 48.dp else 16.dp
        val verticalOverhead = buildVerticalOverhead(
            hasTopImage = hasTopImage,
            hasDescription = hasDescription,
            needsGlassContainer = needsGlassContainer,
        )
        val availWidth = (maxWidth - horizontalOverhead).coerceAtLeast(120.dp)
        val availHeight = (maxHeight - verticalOverhead).coerceAtLeast(120.dp)
        val targetSize = min(min(availWidth, availHeight), 340.dp)

        AnimatedContent(
            targetState = !hasContent,
            label = "qrPreviewEmptyState",
            contentAlignment = Alignment.Center,
        ) { isEmpty ->
            if (isEmpty) {
                ImageNotPickedWidget(
                    onPickImage = onStartScan,
                    modifier = Modifier.widthIn(max = 320.dp),
                    text = stringResource(R.string.generated_barcode_will_be_here),
                )
            } else {
                Box(
                    modifier = Modifier.capturable(captureController),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val previous = rememberPrevious(params)

                    val qrAndDescription: @Composable () -> Unit = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            QrCode(
                                content = params.content.raw,
                                modifier = Modifier
                                    .padding(
                                        top = if (hasTopImage) 36.dp else 0.dp,
                                        bottom = if (hasDescription) 12.dp else 0.dp,
                                    )
                                    .width(targetSize),
                                heightRatio = params.heightRatio,
                                type = params.type,
                                qrParams = params.qrParams,
                                cornerRadius = animateIntAsState(
                                    targetValue = params.cornersSize,
                                    label = "qrCornerRadius",
                                ).value.dp,
                                onSuccess = {
                                    AppToastHost.dismissToasts()
                                },
                                onFailure = {
                                    AppToastHost.dismissToasts()
                                    if (previous != params) AppToastHost.showFailureToast(it)
                                },
                            )

                            BoxAnimatedVisibility(visible = hasDescription) {
                                ProvideTypography(params.descriptionFont) {
                                    Text(
                                        text = params.description,
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(targetSize),
                                    )
                                }
                            }
                        }
                    }

                    if (needsGlassContainer) {
                        GlassSurface(
                            modifier = Modifier.padding(top = if (hasTopImage) 32.dp else 0.dp),
                            style = OneBoxDesignSystem.sectionGlassStyle,
                            shape = OneBoxDesignSystem.sectionCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            borderWidth = 0.dp,
                        ) {
                            Box(modifier = Modifier.padding(16.dp)) {
                                qrAndDescription()
                            }
                        }
                    } else {
                        qrAndDescription()
                    }

                    if (hasTopImage) {
                        val context = LocalContext.current
                        Picture(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .size(64.dp),
                            model = remember(params.imageUri) {
                                ImageRequest.Builder(context)
                                    .data(params.imageUri)
                                    .size(1000, 1000)
                                    .precision(Precision.INEXACT)
                                    .build()
                            },
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.High,
                            contentDescription = null,
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                }
            }
        }
    }
}

private fun buildVerticalOverhead(
    hasTopImage: Boolean,
    hasDescription: Boolean,
    needsGlassContainer: Boolean,
) = (if (needsGlassContainer) 32.dp else 0.dp) +
    (if (hasTopImage) 72.dp else 0.dp) +
    (if (hasDescription) 48.dp else 0.dp) +
    24.dp

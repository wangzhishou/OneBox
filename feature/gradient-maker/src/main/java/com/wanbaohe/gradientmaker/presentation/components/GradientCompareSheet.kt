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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.gradientmaker.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareSheet
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.meshGradient
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent

@Composable
internal fun GradientCompareSheet(
    visible: Boolean,
    component: GradientMakerComponent,
    onDismiss: () -> Unit,
) {
    if (!component.hasOverlayImage) return

    CompareSheet(
        beforeContent = {
            Picture(
                model = component.selectedUri,
                modifier = Modifier.aspectRatio(component.imageAspectRatio.coerceIn(0.15f, 6f)),
            )
        },
        afterContent = {
            val ratio = component.imageAspectRatio.coerceIn(0.15f, 6f)
            Box(
                modifier = Modifier
                    .aspectRatio(ratio)
                    .clip(MaterialTheme.shapes.medium)
            ) {
                Picture(
                    model = component.selectedUri,
                    modifier = Modifier.fillMaxSize(),
                    size = 1500,
                )
                if (component.isMeshMode) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .meshGradient(
                                points = component.meshGradientState.points,
                                resolutionX = component.meshGradientState.resolutionX,
                                resolutionY = component.meshGradientState.resolutionY,
                                alpha = component.gradientAlpha,
                            )
                    )
                } else {
                    val compareState = rememberGradientState()
                    LaunchedEffect(
                        component.gradientType,
                        component.angle,
                        component.centerFriction,
                        component.radiusFriction,
                        component.tileMode,
                        component.colorStops.toList(),
                    ) {
                        compareState.gradientType = component.gradientType
                        compareState.linearGradientAngle = component.angle
                        compareState.centerFriction = component.centerFriction
                        compareState.radiusFriction = component.radiusFriction
                        compareState.tileMode = component.tileMode
                        compareState.colorStops.apply {
                            clear()
                            addAll(component.colorStops)
                        }
                    }
                    val fallback = SolidColor(MaterialTheme.colorScheme.surfaceContainerLow)
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawRect(
                                    brush = compareState.brush ?: fallback,
                                    alpha = component.gradientAlpha,
                                )
                            }
                            .onGloballyPositioned {
                                compareState.size = Size(
                                    it.size.width.toFloat(),
                                    it.size.height.toFloat(),
                                )
                            }
                    )
                }
            }
        },
        visible = visible,
        onDismiss = onDismiss,
    )
}

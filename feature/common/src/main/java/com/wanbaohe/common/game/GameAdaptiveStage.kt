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
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.common.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.wanbaohe.core.ui.widget.enhanced.BasicEnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.floatingPanelTint
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun GameAdaptiveStage(
    header: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 12.dp,
    boardHorizontalPadding: Dp = 6.dp,
    showHeader: Boolean = true,
    companionContent: (@Composable BoxScope.() -> Unit)? = null,
    board: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val isWideLandscape = maxWidth >= 560.dp && maxWidth > maxHeight
        if (isWideLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    board()
                }
                Column(
                    modifier = Modifier
                        .widthIn(min = 300.dp, max = 368.dp)
                        .fillMaxWidth(0.36f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showHeader) {
                        header()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        companionContent?.invoke(this)
                    }
                    controls()
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showHeader) {
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
                        header()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = boardHorizontalPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    board()
                }
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
                    controls()
                }
            }
        }
    }
}

@Composable
fun GameGlassOverlayCard(
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onDismissBackdrop: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardShape = ThemeCorners(OneBoxDesignSystem.largeRadius)
    val useGlass = isOverlayGlassAvailable()

    BasicEnhancedAlertDialog(
        visible = visible,
        onDismissRequest = onDismissBackdrop,
        properties = DialogProperties(
            dismissOnBackPress = onDismissBackdrop != null,
            dismissOnClickOutside = onDismissBackdrop != null,
        ),
    ) {
        Box(
            modifier = modifier
                .widthIn(min = 280.dp, max = 360.dp)
                .fillMaxWidth()
                .clip(cardShape)
                .then(
                    if (useGlass) {
                        Modifier.floatingPanelTint(cardShape, containerColor)
                    } else {
                        Modifier.background(containerColor, cardShape)
                    }
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

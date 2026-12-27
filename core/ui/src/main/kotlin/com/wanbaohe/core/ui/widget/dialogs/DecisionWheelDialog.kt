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

package com.wanbaohe.core.ui.widget.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.widget.enhanced.BasicEnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.other.DecisionWheel
import com.wanbaohe.core.ui.widget.other.DecisionWheelItem
import com.wanbaohe.core.ui.widget.system.OneBoxButtonIcon
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton

/**
 * 决策转盘弹窗。
 */
@Composable
fun DecisionWheelDialog(
    visible: Boolean,
    items: List<String>,
    title: String = "",
    onDismissRequest: () -> Unit,
    onItemSelected: (String) -> Unit,
    spinDurationMillis: Int = 4000
) {
    if (items.size < 2) return

    var showResult by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<DecisionWheelItem?>(null) }
    var isSpinning by remember { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val baseColor = colorScheme.primary
    val wheelItems = remember(items, baseColor, isDark) {
        val colors = ColorGenerator.generateHarmoniousWheelColors(baseColor, items.size, isDark)
        items.mapIndexed { index, label ->
            DecisionWheelItem(
                label = label,
                color = colors.getOrNull(index) ?: baseColor
            )
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            showResult = false
            selectedItem = null
            isSpinning = false
        }
    }

    BasicEnhancedAlertDialog(
        visible = visible,
        onDismissRequest = {
            if (!isSpinning) {
                onDismissRequest()
            }
        },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = !isSpinning,
            dismissOnClickOutside = !isSpinning
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            AnimatedVisibility(
                visible = !showResult,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                DecisionWheel(
                    items = wheelItems,
                    onItemSelected = { item ->
                        selectedItem = item
                        showResult = true
                        onItemSelected(item.label)
                    },
                    onSpinningStateChanged = { spinning ->
                        isSpinning = spinning
                    },
                    spinDurationMillis = spinDurationMillis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            AnimatedVisibility(
                visible = showResult && selectedItem != null,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                selectedItem?.let { item ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.result_is),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurfaceVariant
                        )

                        GlassSurface(
                            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                            style = GlassStyle.Medium,
                            color = colorScheme.primaryContainer,
                            borderWidth = 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(item.color)
                                )
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onPrimaryContainer,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (showResult) {
                    OneBoxPillButton(
                        text = stringResource(R.string.spin_again),
                        onClick = {
                            showResult = false
                            selectedItem = null
                        },
                        containerColor = colorScheme.secondaryContainer,
                        contentColor = colorScheme.onSecondaryContainer,
                        leadingIcon = {
                            OneBoxButtonIcon(
                                imageVector = Icons.Outlined.Refresh,
                            )
                        }
                    )
                }

                OneSecondaryButton(
                    text = stringResource(R.string.close),
                    leadingIcon = Icons.Outlined.LineClose,
                    onClick = onDismissRequest,
                    enabled = !isSpinning
                )
            }
        }
    }
}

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

package com.wanbaohe.ai.duel

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRepeat
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
internal fun DuelStartBar(rounds: Int, retry: Boolean, onRounds: () -> Unit, onStart: () -> Unit) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(16.dp, 16.dp, 0.dp, 0.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier.align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .wrapContentWidth()
                .widthIn(max = AppTheme.dimens.contentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
        ) {
            val compact = maxWidth < 336.dp * LocalDensity.current.fontScale
            val roundsLabel = stringResource(R.string.ai_duel_rounds)
            FlexBox(Modifier.fillMaxWidth(), config = {
                wrap(FlexWrap.Wrap)
                columnGap(4.dp)
                alignItems(FlexAlignItems.Center)
                justifyContent(FlexJustifyContent.SpaceBetween)
            }) {
                GlassTextButton(onClick = onRounds) {
                    Icon(Icons.Outlined.LineRepeat, if (compact) roundsLabel else null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    if (!compact) {
                        Text(roundsLabel)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(rounds.toString(), style = MaterialTheme.typography.titleMediumEmphasized)
                    Icon(Icons.Outlined.LineExpandMore, null, Modifier.size(OneBoxDesignSystem.chevronSize))
                }
                GlassButton(
                    onClick = onStart,
                    modifier = Modifier.heightIn(min = 52.dp),
                    contentPadding = PaddingValues(horizontal = if (compact) 16.dp else 24.dp, vertical = 12.dp),
                ) {
                    Icon(Icons.Outlined.LinePlay, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (retry) R.string.ai_duel_retry else R.string.ai_duel_start))
                }
            }
        }
    }
}

private val roundOptions = listOf(1, 3, 5, 10)

@Composable
internal fun DuelRoundsSheet(visible: Boolean, rounds: Int, onChange: (Int) -> Unit, onDismiss: () -> Unit) {
    EnhancedModalBottomSheet(
        visible = visible, title = stringResource(R.string.ai_duel_rounds),
        onDismiss = { onDismiss() },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The single-choice overload highlights the first preset for a custom value.
            GlassSegmentedButtonRow(
                options = roundOptions,
                selectedOptions = setOf(rounds),
                onOptionSelected = { value, _ -> onChange(value) },
                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                label = { Text(it.toString(), Modifier.heightIn(min = 48.dp).wrapContentHeight()) },
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                GlassIconButton(onClick = { onChange(rounds - 1) }, enabled = rounds > 1) {
                    Icon(Icons.Outlined.LineMinus, stringResource(R.string.ai_duel_decrease_rounds))
                }
                Text(rounds.toString(), style = MaterialTheme.typography.titleLargeEmphasized)
                GlassIconButton(onClick = { onChange(rounds + 1) }, enabled = rounds < 50) {
                    Icon(Icons.Outlined.Add, stringResource(R.string.ai_duel_increase_rounds))
                }
            }
            Text(
                stringResource(R.string.ai_duel_max_rounds_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

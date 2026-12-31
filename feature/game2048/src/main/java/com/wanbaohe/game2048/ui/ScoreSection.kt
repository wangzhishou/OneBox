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

package com.wanbaohe.game2048.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.game2048.R
import java.text.NumberFormat
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun ScoreSection(
    currentScore: Int,
    bestScore: Int,
    modifier: Modifier = Modifier,
    lastMergeScore: Int = 0,
    scoreDeltaSeq: Int = 0,
    maxTile: Int = 0,
) {
    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    val popupAlpha = remember { Animatable(0f) }
    val popupTranslateY = remember { Animatable(0f) }
    var popupLabel by remember { mutableStateOf("") }

    LaunchedEffect(scoreDeltaSeq) {
        if (scoreDeltaSeq <= 0 || lastMergeScore <= 0) {
            popupAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        popupLabel = "+${formatScore(lastMergeScore)}"
        popupAlpha.snapTo(1f)
        popupTranslateY.snapTo(with(density) { 6.dp.toPx() })
        coroutineScope {
            launch {
                popupAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 640, delayMillis = 220),
                )
            }
            launch {
                popupTranslateY.animateTo(
                    targetValue = with(density) { (-28).dp.toPx() },
                    animationSpec = tween(durationMillis = 860, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = ThemeCorners(18.dp),
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.game_2048_current_score),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = formatScore(currentScore),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer,
                        maxLines = 1,
                    )
                }
            }

            if (popupLabel.isNotEmpty()) {
                Text(
                    text = popupLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-8).dp, y = (-4).dp)
                        .graphicsLayer {
                            alpha = popupAlpha.value
                            translationY = popupTranslateY.value
                        },
                )
            }
        }

        GlassCard(
            modifier = Modifier.weight(1f),
            shape = ThemeCorners(18.dp),
            style = GlassStyle.Regular,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.game_2048_best_score),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = formatScore(bestScore),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }

        if (maxTile > 0) {
            GlassSurface(
                modifier = Modifier,
                style = GlassStyle.Regular,
                shape = ThemeCorners(18.dp),
                color = colorScheme.tertiaryContainer,
                borderWidth = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = stringResource(R.string.game_2048_best_tile),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onTertiaryContainer,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = formatScore(maxTile),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                        color = colorScheme.onTertiaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun formatScore(score: Int): String {
    return NumberFormat.getIntegerInstance().format(score)
}

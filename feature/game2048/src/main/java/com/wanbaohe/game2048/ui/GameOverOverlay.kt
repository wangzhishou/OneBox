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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.common.game.GameGlassOverlayCard
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.game2048.R
import java.text.NumberFormat

@Composable
fun GameOverOverlay(
    isGameOver: Boolean,
    isWon: Boolean,
    hasShownWin: Boolean,
    onNewGame: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    score: Int = 0,
    canUndo: Boolean = false,
    onUndo: () -> Unit = {},
) {
    val showOverlay = isGameOver || (isWon && !hasShownWin)
    val colorScheme = MaterialTheme.colorScheme

    AnimatedVisibility(
        visible = showOverlay,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        GameGlassOverlayCard(
            containerColor = colorScheme.surfaceContainerHigh,
            onDismissBackdrop = if (isWon && !isGameOver) onContinue else null,
        ) {
            Text(
                text = if (isGameOver) {
                    stringResource(R.string.game_2048_game_over)
                } else {
                    stringResource(R.string.game_2048_you_win)
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (isGameOver) colorScheme.error else colorScheme.primary,
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (isGameOver) {
                    stringResource(R.string.game_2048_no_moves)
                } else {
                    stringResource(R.string.game_2048_reached_2048)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Text(
                text = NumberFormat.getIntegerInstance().format(score),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = colorScheme.onSurface,
            )

            Spacer(Modifier.height(4.dp))

            SoundEffectOnInteraction(enabled = false) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    GlassButton(
                        onClick = onNewGame,
                        color = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                        borderWidth = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineRestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.game_2048_new_game),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (isGameOver && canUndo) {
                        GlassButton(
                            onClick = onUndo,
                            color = colorScheme.secondaryContainer,
                            contentColor = colorScheme.onSecondaryContainer,
                            borderWidth = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineUndo,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.game_2048_undo),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    if (isWon && !hasShownWin) {
                        GlassButton(
                            onClick = onContinue,
                            color = colorScheme.secondaryContainer,
                            contentColor = colorScheme.onSecondaryContainer,
                            borderWidth = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.game_2048_continue),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

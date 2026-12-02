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

package com.wanbaohe.blessingwall.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.artwork.BlessingArtworkCanvas
import com.wanbaohe.blessingwall.artwork.BlessingArtworkRegistry
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 极简祈福分享签：仅展示祈福形象、用户心愿（未填时回落默认祝福语）与祝福次数，
 * 去掉系统标题、副标题、日期与工具角标，保持纯粹的情感表达。
 */
@Composable
internal fun BlessingSharePoster(
    type: BlessingType,
    count: Int,
    wish: String,
    fallbackWish: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    val renderer = remember(type) { BlessingArtworkRegistry.rendererFor(type) }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val displayWish = wish.trim().ifBlank { fallbackWish.trim() }

    Box(
        modifier = modifier
            .width(360.dp)
            .height(640.dp)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        containerColor,
                        surfaceColor,
                        containerColor,
                    )
                )
            ),
    ) {
        // 底层大号半透明祝福次数水印，与详情页保持一致的视觉语言
        if (count > 0) {
            Text(
                text = count.toString(),
                color = contentColor.copy(alpha = 0.08f),
                fontSize = posterWatermarkFontSize(count),
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 16.dp),
            )
        }

        if (renderer != null) {
            BlessingArtworkCanvas(
                renderer = renderer,
                interactionTrigger = 0,
                interactive = false,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (displayWish.isNotBlank()) {
                Surface(
                    shape = ThemeCorners(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = contentColor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = displayWish,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Surface(
                shape = ThemeCorners(50),
                color = containerColor,
                contentColor = contentColor,
            ) {
                Text(
                    text = stringResource(R.string.blessing_total_count, count),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private fun posterWatermarkFontSize(count: Int) = when {
    count >= 10_000 -> 84.sp
    count >= 1_000 -> 108.sp
    count >= 100 -> 136.sp
    else -> 168.sp
}

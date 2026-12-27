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

package com.wanbaohe.blessingwall.artwork

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.blessingwall.ui.BlessingStageProtocol

/** 首页、记录和无舞台截图的海报复用立体像的透明渲染帧，无需各自启动 GL 舞台。 */
internal class FigureArtworkRenderer(
    override val type: BlessingType,
    @DrawableRes private val image: Int,
) : BlessingArtworkRenderer {
    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val context = LocalContext.current
        val preview = remember(context, image) {
            ImageRequest.Builder(context)
                .data(image)
                .allowHardware(false)
                .build()
        }
        val isDark = colorScheme.surface.luminance() < 0.5f
        Box(
            modifier = modifier.drawBehind {
                drawSanctuaryAlcove(
                    center = Offset(size.width * 0.5f, size.height * 0.44f),
                    radius = size.minDimension * 0.44f,
                    tint = BlessingStageProtocol.auraAccentFor(type),
                    isDark = isDark,
                    rimHighlight = true,
                )
            },
            // 与光晕共用 44% 高度的中心，头饰和下摆留在环内。
            contentAlignment = BiasAlignment(0f, -0.375f),
        ) {
            AsyncImage(
                model = preview,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.68f),
            )
        }
    }
}

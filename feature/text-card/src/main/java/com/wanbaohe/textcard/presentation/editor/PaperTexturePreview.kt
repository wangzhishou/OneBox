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

package com.wanbaohe.textcard.presentation.editor

import android.content.Context
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.wanbaohe.textcard.data.render.PaperTexturePainter
import com.wanbaohe.textcard.domain.model.CardArchetype
import com.wanbaohe.textcard.domain.model.ContentInsets
import com.wanbaohe.textcard.domain.model.PaperKind
import com.wanbaohe.textcard.domain.model.TextBlock

/**
 * 纸张纹理、胶片颗粒与版式装饰的预览侧薄桥接：
 * 直接委托给 [PaperTexturePainter]，保证屏幕预览与离屏导出的像素 100% 一致。
 */
fun DrawScope.drawPaperTexture(
    kind: PaperKind,
    context: Context? = null,
) {
    drawIntoCanvas { canvas ->
        if (context != null) {
            PaperTexturePainter.draw(
                canvas = canvas.nativeCanvas,
                context = context,
                kind = kind,
                width = size.width,
                height = size.height,
            )
        } else {
            PaperTexturePainter.draw(
                canvas = canvas.nativeCanvas,
                kind = kind,
                width = size.width,
                height = size.height,
            )
        }
    }
}

fun DrawScope.drawFilmGrain(
    context: Context,
    isDark: Boolean,
) {
    drawIntoCanvas { canvas ->
        PaperTexturePainter.drawFilmGrainOverlay(
            canvas = canvas.nativeCanvas,
            context = context,
            width = size.width,
            height = size.height,
            isDark = isDark,
        )
    }
}

fun DrawScope.drawCardArchetypeOrnaments(
    archetype: CardArchetype,
    insets: ContentInsets,
    accentColor: Long,
    isDark: Boolean,
    textBlocks: List<TextBlock>,
) {
    drawIntoCanvas { canvas ->
        PaperTexturePainter.drawArchetypeOrnaments(
            canvas = canvas.nativeCanvas,
            archetype = archetype,
            width = size.width,
            height = size.height,
            insets = insets,
            accentColor = accentColor,
            isDark = isDark,
            textBlocks = textBlocks,
        )
    }
}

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

package com.wanbaohe.textcard.domain.render

import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardRenderState

data class TextCardLayout(
    val pages: List<TextCardRenderState>,
    val longImage: TextCardRenderState?,
    val longImageRequiredHeight: Int? = null,
)

interface TextCardLayoutEngine {
    suspend fun layout(document: TextCardDocument): TextCardLayout
}

sealed class TextCardLayoutException(message: String) : IllegalStateException(message) {
    class LongImageTooLarge(val requiredHeight: Int) : TextCardLayoutException(
        "Long image height $requiredHeight exceeds the supported budget"
    )
}

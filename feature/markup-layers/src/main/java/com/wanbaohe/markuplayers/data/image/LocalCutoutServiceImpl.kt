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

package com.wanbaohe.markuplayers.data.image

import android.graphics.Bitmap
import com.wanbaohe.interfaces.image.LocalCutoutService
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 将端侧 [LocalSubjectCutoutEngine] 暴露为跨模块 [LocalCutoutService] 实现。
 */
@Singleton
class LocalCutoutServiceImpl @Inject constructor(
    private val engine: LocalSubjectCutoutEngine,
) : LocalCutoutService {

    override suspend fun removeBackground(source: Bitmap): Bitmap {
        return engine.removeBackground(source = source, roi = null)
    }
}

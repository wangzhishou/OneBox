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

package com.wanbaohe.interfaces.image

import android.graphics.Bitmap

/**
 * 端侧离线主体抠图服务接口（无 UI 依赖，跨 feature 复用本地 LiteRT U²-Net + OpenCV GrabCut 引擎）。
 */
interface LocalCutoutService {

    /**
     * 对输入位图执行端侧离线抠图，返回透明底前景 ARGB_8888 位图。
     */
    suspend fun removeBackground(source: Bitmap): Bitmap
}

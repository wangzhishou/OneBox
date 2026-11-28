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

package com.wanbaohe.litert

import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.Environment

/**
 * LiteRT CompiledModel 运行时环境提供者。
 *
 * - `google` 渠道通过 Google Play services 异步初始化共享运行时（`play-services-litert`）；
 * - `foss` 与国内 6 渠道通过独立 LiteRT 运行时同步创建。
 *
 * 上层视觉推理引擎（抠图、OCR 等）统一依赖本接口，无需关心渠道差异。
 */
interface LiteRtEnvironmentProvider {
    suspend fun getEnvironment(): Environment

    fun isGpuAvailable(environment: Environment): Boolean =
        runCatching {
            environment.getAvailableAccelerators().contains(Accelerator.GPU)
        }.getOrDefault(false)
}

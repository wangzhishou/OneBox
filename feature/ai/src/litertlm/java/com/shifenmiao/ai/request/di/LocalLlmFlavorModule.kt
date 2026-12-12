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

package com.shifenmiao.ai.request.di

import com.shifenmiao.ai.request.LiteRtLmRuntime
import com.shifenmiao.ai.request.LocalLlmModelRegistry
import com.shifenmiao.ai.request.LocalLlmRuntime
import com.shifenmiao.ai.request.LocalModelDirectoryRegistry
import com.wanbaohe.ai.asr.LiteRtLocalAsrService
import com.wanbaohe.interfaces.ai.LocalAsrService
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 海外渠道(google/foss)的端侧绑定:LiteRT-LM 真实运行时 + 本地模型目录注册表。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class LocalLlmFlavorModule {

    @Binds
    @Singleton
    abstract fun bindLocalLlmRuntime(impl: LiteRtLmRuntime): LocalLlmRuntime

    @Binds
    @Singleton
    abstract fun bindLocalLlmModelRegistry(impl: LocalModelDirectoryRegistry): LocalLlmModelRegistry

    @Binds
    @Singleton
    abstract fun bindLocalAsrService(impl: LiteRtLocalAsrService): LocalAsrService
}

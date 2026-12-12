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
 */

package com.wanbaohe.ai.agent.tool.builtin.video.di

import com.shifenmiao.ai.agent.tool.AgentTool
import com.wanbaohe.ai.agent.tool.builtin.video.CompressVideoTool
import com.wanbaohe.ai.agent.tool.builtin.video.ExtractAudioTool
import com.wanbaohe.ai.agent.tool.builtin.video.InspectVideoTool
import com.wanbaohe.ai.agent.tool.builtin.video.TrimVideoTool
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

@Module
@InstallIn(SingletonComponent::class)
object VideoAgentToolModule {

    @Provides
    @IntoMap
    @StringKey("inspect_video")
    fun provideInspectVideoTool(tool: InspectVideoTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("compress_video")
    fun provideCompressVideoTool(tool: CompressVideoTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("trim_video")
    fun provideTrimVideoTool(tool: TrimVideoTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("extract_audio")
    fun provideExtractAudioTool(tool: ExtractAudioTool): AgentTool = tool
}

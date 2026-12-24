/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.ads

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shifenmiao.interfaces.ads.AdsConsentService
import com.shifenmiao.model.remote.HomeFeedAdsConfig
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * foss 渠道空实现：不携带任何广告 SDK，unitIdFor 恒为 null，列表不会插入广告槽位。
 */
@Singleton
class NoopInlineAdController @Inject constructor() : InlineAdController {

    override val isSupported: Boolean = false

    override fun unitIdFor(format: InlineAdFormat, config: HomeFeedAdsConfig): String? = null

    @Composable
    override fun Render(
        request: InlineAdRequest,
        modifier: Modifier,
        onAdReady: (() -> Unit)?,
    ) = Unit
}

@Module
@InstallIn(SingletonComponent::class)
abstract class InlineAdModule {

    @Binds
    @Singleton
    abstract fun bindInlineAdController(impl: NoopInlineAdController): InlineAdController

    @Binds
    @Singleton
    abstract fun bindAdsConsentService(impl: DefaultAdsConsentService): AdsConsentService
}

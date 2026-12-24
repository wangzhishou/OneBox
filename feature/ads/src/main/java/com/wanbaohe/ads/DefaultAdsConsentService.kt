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

import android.app.Activity
import com.shifenmiao.interfaces.ads.AdsConsentService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 国内 GroMore / foss 渠道默认实现：不走 Google UMP，不展示「广告隐私偏好」入口。 */
@Singleton
class DefaultAdsConsentService @Inject constructor() : AdsConsentService {
    private val allowedState: MutableStateFlow<Boolean> = MutableStateFlow(true)

    override val canRequestAdsFlow: StateFlow<Boolean> = allowedState.asStateFlow()

    override fun canRequestAds(): Boolean = true

    override fun isPrivacyOptionsRequired(): Boolean = false

    override suspend fun requestConsentIfNeeded(activity: Activity): Boolean = true

    override suspend fun showPrivacyOptions(activity: Activity): Boolean = false

    override fun initializeMobileAdsIfAllowed(onReady: () -> Unit): Boolean = false
}

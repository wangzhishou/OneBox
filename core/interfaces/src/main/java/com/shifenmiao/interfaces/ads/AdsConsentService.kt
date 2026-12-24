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

package com.shifenmiao.interfaces.ads

import android.app.Activity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.StateFlow

/**
 * AdMob 广告同意（GDPR / Google UMP）与 SDK 初始化统一入口。
 *
 * 放在 core:interfaces 供 feature:ads（信息流）与 feature:ad-watch（激励视频）共享同一套门控，
 * 避免两处各自初始化 MobileAds 或绕过欧盟同意。非 google 渠道绑定默认放行实现（不弹窗）。
 */
interface AdsConsentService {
    /** 当前是否允许向 AdMob 发起请求（UMP canRequestAds 的响应式镜像）。 */
    val canRequestAdsFlow: StateFlow<Boolean>

    fun canRequestAds(): Boolean

    /** 是否必须提供常驻「广告隐私偏好」入口（GDPR 地区 UMP 标记 REQUIRED 时为 true）。 */
    fun isPrivacyOptionsRequired(): Boolean

    /** 拉取 UMP 配置并在需要时展示 GDPR 表单；进程内成功完成一次后幂等复用结果。 */
    suspend fun requestConsentIfNeeded(activity: Activity): Boolean

    /** 用户点击「广告隐私偏好」时展示 UMP 隐私选项表单，完成后刷新 canRequestAdsFlow。 */
    suspend fun showPrivacyOptions(activity: Activity): Boolean

    /** 允许展示广告时懒初始化 MobileAds（多调用方共享一次初始化），并在主线程回调 onReady。 */
    fun initializeMobileAdsIfAllowed(onReady: () -> Unit): Boolean
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AdsConsentEntryPoint {
    fun adsConsentService(): AdsConsentService
}

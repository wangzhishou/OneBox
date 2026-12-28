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

plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.adwatch"

// 激励广告 SDK 按渠道隔离 (同 feature/login、core/pay 的 flavor 隔离范式):
//   - google 渠道:   src/main + src/google (真实 GmsRewardedAdController, AdMob) + play-services-ads
//   - 国内 6 渠道:   src/main + src/domestic (真实 GmRewardedAdController, GroMore 聚合, 内含穿山甲) + mediation-sdk
//   - foss 渠道:     src/main + src/nogms (同签名 NoopRewardedAdController stub), 不携带广告 SDK
androidComponents.finalizeDsl { android ->
    android.sourceSets {
        listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/domestic/java")
        }
        getByName("foss").kotlin.directories.add("src/nogms/java")
    }
}

dependencies {
    implementation(libs.androidxCore)
    implementation(libs.appCompat)

    api(projects.core.base)
    api(projects.core.model)
    api(projects.core.theme)
    api(projects.core.storage)
    api(projects.feature.common)
    implementation(projects.feature.ads)

    // MMKV (by ABI, 每日观看计数持久化)
    "arm64Api"(libs.com.tencent.mmkv)

    // AdMob 激励广告仅 google 渠道, GroMore 聚合激励广告仅国内 6 渠道, foss 不携带广告 SDK
    "googleApi"(libs.play.services.ads)
    listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
        add("${flavor}Api", libs.gromore.mediation.sdk)
    }
}

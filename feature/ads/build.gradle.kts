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

plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.ads"

// 信息流/Banner 广告 SDK 按渠道隔离 (与 feature/ad-watch 同款范式):
//   - google 渠道: src/main + src/google (AdMob Banner / Native) + play-services-ads
//   - 国内 6 渠道: src/main + src/domestic (GroMore 聚合 Banner / 信息流模板) + mediation-sdk
//   - foss 渠道: src/main + src/nogms (NoopInlineAdController, 不携带任何广告 SDK)
androidComponents.finalizeDsl { android ->
    android.sourceSets {
        listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/domestic/java")
        }
        getByName("foss").kotlin.directories.add("src/nogms/java")
    }
}

dependencies {
    api(projects.core.base)
    api(projects.core.model)
    api(projects.core.storage)

    "googleImplementation"(libs.play.services.ads)
    "googleImplementation"(libs.user.messaging.platform)
    listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
        add("${flavor}Implementation", libs.gromore.mediation.sdk)
    }
}

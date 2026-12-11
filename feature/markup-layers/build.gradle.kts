/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

android.namespace = "com.wanbaohe.markuplayers"

// 端侧推理运行时按 flavor 分源码集(同 feature/ai 的 litertlm/domestic 范式):
//   - google/国内 6 渠道: src/main + src/litert2 (LiteRT 2.x CompiledModel)
//   - foss:              src/main + src/foss (LiteRT 经典解释器 1.4.x;
//                      litert-api:2.x 集成 Play 分发被 F-Droid 判为非自由, foss 不得携带)
androidComponents.finalizeDsl { android ->
    android.sourceSets {
        listOf("google", "onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/litert2/java")
        }
    }
}

dependencies {
    implementation(projects.core.network)
    implementation(projects.core.filters)
    implementation(projects.core.database)
    implementation(projects.core.interfaces)
    implementation(projects.core.crop)
    implementation(projects.core.imageGeneration)
    implementation(projects.feature.common)
    implementation(projects.libs.opencvTools)
    implementation(projects.core.litert)
    implementation(libs.kotlinx.serialization.json)
    "fossImplementation"(libs.litert.classic)
    "fossImplementation"(libs.litert.gpu.classic)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.reflect)
}

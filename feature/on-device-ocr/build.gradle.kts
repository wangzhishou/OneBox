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

android.namespace = "com.wanbaohe.ocr"

// 全渠道共用 LiteRT 2.x CompiledModel；2.5.0 起 litert-api 不再携带 Play AI Delivery。
androidComponents.finalizeDsl { android ->
    android.sourceSets {
        listOf("google", "foss", "onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/litert2/java")
        }
    }
}

dependencies {
    implementation(projects.libs.opencvTools)
    implementation(projects.feature.common)
    implementation(projects.core.network)
    implementation(projects.core.litert)
    implementation(libs.kotlinx.serialization.json)
    "arm64Api"(libs.com.tencent.mmkv)
}

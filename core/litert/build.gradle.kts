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
    alias(libs.plugins.image.toolbox.hilt)
}

android.namespace = "com.wanbaohe.litert"

// LiteRT CompiledModel 运行时按渠道隔离：
//   - google 渠道：         src/google + Google Play services LiteRT（动态共享系统运行时，APK 增量 ~0 MB）
//   - foss + 国内 6 渠道：  src/standalone + 官方 Maven 独立 LiteRT（含 GPU 约 ~8 MB，满足 F-Droid 合规）
androidComponents.finalizeDsl { android ->
    android.sourceSets {
        getByName("google").kotlin.directories.add("src/google/java")
        listOf("foss", "onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/standalone/java")
        }
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    "googleApi"(libs.play.services.litert)
    "googleImplementation"(libs.kotlinx.coroutines.play.services)

    listOf("foss", "onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
        "${flavor}Api"(libs.litert.runtime)
        "${flavor}Implementation"(libs.litert.gpu)
    }
}

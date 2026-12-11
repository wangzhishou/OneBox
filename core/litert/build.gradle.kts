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

// LiteRT CompiledModel 除 foss 外全渠道统一使用随包独立运行时：端侧聊天依赖的 litertlm-android
// 已传递依赖同版本 litert 2.4.0 + litert-gpu，Google 渠道无需再走 play-services-litert
// 向 GMS 申请共享环境——旧版 GMS 下 LiteRt.initialize().await() 会永久挂起（抠图一直 loading）。
// foss 不在列表：litert-api:2.x 集成 Play 分发被 F-Droid 判为非自由(fdroid-suss!63),
// foss 端侧视觉推理回退 ONNX 引擎(feature 侧 src/foss 源码集)。
val litertFlavors = listOf("google", "onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei")

androidComponents.finalizeDsl { android ->
    android.sourceSets {
        litertFlavors.forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/standalone/java")
        }
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    litertFlavors.forEach { flavor ->
        "${flavor}Api"(libs.litert.runtime)
        "${flavor}Implementation"(libs.litert.gpu)
    }
}

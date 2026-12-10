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

// LiteRT CompiledModel 全渠道统一使用随包独立运行时：端侧聊天依赖的 litertlm-android
// 已传递依赖同版本 litert 2.4.0 + litert-gpu，Google 渠道无需再走 play-services-litert
// 向 GMS 申请共享环境——旧版 GMS 下 LiteRt.initialize().await() 会永久挂起（抠图一直 loading）。
val litertFlavors = listOf("google", "foss", "onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei")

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
        if (flavor == "foss") {
            // litert-api 传递依赖 Play AI Delivery(Play 分发模型的通道),会把 GMS/Play 专有类
            // 带进 foss APK,触发 F-Droid 非自由扫描拒绝;App 只用本地模型文件,排除即可
            "${flavor}Api"(libs.litert.runtime) {
                exclude(group = "com.google.android.play", module = "ai-delivery")
            }
        } else {
            "${flavor}Api"(libs.litert.runtime)
        }
        "${flavor}Implementation"(libs.litert.gpu)
    }
}

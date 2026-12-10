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

android.namespace = "com.shifenmiao.ai"

// LiteRT-LM 端侧推理仅海外渠道 (同 core/pay、feature/ad-watch 的 flavor 隔离范式):
//   - google/foss:    src/main + src/litertlm (LiteRtLmRuntime + InMemoryLocalLlmModelRegistry)
//   - 国内 6 渠道:    src/main + src/domestic (UnsupportedLocalLlmRuntime + EmptyLocalLlmModelRegistry)
// 模型文件从 HuggingFace 分发, 国内用户拿不到, 且 ~21MB native .so 不进国内包
androidComponents.finalizeDsl { android ->
    android.sourceSets {
        listOf("google", "foss").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/litertlm/java")
        }
        listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/domestic/java")
        }
    }
}

dependencies {

    implementation(projects.core.r)
    implementation(projects.core.model)
    implementation(projects.core.network)
    implementation(projects.core.theme)
    implementation(projects.core.data)
    implementation(projects.core.database)
    implementation(projects.core.a2ui)
    implementation(projects.core.weather)
    implementation(projects.core.tts)
    implementation(projects.core.interfaces)
    implementation(projects.core.imageGeneration)
    implementation(projects.feature.common)
    implementation(projects.feature.cloudStorage)
    implementation(projects.feature.codeEditor)
    implementation(projects.feature.login)
    implementation(projects.feature.markdownEdit)
    implementation(projects.feature.webview)
    implementation(projects.feature.base64Tools)
    implementation(projects.feature.checksumTools)
    implementation(projects.feature.scanQrCode)
    implementation(projects.feature.fileBrowser)
    implementation(projects.feature.bookkeeping)
    implementation(projects.feature.limitsResize)
    implementation(projects.feature.weightResize)
    implementation(projects.feature.watermarking)
    implementation(projects.feature.pdfTools)
    implementation(projects.feature.visualAutomation)


    /**
     * mmkv
     */
    "arm64Api"(libs.com.tencent.mmkv)

    /**
     * 数据库
     */
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.paging)
    ksp(libs.androidx.room.compiler)

    /**
     * 发起网络请求
     */

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.com.squareup.retrofit2.retrofit)
    implementation(libs.okhttp3.logging.interceptor)
    implementation(libs.com.squareup.okhttp3.okhttp)

    /**
     * 图片处理
     */
    implementation(libs.avif.coder)
    api(libs.toolbox.logger)
    implementation(libs.kotlinx.coroutines.core)




    /**
     * markdown
     */
    implementation(projects.libs.markdown)

    /**
     * 端侧 LLM 推理(LiteRT-LM),仅海外渠道携带
     */
    "googleImplementation"(libs.litertlm.android)
    "fossImplementation"(libs.litertlm.android) {
        // litert-api 传递依赖 Play AI Delivery(Play 分发模型的通道),会把 GMS/Play 专有类
        // 带进 foss APK,触发 F-Droid 非自由扫描拒绝;App 只用本地模型文件,排除即可
        exclude(group = "com.google.android.play", module = "ai-delivery")
    }
}

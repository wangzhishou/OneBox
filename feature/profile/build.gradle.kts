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

android.namespace = "com.wanbaohe.profile"

dependencies {
    api(project(":core:base"))
    implementation(projects.core.interfaces)
    api(project(":core:model"))
    api(project(":core:network"))
    implementation(projects.core.pay)
    implementation(projects.core.ui)
    implementation(projects.core.utils)
    implementation(projects.core.database)
    /**
     * mmkv
     */
    "arm64Api"(libs.com.tencent.mmkv)

    /**
     * 数据库
     */
    api(libs.androidx.paging.compose)
    api(libs.androidx.room.ktx)

    /**
     * 发起网络请求
     */
    api(libs.com.squareup.retrofit2.retrofit)
    api(libs.okhttp3.logging.interceptor)
    api(libs.com.squareup.okhttp3.okhttp)

    /**
     * Json
     */
    api(libs.kotlinx.serialization.json)

    /**
     * 图片处理
     */
    api(libs.avif.coder)


    api(libs.androidx.lifecycle)
    api(libs.androidx.lifecycle.runtime)

    implementation(projects.feature.settings)
    implementation(projects.feature.common)
    implementation(projects.feature.login)
    implementation(projects.feature.notification)
    implementation(projects.feature.webview)
}
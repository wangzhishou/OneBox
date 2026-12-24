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
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.core.ui"

// 为国内渠道增加 src/domestic sourceSet,与 src/google 形成 flavor 隔离(同 core/r 的做法):
//   - 国内渠道 + foss:src/main + src/domestic(OpenCV 文档扫描器)
//   - Google 渠道:src/main + src/google(InAppReviewPrompt 走 Play In-App Review、ML Kit 文档扫描器)
//   - 国内 6 渠道额外叠 src/nogms(InAppReviewPrompt 应用商店评分引导);foss 的 GitHub 点星引导在 src/foss
androidComponents.finalizeDsl { android ->
    android.sourceSets {
        listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei", "foss").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/domestic/java")
        }
        // 国内 6 渠道与 foss 都无 GMS，但引导去向不同(国内跳应用商店，foss 去 GitHub 点星)，
        // 因此继续通过 src/nogms 与 src/foss 隔离各自的 InAppReviewPrompt 实现
        listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei").forEach { flavor ->
            getByName(flavor).kotlin.directories.add("src/nogms/java")
            getByName(flavor).kotlin.directories.add("src/cn/java")
            getByName(flavor).res.directories.add("src/cn/res")
        }
    }
}

dependencies {
    api(projects.core.cameraApi)
    api(projects.core.resources)
    api(projects.core.domain)
    api(projects.core.utils)
    implementation(libs.androidx.material3)
    implementation(projects.core.di)
    implementation(projects.core.settings)

    // Navigation

    api(libs.reimagined)
    api(libs.reimagined.hilt)
    api(libs.decompose)
    api(libs.decomposeExtensions)

    //AndroidX
    api(libs.androidx.web)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.ink.authoring.android)
    implementation(libs.androidx.ink.authoring.compose)
    implementation(libs.androidx.ink.brush)
    implementation(libs.androidx.ink.brush.compose)
    implementation(libs.androidx.ink.geometry)
    implementation(libs.androidx.ink.nativeloader)
    implementation(libs.androidx.ink.rendering)
    implementation(libs.androidx.ink.storage)
    implementation(libs.androidx.ink.strokes)
    implementation(libs.androidx.input.motionprediction)
    api(libs.activityCompose)
    api(libs.splashScreen)
    api(libs.androidx.exifinterface)
    api(libs.appCompat)
    api(libs.androidx.documentfile)

    //Konfetti
    api(libs.konfetti.compose)

    //Coil
    api(libs.coil)
    api(libs.coil.compose)
    api(libs.coilGif)
    api(libs.coilSvg)
    api(libs.coil.network)
    api(libs.ktor)

    //Modules

    api(projects.libs.dynamicTheme)
    api(libs.onebox.colordetector)
    api(projects.libs.gesture)
    api(libs.onebox.beforeafter)
    api(libs.onebox.image)
    api(projects.libs.modalsheet)
    api(libs.onebox.gpuimage)
    api(libs.onebox.screenshot)
    api(libs.onebox.systemuicontroller)
    api(libs.onebox.placeholder)
    api(libs.toolbox.logger)
    api(projects.libs.zoomable)
    api(libs.onebox.colorpicker)
    api(libs.onebox.jp2decoder)
    api(libs.onebox.tiff.decoder)
    api(projects.libs.snowfall)
    api(libs.onebox.extendedcolors)
    api(libs.onebox.histogram)
    api(projects.core.domain)

    api(libs.reorderable)

    api(libs.shadowGadgets)
    api(libs.shadowsPlus)

    api(libs.kotlinx.collections.immutable)

    api(libs.fadingEdges)
    api(libs.scrollbar)

    implementation(libs.datastore.preferences.android)
    googleImplementation(libs.play.review)
    // 文档扫描器按渠道隔离:google 走 ML Kit(实时框选 + 自动拍摄),
    // 国内渠道 + foss 走 vendored OpenCV 库(com.t8rin.documentscanner)
    googleImplementation(libs.mlkit.document.scanner)
    listOf("onebox", "xiaomi", "yyb", "oppo", "vivo", "huawei", "foss").forEach { flavor ->
        add("${flavor}Api", projects.libs.documentscanner)
    }
    api(libs.quickie.foss)
    api(libs.material)

    implementation(libs.zxing.android.embedded)
    implementation(libs.onebox.qrose)

    implementation(libs.jsoup)

    api(libs.androidliquidglass)
    api(libs.capsule)
    api(libs.evaluator)

    api(libs.capturable)
    api(libs.evaluator)

    api(projects.core.resources)
    api(projects.core.r)
    api(projects.core.settings)
    api(projects.core.model)
    api(projects.core.theme)

    implementation(projects.core.interfaces)
    implementation(project(":core:storage"))
    implementation(libs.org.greenrebot.eventbus)

    api(libs.squircle.shape)

    api(libs.evaluator)

    implementation(libs.flinger) {
        // Flinger 2.1.1 的字节码不调用 Material 2，仅发布元数据声明了该依赖。
        exclude(group = "androidx.compose.material", module = "material")
    }
}

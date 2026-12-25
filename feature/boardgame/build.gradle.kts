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

android.namespace = "com.wanbaohe.boardgame"

dependencies {
    implementation(projects.core.base)
    implementation(projects.core.interfaces)
    implementation(projects.core.model)
    implementation(projects.core.network)
    implementation(projects.core.storage)
    implementation(projects.feature.common)
    implementation(projects.feature.engineAndroid)
}

android.ndkVersion = libs.versions.androidNdk.get()
val engineOutput = layout.buildDirectory.dir("generated/boardEngines")
val buildBoardEngines = tasks.register<Exec>("buildBoardEngines") {
    val script = layout.projectDirectory.file("build-engines.sh")
    val ndk = androidComponents.sdkComponents.ndkDirectory
    val sdk = androidComponents.sdkComponents.sdkDirectory
    val output = engineOutput.get().asFile
    val work = layout.buildDirectory.dir("engines").get().asFile
    val cache = gradle.gradleUserHomeDir.resolve("caches/onebox-engines")
    inputs.file(script)
    inputs.property("ndk", ndk.map { it.asFile.name })
    outputs.dir(output)
    commandLine("bash", script.asFile)
    doFirst {
        environment("NDK", ndk.get().asFile)
        environment("SDK", sdk.get().asFile)
        environment("CACHE", cache)
        environment("OUT", output.resolve("arm64-v8a"))
        environment("WORK", work)
    }
}
androidComponents.onVariants { variant ->
    variant.sources.jniLibs?.addStaticSourceDirectory(engineOutput.get().asFile.absolutePath)
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(buildBoardEngines) }

// 与 APK 一起提供对应源码。保留原始归档，Android 适配由构建脚本应用。
tasks.register<Zip>("boardEngineSources") {
    group = "distribution"
    dependsOn(buildBoardEngines)
    archiveFileName.set("OneBox-board-engine-sources.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from(gradle.gradleUserHomeDir.resolve("caches/onebox-engines")) {
        include("sf_16.tar.gz", "1387d11312190ec66665d361ff07a7c70221b78a.tar.gz", "v1.16.3.tar.gz", "3.3.7.tar.gz")
        into("onebox-engines")
    }
    from(rootProject.layout.projectDirectory) {
        include(
            "feature/boardgame/build-engines.sh",
            "feature/boardgame/build.gradle.kts",
            "feature/boardgame/src/main/assets/board-engines/**",
            "feature/xiangqi/build.gradle.kts",
            "feature/xiangqi/third_party/fairy-stockfish/**",
            "gradle/libs.versions.toml",
        )
    }
}

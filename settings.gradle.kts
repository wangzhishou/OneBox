@file:Suppress("UnstableApiUsage")

/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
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

pluginManagement {
    repositories {
        mavenLocal()
        includeBuild("build-logic")
        gradlePluginPortal()
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        maven("https://jitpack.io") { name = "JitPack" }
        maven("https://s01.oss.sonatype.org/content/repositories/snapshots")
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenLocal()
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
        maven("https://jitpack.io") { name = "JitPack" }
        // 穿山甲 (Pangle 国内版) 激励广告 SDK, 国内 6 个 flavor 使用
        maven("https://artifact.bytedance.com/repository/pangle") {
            content {
                includeGroup("com.pangle.cn")
            }
        }
        // 国内镜像仅供本地开发加速; CI(GitHub Actions, 海外网络) 下直连更快更稳,
        // 避免腾讯 nexus 对 androidx 等不存在产物的大量 404/超时拖慢依赖解析
        if (System.getenv("GITHUB_ACTIONS") != "true") {
            maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") // 腾讯云
            maven("https://maven.aliyun.com/repository/public") // 阿里云
        }
        maven("https://s01.oss.sonatype.org/content/repositories/snapshots")
    }
}
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "WanBaoHe"

include(":app")
include(":benchmark")

include(":libs:opencv-tools")
include(":libs:documentscanner")
include(":libs:gesture")
include(":libs:image")
include(":libs:zoomable")
include(":libs:modalsheet")
include(":libs:collages")
include(":libs:snowfall")

include(":libs:dynamic-theme")
include(":libs:latex")
include(":libs:diagram")
include(":libs:markdown")
include(":libs:rich-text-editor")
include(":libs:code-editor")


include(":feature:image-viewer")
include(":feature:pick-color")
include(":feature:image-stitch")
include(":feature:draw")
include(":feature:filters")
include(":feature:single-edit")
include(":feature:pdf-tools")
include(":feature:resize-convert")
include(":feature:palette-tools")
include(":feature:compare")
include(":feature:weight-resize")
include(":feature:image-preview")
include(":feature:cipher")
include(":feature:limits-resize")
include(":feature:crop")
include(":feature:load-net-image")
include(":feature:marquee")
include(":feature:online")
include(":feature:ocr-document")
include(":feature:on-device-ocr")
include(":feature:webview")
include(":feature:login")
include(":feature:app")
include(":feature:watermarking")
include(":feature:watermark-template")
include(":feature:privacy-redaction")
include(":feature:gradient-maker")
include(":feature:gif-tools")
include(":feature:zip")
include(":feature:media-picker")
include(":feature:quick-tiles")
include(":feature:settings")
include(":feature:svg-maker")
include(":feature:format-conversion")
include(":feature:document-scanner")
include(":feature:scan-qr-code")
include(":feature:image-stacking")
include(":feature:image-splitting")
include(":feature:color-tools")
include(":feature:noise-generation")
include(":feature:collage-maker")
include(":feature:libraries-info")
include(":feature:markup-layers")
include(":feature:text-card")
include(":feature:base64-tools")
include(":feature:checksum-tools")
include(":feature:mesh-gradients")
include(":feature:edit-exif")
include(":feature:image-cutting")
include(":feature:audio-cover-extractor")
include(":feature:library-details")
include(":feature:wallpapers-export")
include(":feature:product-ranking")
include(":feature:ascii-art")

//include(":feature:root")
include(":feature:ai-detect")
include(":feature:ai-image")
include(":feature:ai")
include(":feature:profile")
include(":feature:wechat")
include(":feature:demo")
include(":feature:a2ui")
include(":feature:file-browser")
include(":feature:file-viewer")
include(":feature:media-player")
include(":feature:video-tools")
include(":feature:voice-studio")
include(":feature:piano")
include(":feature:text-studio")
include(":feature:common")
include(":feature:search")
include(":feature:blog")
include(":feature:decision-wheel")
include(":feature:file-transfer")
include(":feature:cloud-storage")
include(":feature:markdown-edit")
include(":feature:code-editor")
include(":feature:marktodo")
include(":feature:minesweeper")
include(":feature:sudoku")
include(":feature:ad-watch")
include(":feature:ads")
include(":feature:blessing-wall")
include(":feature:mystery-box")
include(":feature:bookkeeping")
include(":feature:habit-tracker")
include(":feature:notification")
include(":feature:household-items")
include(":feature:express")
include(":feature:period")
include(":feature:loan-calculator")
include(":feature:lifetime")
include(":feature:camera-watermark")
include(":feature:selfie-light")
include(":feature:id-photo")
include(":feature:altitude")
include(":feature:noise-meter")
include(":feature:speed-test")
include(":feature:unit-converter")
include(":feature:compass")
include(":feature:device-status")
include(":feature:app-manager")
include(":feature:measurement")
include(":feature:calendar")
include(":feature:schedule")
include(":feature:dead-pixel-test")
include(":feature:dice-roller")
include(":feature:math-visualizer")
include(":feature:constellation")
include(":feature:chinese-zodiac")
include(":feature:iching-divination")
include(":feature:engine-android")
include(":feature:game-pinball")
include(":feature:periodic-table")
include(":feature:game-snake")
include(":feature:game2048")
include(":feature:xiangqi")
include(":feature:boardgame")
include(":feature:gomoku")
include(":feature:weiqi")
include(":feature:chess")
include(":feature:teleprompter")
include(":feature:game-survive30s")
include(":feature:visual-automation")
include(":feature:password-vault")
include(":feature:poem")
include(":feature:ai-assistant")
include(":feature:record-center")
include(":feature:translator")


include(":core:filters")
include(":core:weather")
include(":core:a2ui")
include(":core:camera-api")
include(":core:camera")
include(":core:settings")
include(":core:resources")
include(":core:data")
include(":core:domain")
include(":core:crop")
include(":core:ui")
include(":core:di")
include(":core:crash")
include(":core:ksp")
include(":core:utils")
include(":core:base")
include(":core:r")
include(":core:model")
include(":core:network")
include(":core:theme")
include(":core:pay")
include(":core:database")
include(":core:interfaces")
include(":core:storage")
include(":core:empty")
include(":core:filters")
include(":core:tts")
include(":core:image-generation")
include(":core:litert")
include(":core:video")

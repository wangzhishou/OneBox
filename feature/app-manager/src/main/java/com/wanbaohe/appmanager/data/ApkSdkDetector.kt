/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.appmanager.data

import com.wanbaohe.appmanager.domain.DetectedSdkInfo
import com.wanbaohe.appmanager.domain.SdkCategory

/**
 * 基于 APK 原生库名称、META-INF 版本文件、资产路径与四大组件包名前缀识别主流框架与 SDK。
 */
internal object ApkSdkDetector {

    private data class LibRule(
        val name: String,
        val category: SdkCategory,
        val matcher: (String) -> Boolean,
    )

    private data class VersionRule(
        val prefix: String,
        val name: String,
        val category: SdkCategory,
    )

    private data class ComponentRule(
        val prefix: String,
        val name: String,
        val category: SdkCategory,
    )

    private val nativeLibRules = listOf(
        LibRule("Flutter", SdkCategory.FRAMEWORK) { it == "libflutter.so" || it == "libapp.so" },
        LibRule("React Native", SdkCategory.FRAMEWORK) {
            it.startsWith("libreactnative") || it == "libreact_nativemodule_core.so" || it == "libfbjni.so"
        },
        LibRule("Hermes JS Engine", SdkCategory.FRAMEWORK) { it.startsWith("libhermes") },
        LibRule("Unity", SdkCategory.FRAMEWORK) { it == "libunity.so" || it == "libil2cpp.so" },
        LibRule("Unreal Engine", SdkCategory.FRAMEWORK) { it == "libue4.so" || it == "libunreal.so" },
        LibRule("Godot Engine", SdkCategory.FRAMEWORK) { it == "libgodot_android.so" },
        LibRule("Cocos2d / Creator", SdkCategory.FRAMEWORK) { it.startsWith("libcocos") },
        LibRule("Xamarin / .NET MAUI", SdkCategory.FRAMEWORK) { it == "libmonodroid.so" || it == "libmonosgen-2.0.so" },
        LibRule("Kotlin Multiplatform / Compose", SdkCategory.FRAMEWORK) { it.startsWith("libskiko") },
        LibRule("Tencent MMKV", SdkCategory.STORAGE) { it == "libmmkv.so" },
        LibRule("SQLCipher / SQLite", SdkCategory.STORAGE) { it.contains("sqlcipher") || it == "libwcdb.so" },
        LibRule("Realm", SdkCategory.STORAGE) { it.startsWith("librealm") },
        LibRule("Cronet", SdkCategory.NETWORK) { it.startsWith("libcronet") },
        LibRule("FFmpeg", SdkCategory.MEDIA) { it.startsWith("libavcodec") || it.startsWith("libffmpeg") },
        LibRule("OpenCV", SdkCategory.MEDIA) { it.startsWith("libopencv") },
        LibRule("WebRTC", SdkCategory.MEDIA) { it.contains("jingle_peerconnection") || it.startsWith("libwebrtc") },
        LibRule("TensorFlow Lite / LiteRT", SdkCategory.AI) {
            it.contains("tensorflowlite") || it.contains("litert")
        },
        LibRule("ONNX Runtime", SdkCategory.AI) { it.contains("onnxruntime") },
        LibRule("MNN", SdkCategory.AI) { it == "libmnn.so" },
        LibRule("NCNN", SdkCategory.AI) { it == "libncnn.so" },
        LibRule("Sentry Native", SdkCategory.ANALYTICS) { it.startsWith("libsentry") },
        LibRule("Tencent Bugly", SdkCategory.ANALYTICS) { it == "libbugly.so" || it == "libbugly_native.so" },
        LibRule("AMap Native", SdkCategory.MAP) { it.startsWith("libamap") || it.startsWith("libgdinamap") },
        LibRule("Baidu Map", SdkCategory.MAP) { it.startsWith("libbaidumap") },
    )

    private val metaInfVersionRules = listOf(
        VersionRule("androidx.compose.ui_ui.version", "Jetpack Compose", SdkCategory.UI),
        VersionRule("androidx.compose.material3_material3.version", "Material 3", SdkCategory.UI),
        VersionRule("androidx.room_room-runtime.version", "AndroidX Room", SdkCategory.STORAGE),
        VersionRule("androidx.camera_camera-core.version", "CameraX", SdkCategory.MEDIA),
        VersionRule("androidx.media3_media3-exoplayer.version", "Media3 ExoPlayer", SdkCategory.MEDIA),
        VersionRule("androidx.work_work-runtime.version", "WorkManager", SdkCategory.OTHER),
        VersionRule("androidx.navigation_navigation-runtime.version", "AndroidX Navigation", SdkCategory.UI),
        VersionRule("androidx.biometric_biometric.version", "AndroidX Biometric", SdkCategory.OTHER),
        VersionRule("androidx.core_core.version", "AndroidX Core", SdkCategory.UI),
        VersionRule("com.google.android.material_material.version", "Material Components", SdkCategory.UI),
        VersionRule("kotlinx_coroutines_core.version", "Kotlin Coroutines", SdkCategory.FRAMEWORK),
        VersionRule("kotlin-tooling-metadata.json", "Kotlin", SdkCategory.FRAMEWORK),
    )

    private val componentPrefixRules = listOf(
        ComponentRule("com.google.firebase.", "Firebase", SdkCategory.ANALYTICS),
        ComponentRule("com.google.android.gms.ads.", "Google AdMob", SdkCategory.ADS),
        ComponentRule("com.google.android.gms.", "Google Play Services", SdkCategory.OTHER),
        ComponentRule("com.google.mlkit.", "Google ML Kit", SdkCategory.AI),
        ComponentRule("com.tencent.mm.opensdk.", "WeChat OpenSDK", SdkCategory.PAYMENT),
        ComponentRule("com.alipay.sdk.", "Alipay SDK", SdkCategory.PAYMENT),
        ComponentRule("com.amap.api.", "AMap SDK", SdkCategory.MAP),
        ComponentRule("com.baidu.location.", "Baidu Location", SdkCategory.MAP),
        ComponentRule("com.umeng.", "Umeng Analytics", SdkCategory.ANALYTICS),
        ComponentRule("cn.jpush.", "JPush", SdkCategory.PUSH),
        ComponentRule("com.xiaomi.mipush.", "MiPush", SdkCategory.PUSH),
        ComponentRule("com.huawei.hms.", "Huawei HMS", SdkCategory.PUSH),
        ComponentRule("com.bytedance.sdk.openadsdk.", "Pangle / CSJ Ads", SdkCategory.ADS),
        ComponentRule("com.applovin.", "AppLovin Ads", SdkCategory.ADS),
        ComponentRule("io.sentry.", "Sentry", SdkCategory.ANALYTICS),
        ComponentRule("io.flutter.", "Flutter", SdkCategory.FRAMEWORK),
        ComponentRule("com.facebook.react.", "React Native", SdkCategory.FRAMEWORK),
        ComponentRule("com.unity3d.", "Unity", SdkCategory.FRAMEWORK),
        ComponentRule("androidx.compose.", "Jetpack Compose", SdkCategory.UI),
        ComponentRule("androidx.work.", "WorkManager", SdkCategory.OTHER),
    )

    fun detectFrameworksFast(nativeLibNames: Collection<String>, metaInfFiles: Collection<String>): List<String> {
        val found = LinkedHashSet<String>()
        for (raw in nativeLibNames) {
            val lower = raw.lowercase()
            when {
                lower == "libflutter.so" || lower == "libapp.so" -> found.add("Flutter")
                lower.startsWith("libreactnative") || lower.startsWith("libhermes") -> found.add("React Native")
                lower == "libunity.so" || lower == "libil2cpp.so" -> found.add("Unity")
                lower == "libue4.so" || lower == "libunreal.so" -> found.add("Unreal")
                lower == "libgodot_android.so" -> found.add("Godot")
                lower.startsWith("libcocos") -> found.add("Cocos")
                lower == "libmonodroid.so" -> found.add(".NET MAUI")
            }
        }
        if (metaInfFiles.any { it.startsWith("META-INF/androidx.compose.") }) {
            found.add("Compose")
        }
        return found.toList()
    }

    fun detectAll(
        nativeLibNames: Collection<String>,
        metaInfVersions: Map<String, String?>,
        hasOkHttp: Boolean,
        hasKotlinMetadata: Boolean,
        componentClassNames: Collection<String>,
    ): List<DetectedSdkInfo> {
        val result = LinkedHashMap<String, DetectedSdkInfo>()

        fun putIfBetter(info: DetectedSdkInfo) {
            val existing = result[info.name]
            if (existing == null || (existing.version == null && info.version != null)) {
                result[info.name] = info
            }
        }

        // 1. Native library rules
        for (libName in nativeLibNames) {
            val lower = libName.lowercase()
            for (rule in nativeLibRules) {
                if (rule.matcher(lower)) {
                    putIfBetter(
                        DetectedSdkInfo(
                            name = rule.name,
                            category = rule.category,
                            evidence = libName,
                        )
                    )
                }
            }
        }

        // 2. META-INF/*.version files
        for ((entryName, version) in metaInfVersions) {
            val fileName = entryName.substringAfterLast('/')
            for (rule in metaInfVersionRules) {
                if (fileName == rule.prefix) {
                    putIfBetter(
                        DetectedSdkInfo(
                            name = rule.name,
                            category = rule.category,
                            version = version?.takeIf { it.isNotBlank() && it.length <= 32 },
                            evidence = entryName,
                        )
                    )
                }
            }
            if (fileName.startsWith("com.google.firebase") && fileName.endsWith(".version")) {
                putIfBetter(
                    DetectedSdkInfo(
                        name = "Firebase",
                        category = SdkCategory.ANALYTICS,
                        version = version?.takeIf { it.isNotBlank() && it.length <= 32 },
                        evidence = entryName,
                    )
                )
            }
            if (fileName.startsWith("io.coil-kt") || fileName.contains("coil")) {
                putIfBetter(
                    DetectedSdkInfo(
                        name = "Coil",
                        category = SdkCategory.UI,
                        version = version?.takeIf { it.isNotBlank() && it.length <= 32 },
                        evidence = entryName,
                    )
                )
            }
            if (fileName.contains("retrofit")) {
                putIfBetter(
                    DetectedSdkInfo(
                        name = "Retrofit",
                        category = SdkCategory.NETWORK,
                        version = version?.takeIf { it.isNotBlank() && it.length <= 32 },
                        evidence = entryName,
                    )
                )
            }
            if (fileName.contains("hilt") || fileName.contains("dagger")) {
                putIfBetter(
                    DetectedSdkInfo(
                        name = "Hilt / Dagger",
                        category = SdkCategory.FRAMEWORK,
                        version = version?.takeIf { it.isNotBlank() && it.length <= 32 },
                        evidence = entryName,
                    )
                )
            }
        }

        if (hasOkHttp) {
            putIfBetter(
                DetectedSdkInfo(
                    name = "OkHttp",
                    category = SdkCategory.NETWORK,
                    evidence = "okhttp3/internal/publicsuffix",
                )
            )
        }
        if (hasKotlinMetadata) {
            putIfBetter(
                DetectedSdkInfo(
                    name = "Kotlin",
                    category = SdkCategory.FRAMEWORK,
                    evidence = "kotlin/*.kotlin_builtins",
                )
            )
        }

        // 3. Component class prefixes
        for (cls in componentClassNames) {
            for (rule in componentPrefixRules) {
                if (cls.startsWith(rule.prefix)) {
                    putIfBetter(
                        DetectedSdkInfo(
                            name = rule.name,
                            category = rule.category,
                            evidence = cls.substringAfterLast('.'),
                        )
                    )
                }
            }
        }

        return result.values.sortedWith(
            compareBy<DetectedSdkInfo> { it.category.ordinal }.thenBy { it.name.lowercase() }
        )
    }
}

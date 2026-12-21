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
 */

plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.voicestudio"

dependencies {
    implementation(projects.feature.common)
    implementation(projects.core.interfaces)
    implementation(projects.core.video)
    implementation(projects.core.domain)
    implementation(projects.core.base)
    implementation(projects.core.database)
    implementation(projects.core.model)
    implementation(projects.core.tts)

    implementation(libs.dagger.hilt.android)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.coroutinesAndroid)
}

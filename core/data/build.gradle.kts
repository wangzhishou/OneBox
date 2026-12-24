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

import com.t8rin.imagetoolbox.implementation
import org.gradle.kotlin.dsl.implementation



plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.hilt)
}

android.namespace = "com.t8rin.imagetoolbox.core.data"

dependencies {
    api(libs.coil)
    api(libs.coil.network)
    api(libs.ktor)
    implementation(libs.coilGif)
    implementation(libs.coilSvg)
    implementation(libs.coil.resvg)

    implementation(libs.compose.ui.graphics)

    api(libs.datastore.preferences.android)

    implementation(libs.avif.coder.coil) {
        exclude(module = "com.github.awxkee:avif-coder")
    }
    implementation(libs.avif.coder)
    implementation(libs.jxl.coder.coil) {
        exclude(group = "io.github.awxkee", module = "jxl-coder")
    }
    implementation(libs.jxl.coder)

    implementation(libs.aire)
    implementation(libs.jpegli.coder)

    implementation(libs.kotlinx.serialization.json)

    api(libs.androidx.documentfile)

    api(libs.toolbox.logger)
    implementation(libs.onebox.gifConverter)
    implementation(libs.onebox.exif)
    implementation(libs.onebox.tiff.decoder)
    implementation(libs.onebox.qoiCoder)
    implementation(libs.onebox.jp2decoder)
    implementation(libs.onebox.awebp)
    implementation(libs.onebox.psd)
    implementation(libs.onebox.apng)
    implementation(libs.onebox.djvuCoder)
    implementation(libs.pdfbox)
    implementation(libs.trickle)

    implementation(projects.core.domain)
    implementation(projects.core.model)
    implementation(projects.core.resources)
    implementation(projects.core.r)

    implementation(projects.core.filters)

    implementation(projects.core.settings)
    implementation(projects.core.di)
    api(projects.core.utils)
}
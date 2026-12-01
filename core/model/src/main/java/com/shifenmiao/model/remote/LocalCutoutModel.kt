/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.shifenmiao.model.remote

data class LocalCutoutModelSpec(
    val fileName: String,
    val downloadUrl: String,
    val sha256: String?,
    val minBytes: Long,
)

object LocalCutoutModel {
    const val FILE_NAME = "u2net_fp16_v1.tflite"
    const val DEFAULT_DOWNLOAD_URL = "https://images.oneboxable.com/models/$FILE_NAME"
    const val SIZE_BYTES = 88_230_272L
    const val DEFAULT_SHA256 = "dd338f190a538ca3de9792b20b7617038cd56f8e440f38ff25da5554f32b9df2"
    const val DEFAULT_MIN_VALID_BYTES = 4_000_000L

    fun resolve(config: LiteRtCutoutModelConfig?): LocalCutoutModelSpec {
        val fileName = config?.version
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.let { version -> if (version.endsWith(".tflite")) version else "$version.tflite" }
            ?: FILE_NAME
        val configuredUrl = config?.url?.trim()?.takeIf(String::isNotEmpty)
        val downloadUrl = configuredUrl ?: DEFAULT_DOWNLOAD_URL
        val isDefaultModel = fileName == FILE_NAME && downloadUrl == DEFAULT_DOWNLOAD_URL
        return LocalCutoutModelSpec(
            fileName = fileName,
            downloadUrl = downloadUrl,
            sha256 = config?.sha256?.trim()?.lowercase()?.takeIf(String::isNotEmpty)
                ?: DEFAULT_SHA256.takeIf { isDefaultModel },
            minBytes = config?.minBytes?.takeIf { it > 0L } ?: DEFAULT_MIN_VALID_BYTES,
        )
    }

    fun downloadId(fileName: String): String = "local-model:$fileName"
}

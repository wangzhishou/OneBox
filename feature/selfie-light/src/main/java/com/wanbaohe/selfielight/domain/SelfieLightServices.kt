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

package com.wanbaohe.selfielight.domain

import android.net.Uri

/**
 * 自拍补光灯参数持久化接口（记忆灯光颜色、亮度、柔和度、倒计时、镜像与纯补光模式）。
 */
interface SelfieLightPreferences {
    suspend fun load(): SelfieLightSavedState
    suspend fun save(state: SelfieLightSavedState)
}

/**
 * 拍照保存结果。
 */
data class SelfiePhotoSaveResult(
    val uri: Uri,
    val fileName: String,
    val relativePath: String,
)

/**
 * 自拍补光灯成片存储、日志记录与外部分享服务（无 UI 依赖）。
 */
interface SelfiePhotoStorageService {
    /** 将拍照生成的临时文件写入系统相册并记录 ActivityLog */
    suspend fun saveCapturedPhoto(
        sourcePath: String,
        screenName: String,
        description: String,
    ): Result<SelfiePhotoSaveResult>

    /** 检查持久化的最近成片 URI 是否仍可访问 */
    suspend fun isUriReadable(uri: Uri): Boolean

    /** 唤起系统分享面板分享成片 */
    fun sharePhoto(uri: Uri, chooserTitle: String): Boolean

    /** 在系统相册/图库中查看成片 */
    fun openInGallery(uri: Uri): Boolean
}

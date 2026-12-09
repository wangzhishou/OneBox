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

package com.wanbaohe.interfaces.document

import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * 单个本地文档转 PDF 的输出产物。
 */
data class DocToPdfResult(
    val sourceUri: String,
    val outputFilePath: String,
    val outputFileUri: String,
    val fileName: String,
    val sizeBytes: Long,
)

/**
 * 批量转换中单项失败的描述。
 */
data class DocToPdfFailure(
    val sourceUri: String,
    val fileName: String,
    val errorMessage: String,
)

/**
 * 批量文档转 PDF 的流式进度事件。
 */
sealed interface DocToPdfBatchProgress {
    data class Converting(
        val index: Int,
        val total: Int,
        val fileName: String,
    ) : DocToPdfBatchProgress

    data class ItemCompleted(
        val index: Int,
        val total: Int,
        val result: DocToPdfResult,
    ) : DocToPdfBatchProgress

    data class ItemFailed(
        val index: Int,
        val total: Int,
        val failure: DocToPdfFailure,
    ) : DocToPdfBatchProgress

    data class Completed(
        val succeeded: List<DocToPdfResult>,
        val failed: List<DocToPdfFailure>,
    ) : DocToPdfBatchProgress
}

/**
 * 本机离线文档转 PDF 服务（无 UI 依赖，供 FileViewer、PDF 工具箱与 AI Agent 共用）。
 *
 * 复用本地离线 WebView 渲染管线（支持 `.docx` / `.doc` / `.odt` / `.rtf` / `.md` / `.txt` / `.xlsx` 等）
 * 与静默 `PrintDocumentAdapter` 写盘，无需联网、无需积分，也不弹出系统打印预览页。
 */
interface LocalDocToPdfService {

    /** 判断扩展名是否支持本机静默转 PDF（不区分大小写，可带前导点号）。 */
    fun isSupportedExtension(extension: String): Boolean

    /**
     * 将单个本地文档（`content://` 或 `file://` URI）静默转换为 PDF。
     *
     * @param sourceUri 源文档 URI 字符串
     * @param outputFileName 可选目标文件名（不含路径，自动补 `.pdf` 后缀）
     * @param outputDir 可选输出目录，默认落入应用工作区 `pdf-exports`
     * @param actorType 活动日志触发方（`USER` / `AGENT`）
     */
    suspend fun convertToPdf(
        sourceUri: String,
        outputFileName: String? = null,
        outputDir: File? = null,
        actorType: String = "USER",
    ): Result<DocToPdfResult>

    /**
     * 串行批量转换多个本地文档为 PDF，复用单个离屏 WebView 并在 Flow 中逐条回报进度。
     */
    fun convertBatchToPdf(
        sourceUris: List<String>,
        outputDir: File? = null,
        actorType: String = "USER",
    ): Flow<DocToPdfBatchProgress>
}

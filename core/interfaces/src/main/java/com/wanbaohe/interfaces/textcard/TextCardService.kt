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

package com.wanbaohe.interfaces.textcard

import kotlinx.coroutines.flow.Flow

/**
 * 运营信纸摘要（无 UI 依赖，供 UI 层与 AI Agent 共享）。
 */
data class TextCardStationeryInfo(
    val documentId: String,
    val title: String,
    val category: String,
    val categoryLabel: String,
    val width: Int,
    val height: Int,
    val isDark: Boolean,
    val longImageMode: String,
)

/**
 * 图文卡片项目摘要（无 UI 依赖）。
 */
data class TextCardProjectInfo(
    val id: String,
    val name: String,
    val updatedAt: Long,
    val pageCount: Int,
)

/**
 * 一键生成并导出图文卡片的请求参数（供 AI Agent 或自动化流程调用）。
 */
data class TextCardGenerateRequest(
    val body: String,
    val title: String = "",
    val author: String = "",
    val source: String = "",
    val stationeryId: String? = null,
    val longImage: Boolean = false,
    val showPageNumber: Boolean = true,
    val exportFormat: String = "png",
    val exportQuality: Int = 90,
    val isMarkdown: Boolean = false,
)

/**
 * 单张导出产物信息。
 */
data class TextCardExportedFile(
    val page: Int,
    val uri: String,
    val fileName: String,
    val savingPath: String,
)

/**
 * 图文卡片生成与导出结果。
 */
data class TextCardGenerateResult(
    val savedFiles: List<TextCardExportedFile>,
    val failedPages: List<Int>,
    val usedStationeryTitle: String? = null,
)

/**
 * 图文卡片核心业务服务接口（无 UI 依赖，供 UI 层与 AI Agent 共用同一实现）。
 */
interface TextCardService {

    /** 获取可用运营信纸列表；[refresh] 为 true 时触发网络刷新，失败自动回退本地缓存。 */
    suspend fun listStationery(refresh: Boolean = false): List<TextCardStationeryInfo>

    /** 观察已保存的图文卡片草稿项目列表。 */
    fun observeProjects(): Flow<List<TextCardProjectInfo>>

    /** 删除指定草稿项目。 */
    suspend fun deleteProject(id: String)

    /** 按请求文本与信纸一键排版、渲染并导出图文卡片，同时按 [actorType] 写入活动日志。 */
    suspend fun generateAndExport(
        request: TextCardGenerateRequest,
        actorType: String = "USER",
    ): TextCardGenerateResult
}

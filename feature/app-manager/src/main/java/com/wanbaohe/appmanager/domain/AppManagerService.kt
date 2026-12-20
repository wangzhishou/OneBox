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

package com.wanbaohe.appmanager.domain

import kotlinx.coroutines.flow.Flow

/**
 * 应用管理核心业务服务（无 UI 依赖）。
 * 负责已安装可启动应用扫描、应用元信息读取、APK/图标导出分享及 ELF 16KB/SDK/四大组件架构解析。
 */
interface AppManagerService {

    suspend fun loadInstalledApps(): List<InstalledAppInfo>

    suspend fun loadAppExtraInfo(app: InstalledAppInfo): AppExtraInfo

    suspend fun analyzeArchitecture(app: InstalledAppInfo): AppArchitectureReport

    fun scanArchitectureOverview(apps: List<InstalledAppInfo>): Flow<ArchitectureScanProgress>

    suspend fun extractApk(app: InstalledAppInfo): AppExportResult

    suspend fun extractApksBatch(apps: List<InstalledAppInfo>): AppExportResult

    suspend fun prepareShareApk(app: InstalledAppInfo): Result<PreparedShareFile>

    suspend fun extractIcon(app: InstalledAppInfo): AppExportResult
}

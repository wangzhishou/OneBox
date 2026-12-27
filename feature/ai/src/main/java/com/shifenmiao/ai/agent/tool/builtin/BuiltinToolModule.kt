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

package com.shifenmiao.ai.agent.tool.builtin

import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.builtin.browser.BrowserExecuteJsTool
import com.shifenmiao.ai.agent.tool.builtin.browser.BrowserExportPageTool
import com.shifenmiao.ai.agent.tool.builtin.browser.BrowserNavigateTool
import com.shifenmiao.ai.agent.tool.builtin.browser.BrowserReadPageTool
import com.shifenmiao.ai.agent.tool.builtin.browser.BrowserScreenshotTool
import com.shifenmiao.ai.agent.tool.builtin.network.CheckUrlTool
import com.shifenmiao.ai.agent.tool.builtin.network.DownloadFileTool
import com.shifenmiao.ai.agent.tool.builtin.network.FetchWebpageTool
import com.shifenmiao.ai.agent.tool.builtin.network.GetNetworkInfoTool
import com.shifenmiao.ai.agent.tool.builtin.network.SearchWebTool
import com.shifenmiao.ai.agent.tool.builtin.network.SendHttpRequestTool
import com.wanbaohe.ai.agent.tool.builtin.BatchRenameFilesTool
import com.wanbaohe.ai.agent.tool.builtin.GenerateTextCardTool
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

/**
 * 内置工具绑定模块。
 *
 * 通过 @IntoMap + @StringKey 将内置工具注册到 AgentToolRegistry。
 * 外部 feature 模块可创建类似的 Module 来注入自定义工具，零修改 AI 模块。
 *
 * 示例（在其他 feature 模块中）：
 * ```
 * @Module
 * @InstallIn(SingletonComponent::class)
 * object WeatherToolModule {
 *     @Provides
 *     @IntoMap
 *     @StringKey("get_weather")
 *     fun provideWeatherTool(impl: GetWeatherTool): AgentTool = impl
 * }
 * ```
 */
@Module
@InstallIn(SingletonComponent::class)
object BuiltinToolModule {

    @Provides
    @IntoMap
    @StringKey("get_current_time")
    fun provideGetCurrentTimeTool(tool: GetCurrentTimeTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("discover_tools")
    fun provideDiscoverToolsTool(tool: DiscoverToolsTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("discover_apps")
    fun provideDiscoverAppsTool(tool: DiscoverAppsTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("navigate_app_screen")
    fun provideNavigateAppScreenTool(tool: NavigateAppScreenTool): AgentTool = tool


    @Provides
    @IntoMap
    @StringKey("get_device_info")
    fun provideGetDeviceInfoTool(tool: GetDeviceInfoTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("ask_user")
    fun provideAskUserTool(tool: AskUserTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("create_note")
    fun provideCreateNoteTool(tool: CreateNoteTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("create_prompt")
    fun provideCreatePromptTool(tool: CreatePromptTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("view_note")
    fun provideViewNoteTool(tool: ViewNoteTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("theme_setting")
    fun provideThemeSettingTool(tool: ThemeSettingTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("font_scale_setting")
    fun provideFontScaleSettingTool(tool: FontScaleSettingTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("night_mode_setting")
    fun provideNightModeSettingTool(tool: NightModeSettingTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("start_entry_setting")
    fun provideStartEntrySettingTool(tool: StartEntrySettingTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("import_font")
    fun provideImportFontTool(tool: ImportFontTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("checksum_tool")
    fun provideChecksumTool(tool: ChecksumTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("base64_tool")
    fun provideBase64Tool(tool: Base64Tool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("generate_image")
    fun provideGenerateImageTool(tool: GenerateImageTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("generate_text_card")
    fun provideGenerateTextCardTool(tool: GenerateTextCardTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("read_barcode_from_image")
    fun provideReadBarcodeFromImageTool(tool: ReadBarcodeFromImageTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("limit_resize_image")
    fun provideLimitResizeTool(tool: LimitResizeTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("compress_image")
    fun provideCompressImageTool(tool: CompressImageTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("convert_image_format")
    fun provideConvertImageFormatTool(tool: ConvertImageFormatTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("edit_exif")
    fun provideEditExifTool(tool: EditExifTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("add_watermark")
    fun provideAddWatermarkTool(tool: AddWatermarkTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("browse_files")
    fun provideBrowseFilesTool(tool: BrowseFilesTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("pick_files")
    fun providePickFilesTool(tool: PickFilesTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("pick_folder")
    fun providePickFolderTool(tool: PickFolderTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("workspace_roots")
    fun provideWorkspaceRootsTool(tool: WorkspaceRootsTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("manage_files")
    fun provideManageFilesTool(tool: ManageFilesTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("batch_rename_files")
    fun provideBatchRenameFilesTool(tool: BatchRenameFilesTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("unzip_file")
    fun provideUnzipFileTool(tool: UnzipFileTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("glob_files")
    fun provideGlobFilesTool(tool: GlobFilesTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("grep_files")
    fun provideGrepFilesTool(tool: GrepFilesTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("stat_file")
    fun provideStatFileTool(tool: StatFileTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("read_multiple_files")
    fun provideReadMultipleFilesTool(tool: ReadMultipleFilesTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("edit_file")
    fun provideEditFileTool(tool: EditFileTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("process_file")
    fun provideProcessFileTool(tool: ProcessFileTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("show_effect")
    fun provideShowEffectTool(tool: ShowEffectTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("add_bookkeeping_record")
    fun provideAddBookkeepingRecordTool(tool: AddBookkeepingRecordTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("query_bookkeeping_summary")
    fun provideQueryBookkeepingSummaryTool(tool: QueryBookkeepingSummaryTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("query_bookkeeping_records")
    fun provideQueryBookkeepingRecordsTool(tool: QueryBookkeepingRecordsTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("get_weather")
    fun provideGetWeatherTool(tool: GetWeatherTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("read_text_aloud")
    fun provideReadTextAloudTool(tool: ReadTextAloudTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("stop_reading")
    fun provideStopReadingTool(tool: StopReadingTool): AgentTool = tool

    // ========== 网络工具 ==========

    @Provides
    @IntoMap
    @StringKey("fetch_webpage")
    fun provideFetchWebpageTool(tool: FetchWebpageTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("search_web")
    fun provideSearchWebTool(tool: SearchWebTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("check_url")
    fun provideCheckUrlTool(tool: CheckUrlTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("get_network_info")
    fun provideGetNetworkInfoTool(tool: GetNetworkInfoTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("send_http_request")
    fun provideSendHttpRequestTool(tool: SendHttpRequestTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("download_file")
    fun provideDownloadFileTool(tool: DownloadFileTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("manage_bookmark")
    fun provideManageBookmarkTool(tool: ManageBookmarkTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("manage_todo")
    fun provideManageTodoTool(tool: ManageTodoTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("manage_xiangqi")
    fun provideManageXiangqiTool(tool: ManageXiangqiTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("manage_gomoku")
    fun provideManageGomokuTool(tool: ManageGomokuTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("manage_chess")
    fun provideManageChessTool(tool: ManageChessTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("manage_decision_wheel")
    fun provideManageDecisionWheelTool(tool: ManageDecisionWheelTool): AgentTool = tool

    // ========== 浏览器操控工具 ==========

    @Provides
    @IntoMap
    @StringKey("browser_navigate")
    fun provideBrowserNavigateTool(tool: BrowserNavigateTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("browser_read_page")
    fun provideBrowserReadPageTool(tool: BrowserReadPageTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("browser_execute_js")
    fun provideBrowserExecuteJsTool(tool: BrowserExecuteJsTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("browser_screenshot")
    fun provideBrowserScreenshotTool(tool: BrowserScreenshotTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("browser_export_page")
    fun provideBrowserExportPageTool(tool: BrowserExportPageTool): AgentTool = tool

    // ========== AI 引擎/模型管理工具 ==========

    @Provides
    @IntoMap
    @StringKey("add_local_ai_engine")
    fun provideAddLocalAiEngineTool(tool: AddLocalAiEngineTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("add_local_ai_model")
    fun provideAddLocalAiModelTool(tool: AddLocalAiModelTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("switch_ai_model")
    fun provideSwitchAiModelTool(tool: SwitchAiModelTool): AgentTool = tool

    // ========== 记忆/技能隐式系统工具（visibleToUser = false，受全局+会话开关门控） ==========

    @Provides
    @IntoMap
    @StringKey("memory_write")
    fun provideMemoryWriteTool(tool: MemoryWriteTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("memory_get")
    fun provideMemoryGetTool(tool: MemoryGetTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("use_skill")
    fun provideUseSkillTool(tool: UseSkillTool): AgentTool = tool
}

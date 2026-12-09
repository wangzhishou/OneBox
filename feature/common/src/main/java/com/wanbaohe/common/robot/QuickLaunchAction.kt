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

package com.wanbaohe.common.robot

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as ToolboxR
import com.t8rin.imagetoolbox.core.resources.icons.ImageToText
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAgent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlessingWall
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraWatermark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCodeEditor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDocumentScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerCabinet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkdownEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdfTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePrompt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScanQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.wanbaohe.core.ui.utils.navigation.Screen

/**
 * 全局快捷入口统一配置表（单一数据源）：
 * - 底栏「新建」浮动面板（`AddMenuFloatingPanel`）与悬浮助手「放风筝」快捷菜单（[AssistantKiteQuickMenuStage]）
 *   共享同一份全量 [allEntries]（20 项），放风筝额外追加助手自身控制项（换肤 / 收起）；
 * - 跨 App 系统悬浮窗与 `RootComponent.handleDeeplinks` 复用 [actionKey] 与 [execute] 完成路由。
 */
enum class QuickLaunchAction(
    val actionKey: String,
    val icon: ImageVector,
    @param:StringRes val labelRes: Int,
) {
    NOTEBOOK(
        actionKey = "note",
        icon = Icons.Outlined.LineNote,
        labelRes = CoreR.string.nav_notebook,
    ),
    TODO(
        actionKey = "todo",
        icon = Icons.Outlined.LineSchedule,
        labelRes = CoreR.string.nav_todo_list,
    ),
    DOCUMENT_SCANNER(
        actionKey = "document_scanner",
        icon = Icons.Outlined.LineDocumentScanner,
        labelRes = ToolboxR.string.document_scanner,
    ),
    ON_DEVICE_OCR(
        actionKey = "on_device_ocr",
        icon = Icons.Outlined.ImageToText,
        labelRes = CoreR.string.on_device_ocr,
    ),
    TRANSLATOR(
        actionKey = "translate",
        icon = Icons.Rounded.Language,
        labelRes = CoreR.string.translator,
    ),
    PDF_TOOLS(
        actionKey = "pdf_tools",
        icon = Icons.Outlined.LinePdfTools,
        labelRes = ToolboxR.string.pdf_tools,
    ),
    SCAN_QR_CODE(
        actionKey = "scan",
        icon = Icons.Outlined.LineScanQrCode,
        labelRes = CoreR.string.nav_new_qr_code,
    ),
    HTML(
        actionKey = "html",
        icon = Icons.Outlined.LineCodeEditor,
        labelRes = CoreR.string.html_create,
    ),
    MARKDOWN(
        actionKey = "markdown",
        icon = Icons.Outlined.LineMarkdownEdit,
        labelRes = CoreR.string.markdown,
    ),
    PROMPT(
        actionKey = "prompt",
        icon = Icons.Outlined.LinePrompt,
        labelRes = CoreR.string.prompt_create,
    ),
    AI_CHAT(
        actionKey = "ai_chat",
        icon = Icons.Outlined.LineAiChat,
        labelRes = CoreR.string.nav_ai_app,
    ),
    CREATE_AI_AGENT(
        actionKey = "create_ai_agent",
        icon = Icons.Outlined.LineAgent,
        labelRes = CoreR.string.create_ai_agent_title,
    ),
    HABIT_TRACKER(
        actionKey = "habit_tracker",
        icon = Icons.Outlined.LineCheckCircleOutline,
        labelRes = CoreR.string.nav_check_in,
    ),
    IMAGE_CREATION(
        actionKey = "image_creation",
        icon = Icons.Outlined.LineMarkupLayers,
        labelRes = CoreR.string.nav_image_creation,
    ),
    CAMERA_WATERMARK(
        actionKey = "camera_watermark",
        icon = Icons.Outlined.LineCameraWatermark,
        labelRes = CoreR.string.camera_watermark,
    ),
    TEXT_CARD(
        actionKey = "text_card",
        icon = Icons.Outlined.LineTextCard,
        labelRes = CoreR.string.nav_text_card,
    ),
    HOUSEHOLD_ITEMS(
        actionKey = "household_items",
        icon = Icons.Outlined.LineDrawerCabinet,
        labelRes = CoreR.string.household_items,
    ),
    RECORD_CENTER(
        actionKey = "record_center",
        icon = Icons.Outlined.LineFavorite,
        labelRes = CoreR.string.record_center,
    ),
    BLESSING_WALL(
        actionKey = "blessing_wall",
        icon = Icons.Outlined.LineBlessingWall,
        labelRes = CoreR.string.nav_blessing,
    ),
    DAILY_WHISPER(
        actionKey = "daily_whisper",
        icon = Icons.Outlined.LineMagic,
        labelRes = CoreR.string.robot_quick_daily_whisper,
    );

    /** 解析目标页面路由；[AI_CHAT] 走全局 AI 聊天浮层故返回 null，由 [execute] 交由 `onOpenAiChat` 处理 */
    fun toScreen(): Screen? = when (this) {
        NOTEBOOK -> Screen.CreateNote()
        TODO -> Screen.MarkTodoRouter()
        DOCUMENT_SCANNER -> Screen.DocumentScanner
        ON_DEVICE_OCR -> Screen.OnDeviceOcr()
        TRANSLATOR -> Screen.Translator()
        PDF_TOOLS -> Screen.PdfTools()
        SCAN_QR_CODE -> Screen.ScanCode
        HTML -> Screen.CreateHtml()
        MARKDOWN -> Screen.MarkdownEditor()
        PROMPT -> Screen.EditPromptItem()
        AI_CHAT -> null
        CREATE_AI_AGENT -> Screen.CreateAIAgent()
        HABIT_TRACKER -> Screen.HabitTracker()
        IMAGE_CREATION -> Screen.MarkupLayers()
        CAMERA_WATERMARK -> Screen.CameraWatermark()
        TEXT_CARD -> Screen.TextCard()
        HOUSEHOLD_ITEMS -> Screen.HouseholdItems()
        RECORD_CENTER -> Screen.RecordCenter()
        BLESSING_WALL -> Screen.BlessingWall()
        DAILY_WHISPER -> Screen.DailyWhisper
    }

    /** 统一执行入口跳转（应用内新建面板、放风筝菜单与跨 App 悬浮窗回跳共享） */
    fun execute(
        onOpenAiChat: () -> Unit,
        onNavigate: (Screen) -> Unit,
    ) {
        val screen = toScreen()
        if (screen != null) {
            onNavigate(screen)
        } else {
            onOpenAiChat()
        }
    }

    companion object {
        /** 全局全量 20 项快捷入口（新建面板 5×4 与放风筝菜单完全同步复用） */
        val allEntries: List<QuickLaunchAction> = entries

        private val byActionKey: Map<String, QuickLaunchAction> = entries.associateBy { it.actionKey }

        fun fromActionKey(key: String?): QuickLaunchAction? = key?.let(byActionKey::get)
    }
}

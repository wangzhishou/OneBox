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

package com.t8rin.modalsheet

import android.view.View

/**
 * 标记挂载在 `Activity.window.decorView` 上的浮层角色，供 UI 自动化截图与事件分发
 * 精准区分「AI 壳层浮层（需穿透/跳过）」与「底层业务弹窗（需保留可见与可交互）」。
 */
object PopupOverlayRoles {
    /** 全局 AI 聊天底部浮层（AIChatModalBottomSheet） */
    const val AI_CHAT: String = "ai_chat"

    /** AI 工具确认/问询弹窗（AIGlobalActionOverlay） */
    const val AI_CONFIRMATION: String = "ai_confirmation"

    /** UI 自动化运行时的状态胶囊 / 点击指示圈等辅助 HUD */
    const val AI_AUTOMATION_HUD: String = "ai_automation_hud"

    /** Compose Semantics testTag：标记整棵子树（如应用内悬浮机器人、自动化胶囊）在语义提取时跳过 */
    const val AUTOMATION_IGNORE_SEMANTICS_TAG: String = "onebox_automation_ignore_subtree"

    val AI_SHELL_ROLES: Set<String> = setOf(
        AI_CHAT,
        AI_CONFIRMATION,
        AI_AUTOMATION_HUD,
    )

    fun tagView(view: View, role: String?) {
        view.setTag(R.id.automation_overlay_role_tag, role)
    }

    fun getRole(view: View): String? =
        view.getTag(R.id.automation_overlay_role_tag) as? String

    fun isAiShellOverlay(view: View): Boolean = getRole(view) in AI_SHELL_ROLES
}

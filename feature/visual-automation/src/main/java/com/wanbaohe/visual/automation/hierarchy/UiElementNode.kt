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

package com.wanbaohe.visual.automation.hierarchy

import android.graphics.Rect

enum class UiElementSource {
    COMPOSE,
    VIEW,
    WEB_DOM,
}

enum class UiElementKind {
    BUTTON,
    INPUT,
    LINK,
    TOGGLE,
    SCROLLABLE,
    CLICKABLE,
}

/**
 * 底层界面上的一个可交互元素节点（窗口像素坐标系）。
 *
 * @property id 1-based Set-of-Mark 编号，同时画在截图上并在工具文本结果中列出
 * @property boundsInWindow 元素在宿主 Activity 窗口中的像素矩形
 * @property cropRelativeCenterX 相对于本次截图裁剪区域左上角的中心 X
 * @property cropRelativeCenterY 相对于本次截图裁剪区域左上角的中心 Y
 */
data class UiElementNode(
    val id: Int,
    val kind: UiElementKind,
    val source: UiElementSource,
    val label: String,
    val boundsInWindow: Rect,
    val cropRelativeBounds: Rect,
    val isEditable: Boolean = false,
    val isSelected: Boolean? = null,
    val isEnabled: Boolean = true,
) {
    val windowCenterX: Int get() = boundsInWindow.centerX()
    val windowCenterY: Int get() = boundsInWindow.centerY()
    val cropRelativeCenterX: Int get() = cropRelativeBounds.centerX()
    val cropRelativeCenterY: Int get() = cropRelativeBounds.centerY()

    fun toCompactPromptLine(): String {
        val roleTag = when (kind) {
            UiElementKind.BUTTON -> "btn"
            UiElementKind.INPUT -> "input"
            UiElementKind.LINK -> "link"
            UiElementKind.TOGGLE -> "toggle"
            UiElementKind.SCROLLABLE -> "scroll"
            UiElementKind.CLICKABLE -> "tap"
        }
        val stateSuffix = buildString {
            if (isSelected == true) append(" [selected]")
            if (!isEnabled) append(" [disabled]")
        }
        val safeLabel = label.replace('\n', ' ').replace(Regex("\\s+"), " ").trim().take(48)
        return "[$id] $roleTag \"$safeLabel\" (${cropRelativeCenterX},${cropRelativeCenterY})$stateSuffix"
    }
}

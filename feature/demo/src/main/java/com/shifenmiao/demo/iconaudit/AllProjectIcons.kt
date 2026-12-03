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

package com.shifenmiao.demo.iconaudit

import androidx.compose.ui.graphics.vector.ImageVector
import com.wanbaohe.base.ui.icon.IconRegistry

/**
 * 项目全量图标列表（名称 → ImageVector），供规范审查工具遍历。
 *
 * 直接复用 [IconRegistry] 的注册表：appIcons + materialIcons 合并后的所有 key。
 * 新增图标只要注册进 ImageVectorMap，这里会自动覆盖，无需手动维护。
 *
 * 用 lazy 惰性解析：ImageVector 的构建有开销，只在真正打开审查页时才解析全部。
 */
object AllProjectIcons {
    val icons: List<Pair<String, ImageVector>> by lazy {
        IconRegistry.allKeys.mapNotNull { key ->
            IconRegistry.resolve(key)?.let { key to it }
        }
    }
}

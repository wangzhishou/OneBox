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

package com.wanbaohe.app.hub

/**
 * 个人资产中心（收藏 / 最近）双宿承载形态：
 * - [HOME_TAB]：嵌入首页 HorizontalPager，不带顶栏，自然承接首页门厅 NestedScroll 与统一命令条；
 * - [STANDALONE_SCREEN]：从个人中心或 DeepLink 推入独立页，套标准 [BaseScreen] 顶栏与页内检索。
 */
enum class HubHostMode {
    HOME_TAB,
    STANDALONE_SCREEN,
}

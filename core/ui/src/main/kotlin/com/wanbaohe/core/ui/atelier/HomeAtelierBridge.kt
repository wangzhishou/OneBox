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

package com.wanbaohe.core.ui.atelier

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Pad 横屏专属跨栏协同：将首页卡片上下文（工具/提示词/笔记）一键注入右侧常驻 AI 助手栏。
 * 非横屏或当前页不展示助手栏时为 null。
 */
val LocalLandscapeAssistantSend = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Pad 横屏右侧 AI 助手栏的一键展开/收拢回调。 */
val LocalLandscapeAssistantToggle = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Pad 横屏右侧 AI 助手栏当前是否处于展开态。 */
val LocalLandscapeAssistantExpanded = compositionLocalOf { false }

/**
 * 浏览器一级 Tab 沉浸滚动联动：网页向下滚动时通知主壳层平滑收起 App 悬浮底栏，
 * 上滑、回到起始页或切离 Tab 时立即恢复，实现「零双重底栏 + 全屏网页阅读」。
 */
val LocalBrowserImmersiveChrome = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }

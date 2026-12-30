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
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.ui.review

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 好评引导弹层的 UI 事件宿主,foss 与国内 6 渠道共用。
 *
 * google 渠道的评分层由 Play 自己托管(半屏、不离开 App),不需要 Compose 侧配合;
 * foss 与国内 6 渠道没有 GMS,只能由 App 自己弹一个对话框,于是用这个宿主把"该弹了"这件事
 * 从 [InAppReviewPromptCore] 传到根 Composable。
 *
 * 用法:渠道实现调 [show],根 Composable(feature:app 的 GithubReviewDialogHost)读
 * [visible] 决定是否渲染;用户关闭时调 [dismiss],确认前往评分/点星时调 [confirm]。
 *
 * 线程约束:只在主线程读写——[show] 由 AppActivity 的 lifecycleScope 调用,
 * [dismiss] 来自 Compose 点击回调,都天然满足。
 */
object ReviewPromptUiHost {

    private var visibleState by mutableStateOf(false)
    private var onConfirmed: (() -> Unit)? = null

    /** 当前是否应当显示好评引导层 */
    val visible: Boolean get() = visibleState

    fun show(onConfirm: (() -> Unit)? = null) {
        onConfirmed = onConfirm
        visibleState = true
    }

    /** 用户主动点击确认前往评价/点星后收起弹层并触发回调(如标记永久不再弹出) */
    fun confirm() {
        visibleState = false
        val callback = onConfirmed
        onConfirmed = null
        callback?.invoke()
    }

    fun dismiss() {
        visibleState = false
        onConfirmed = null
    }
}

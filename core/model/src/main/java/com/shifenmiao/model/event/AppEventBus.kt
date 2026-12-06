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

package com.shifenmiao.model.event

import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.auth.RequestAuthorizationCodeEvent
import com.shifenmiao.model.login.LoginEvent
import com.shifenmiao.model.points.ConsumePointsEvent
import com.shifenmiao.model.points.RewardPointsEvent
import com.shifenmiao.model.user.event.BindPhoneEvent
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.model.wechat.event.WechatEvent
import com.wanbaohe.core.model.user.RefreshUserEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * 启动链路单点埋点事件。供 analytics / 调试 overlay 订阅。
 */
data class StartupTraceMarkEvent(
    val stage: String,
    val totalMs: Long,
    val deltaMs: Long,
)

/**
 * 全局事件总线，替代 EventBus 库。
 *
 * 使用 MutableSharedFlow 实现，优势：
 * - 无反射扫描开销（register 0ms vs EventBus ~2-3ms）
 * - 类型安全（编译时检查）
 * - 自动取消（配合 CoroutineScope 生命周期管理）
 * - 移除 greenrobot EventBus 库依赖
 */
object AppEventBus {

    private val _wechatEvents = MutableSharedFlow<WechatEvent>(extraBufferCapacity = 8)
    val wechatEvents = _wechatEvents.asSharedFlow()
    fun emit(event: WechatEvent) = _wechatEvents.tryEmit(event)

    // 微信登录回调专用：replay=1 保证 LoginComponent (lazy) 创建后能收到
    // 从 WXEntryActivity 发出的、在 LoginComponent 初始化之前就已 emit 的事件
    private val _wechatLoginEvents = MutableSharedFlow<WechatEvent>(
        replay = 1,
        extraBufferCapacity = 4
    )
    val wechatLoginEvents = _wechatLoginEvents.asSharedFlow()
    fun emitWechatLogin(event: WechatEvent) = _wechatLoginEvents.tryEmit(event)

    private val _loginEvents = MutableSharedFlow<LoginEvent>(extraBufferCapacity = 4)
    val loginEvents = _loginEvents.asSharedFlow()
    fun emit(event: LoginEvent) = _loginEvents.tryEmit(event)

    private val _consumePointsEvents = MutableSharedFlow<ConsumePointsEvent>(extraBufferCapacity = 4)
    val consumePointsEvents = _consumePointsEvents.asSharedFlow()
    fun emit(event: ConsumePointsEvent) = _consumePointsEvents.tryEmit(event)

    private val _rewardPointsEvents = MutableSharedFlow<RewardPointsEvent>(extraBufferCapacity = 4)
    val rewardPointsEvents = _rewardPointsEvents.asSharedFlow()
    fun emit(event: RewardPointsEvent) = _rewardPointsEvents.tryEmit(event)

    private val _refreshUserEvents = MutableSharedFlow<RefreshUserEvent>(extraBufferCapacity = 4)
    val refreshUserEvents = _refreshUserEvents.asSharedFlow()
    fun emit(event: RefreshUserEvent) = _refreshUserEvents.tryEmit(event)
    private val _permissionEvents = MutableSharedFlow<RequestPermissionEvent>(extraBufferCapacity = 4)
    val permissionEvents = _permissionEvents.asSharedFlow()
    fun emit(event: RequestPermissionEvent) = _permissionEvents.tryEmit(event)

    private val _agreePrivacyPolicyEvents = MutableSharedFlow<AgreePrivacyPolicyEvent>(extraBufferCapacity = 2)
    val agreePrivacyPolicyEvents = _agreePrivacyPolicyEvents.asSharedFlow()
    fun emit(event: AgreePrivacyPolicyEvent) = _agreePrivacyPolicyEvents.tryEmit(event)

    private val _mainClickEvents = MutableSharedFlow<MainClickEvent>(extraBufferCapacity = 4)
    val mainClickEvents = _mainClickEvents.asSharedFlow()
    fun emit(event: MainClickEvent) = _mainClickEvents.tryEmit(event)

    private val _bindPhoneEvents = MutableSharedFlow<BindPhoneEvent>(extraBufferCapacity = 4)
    val bindPhoneEvents = _bindPhoneEvents.asSharedFlow()
    fun emit(event: BindPhoneEvent) = _bindPhoneEvents.tryEmit(event)

    private val _verifyContactEvents = MutableSharedFlow<VerifyContactEvent>(extraBufferCapacity = 4)
    val verifyContactEvents = _verifyContactEvents.asSharedFlow()
    fun emit(event: VerifyContactEvent) = _verifyContactEvents.tryEmit(event)

    private val _editorResultEvents = MutableSharedFlow<EditorResultEvent>(extraBufferCapacity = 4)
    val editorResultEvents = _editorResultEvents.asSharedFlow()
    fun emit(event: EditorResultEvent) = _editorResultEvents.tryEmit(event)

    /** 网址收藏写入 / 删除：常驻返回栈的浏览器收藏查看器据此重载快照。 */
    private val _bookmarkChangedEvents = MutableSharedFlow<BookmarkChangedEvent>(extraBufferCapacity = 8)
    val bookmarkChangedEvents = _bookmarkChangedEvents.asSharedFlow()
    fun emit(event: BookmarkChangedEvent) = _bookmarkChangedEvents.tryEmit(event)

    private val _startupTraceMarks = MutableSharedFlow<StartupTraceMarkEvent>(extraBufferCapacity = 64)
    val startupTraceMarks = _startupTraceMarks.asSharedFlow()
    fun emitStartupTraceMark(event: StartupTraceMarkEvent) = _startupTraceMarks.tryEmit(event)

    private val _requestAuthorizationCodeEvents = MutableSharedFlow<RequestAuthorizationCodeEvent>(extraBufferCapacity = 4)
    val requestAuthorizationCodeEvents = _requestAuthorizationCodeEvents.asSharedFlow()
    fun emit(event: RequestAuthorizationCodeEvent) = _requestAuthorizationCodeEvents.tryEmit(event)
}

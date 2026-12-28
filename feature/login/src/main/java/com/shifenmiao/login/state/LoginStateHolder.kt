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

package com.shifenmiao.login.state

import com.shifenmiao.model.login.LoginMethod
import com.shifenmiao.model.login.LoginState
import com.shifenmiao.model.user.Login
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.remote.AnalyticsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 资料/积分更新请求守卫: 绑定发起时的登录代数、目标账号与全局单调序号,
 * 在写入全局 TokenStorage / LoginState 之前拦住切号、登出或慢响应乱序覆盖。
 */
data class ProfileRefreshGuard(
    val authGeneration: Long,
    val userId: Int,
    val seq: Long,
)

enum class ProfileUpdateResult {
    /** 同账号且序号最新: 已安全写入 TokenStorage 与 LoginState */
    APPLIED,
    /** 同账号但已被更新的响应覆盖: 未回写旧数据到 TokenStorage */
    IGNORED_STALE_SEQ,
    /** 账号已切换、已登出或响应归属不匹配: 拒绝写入 TokenStorage */
    REJECTED_ACCOUNT_CHANGED,
}

/**
 * 轻量级登录状态持有者，@Singleton 生命周期。
 *
 * 启动时从 TokenStorage（MMKV）同步读取登录状态，无需 LoginComponent 初始化。
 * LoginComponent 创建后通过此类读写状态，保持单一数据源。
 */
@Singleton
class LoginStateHolder @Inject constructor(
    private val analyticsManager: AnalyticsManager
) {

    private val _loginState = MutableStateFlow(restoreInitialLoginState())
    val loginState: StateFlow<LoginState> = _loginState.asStateFlow()

    private val _registrationState = MutableStateFlow(RegistrationState())
    val registrationState: StateFlow<RegistrationState> = _registrationState.asStateFlow()
    private val registrationInFlight = AtomicBoolean(false)

    private val stateLock = Any()
    private var authGeneration = 0L
    private val profileRefreshSeq = AtomicLong(0L)
    private var lastAppliedRefreshSeq = 0L

    /** 已经处理过的微信授权 code（code 一次性，replay 时用于去重） */
    private val handledWechatCodes: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf())

    init {
        val current = _loginState.value
        if (current.isRestored) {
            if (current.isLogin) {
                CoroutineScope(Dispatchers.IO).launch {
                    syncAnalyticsUserProperties(
                        vipLevel = current.vipLevel,
                        isWechat = current.isWechat
                    )
                }
            }
        } else {
            CoroutineScope(Dispatchers.IO).launch {
                val restored = restoreInitialLoginState(fallbackRestored = true)
                synchronized(stateLock) {
                    if (!_loginState.value.isRestored) {
                        _loginState.value = restored
                    }
                }
                if (restored.isLogin) {
                    syncAnalyticsUserProperties(
                        vipLevel = restored.vipLevel,
                        isWechat = restored.isWechat
                    )
                }
            }
        }
    }

    /**
     * 冷启动首帧同步从 MMKV（mmap 内存映射，耗时 <0.1ms）恢复登录与会员/充值字段，
     * 消除异步 IO 恢复窗口期内付费用户被误判为免费用户的竞态；若 MMKV 尚未就绪则标记未恢复交由 IO 兜底。
     */
    private fun restoreInitialLoginState(fallbackRestored: Boolean = false): LoginState {
        val loginInfo = runCatching { TokenStorage.getLoginInfoFromLocalStorage() }.getOrElse {
            return LoginState(isRestored = fallbackRestored)
        }
        if (loginInfo?.jwt?.isNotEmpty() == true) {
            val user = loginInfo.user
            return LoginState(
                jwt = loginInfo.jwt,
                isLogin = true,
                userId = user.id,
                username = user.username ?: "",
                nickname = user.nickname ?: "",
                avatar = user.avatar,
                emailOrMobile = user.email ?: "",
                points = user.points ?: 0,
                invitationCode = user.invitationCode ?: "",
                phone = user.phone ?: "",
                isWechat = user.openid?.isNotEmpty() ?: false,
                vipLevel = user.vipLevel ?: 0,
                totalRechargeAmount = user.totalRechargeAmount ?: 0.0,
                confirmed = user.confirmed,
                isRestored = true,
            )
        }
        return LoginState(isRestored = true)
    }

    /** 为一次静默资料刷新 (/user/me) 签发守卫; 未登录时 userId=0 后续必然被拒绝写入。 */
    fun nextProfileRefreshGuard(): ProfileRefreshGuard = synchronized(stateLock) {
        val activeUserId = _loginState.value.takeIf { it.isLogin && it.userId > 0 }?.userId
            ?: TokenStorage.getLoginInfo()?.user?.id?.takeIf { it > 0 }
            ?: 0
        ProfileRefreshGuard(
            authGeneration = authGeneration,
            userId = activeUserId,
            seq = profileRefreshSeq.incrementAndGet(),
        )
    }

    /**
     * 应用非登录回包 (发奖 / 扣分 / /user/me / 支付 / 邀请 / 改昵称 / 绑邮箱等):
     * 1. 在写入 TokenStorage 之前强校验登录代数、当前在线账号与单调序号, 绝不允许借非登录回包切号或用旧响应覆盖最新余额;
     * 2. 不触发 analytics "login" 事件, 避免轮询/发奖制造虚假登录统计。
     */
    fun applyProfileRefresh(login: Login, guard: ProfileRefreshGuard): ProfileUpdateResult = synchronized(stateLock) {
        if (guard.userId <= 0 || guard.authGeneration != authGeneration) {
            return@synchronized ProfileUpdateResult.REJECTED_ACCOUNT_CHANGED
        }
        if (login.user.id != guard.userId) {
            return@synchronized ProfileUpdateResult.REJECTED_ACCOUNT_CHANGED
        }
        val currentTokenUserId = TokenStorage.getLoginInfo()?.user?.id ?: 0
        if (currentTokenUserId != guard.userId) {
            return@synchronized ProfileUpdateResult.REJECTED_ACCOUNT_CHANGED
        }
        if (guard.seq <= lastAppliedRefreshSeq) {
            return@synchronized ProfileUpdateResult.IGNORED_STALE_SEQ
        }

        lastAppliedRefreshSeq = guard.seq
        TokenStorage.saveTokenToLocalStorage(login)
        val user = login.user
        _loginState.value = _loginState.value.copy(
            jwt = login.jwt,
            isLogin = true,
            userId = user.id,
            username = user.username ?: "",
            nickname = user.nickname ?: "",
            avatar = user.avatar,
            emailOrMobile = user.email ?: "",
            points = user.points ?: 0,
            invitationCode = user.invitationCode ?: "",
            phone = user.phone ?: "",
            isWechat = user.openid?.isNotEmpty() ?: false,
            vipLevel = user.vipLevel ?: 0,
            totalRechargeAmount = user.totalRechargeAmount ?: 0.0,
            confirmed = user.confirmed,
            isRestored = true,
        )
        syncAnalyticsUserProperties(
            vipLevel = user.vipLevel ?: 0,
            isWechat = user.openid?.isNotEmpty() ?: false,
        )
        ProfileUpdateResult.APPLIED
    }

    /** 仅限真实登录/注册成功流程调用: 推进登录代数并重置资料更新序号, 写入新账号登录态。 */
    fun updateLoginState(login: Login) {
        synchronized(stateLock) {
            authGeneration += 1
            lastAppliedRefreshSeq = 0L
            TokenStorage.saveTokenToLocalStorage(login)
            val user = login.user
            _loginState.value = _loginState.value.copy(
                jwt = login.jwt,
                isLogin = true,
                showLogin = false,
                userId = user.id,
                username = user.username ?: "",
                nickname = user.nickname ?: "",
                avatar = user.avatar,
                emailOrMobile = user.email ?: "",
                points = user.points ?: 0,
                invitationCode = user.invitationCode ?: "",
                phone = user.phone ?: "",
                isWechat = user.openid?.isNotEmpty() ?: false,
                vipLevel = user.vipLevel ?: 0,
                totalRechargeAmount = user.totalRechargeAmount ?: 0.0,
                confirmed = user.confirmed,
                isRestored = true,
                captchaRequired = false,
                captchaToken = "",
                captchaImageBase64 = null,
                captchaCode = "",
                isCaptchaLoading = false,
            )
            val isWechat = user.openid?.isNotEmpty() ?: false
            analyticsManager.logEvent(
                "login",
                mapOf("method" to if (isWechat) "wechat" else "account")
            )
            syncAnalyticsUserProperties(
                vipLevel = user.vipLevel ?: 0,
                isWechat = isWechat
            )
        }
    }

    fun clearLoginState() {
        synchronized(stateLock) {
            authGeneration += 1
            lastAppliedRefreshSeq = 0L
            TokenStorage.clearLoginInfo()
            _loginState.value = LoginState(isRestored = true)
            analyticsManager.setUserProperty("vip_level", "0")
            analyticsManager.setUserProperty("login_method", null)
        }
    }

    /** 登录/登出/本地恢复时同步 GA 用户属性(国内渠道为 no-op) */
    private fun syncAnalyticsUserProperties(vipLevel: Int, isWechat: Boolean) {
        analyticsManager.setUserProperty("vip_level", vipLevel.toString())
        analyticsManager.setUserProperty(
            "login_method",
            if (isWechat) "wechat" else "account"
        )
    }

    fun updatePoints(points: Int) {
        _loginState.update { it.copy(points = points) }
    }

    fun showLoginModal() {
        // 重新打开登录框时复位已中断的 loading；仍在执行的注册请求要继续保留状态。
        _loginState.update {
            it.copy(
                showLogin = true,
                loggingInMethod = if (registrationInFlight.get()) LoginMethod.REGISTER else null,
                isAwaitingWechatAuth = false,
            )
        }
    }

    fun hideLoginModal() {
        _loginState.update {
            it.copy(
                showLogin = false,
                loggingInMethod = if (registrationInFlight.get()) LoginMethod.REGISTER else null,
                isAwaitingWechatAuth = false,
            )
        }
    }

    fun showBindPhone() {
        _loginState.update { it.copy(showBind = true) }
    }

    fun hideBindPhone() {
        _loginState.update { it.copy(showBind = false) }
    }

    /** 开始一次登录请求；同时只允许一种登录方式在跑，避免并发登录互相覆盖用户态 */
    fun startLogin(method: LoginMethod) {
        _loginState.update {
            it.copy(
                loggingInMethod = method,
                isAwaitingWechatAuth = method == LoginMethod.WECHAT,
            )
        }
    }

    fun tryStartRegistration(): Boolean {
        if (!registrationInFlight.compareAndSet(false, true)) return false
        _registrationState.update { it.copy(isSubmitting = true) }
        return true
    }

    fun finishRegistration() {
        registrationInFlight.set(false)
        _registrationState.update { it.copy(isSubmitting = false) }
    }

    fun updateRegistrationState(block: (RegistrationState) -> RegistrationState) {
        _registrationState.update(block)
    }

    fun resetRegistration() {
        if (!registrationInFlight.get()) {
            _registrationState.value = RegistrationState()
        }
    }

    /** 结束登录请求（成功/失败/取消/超时都要走到这里） */
    fun finishLogin() {
        _loginState.update {
            it.copy(
                loggingInMethod = null,
                isAwaitingWechatAuth = false,
            )
        }
    }

    /** 已经收到微信回传的授权结果，不再等微信客户端；后续若还要请求后端，loading 继续保留 */
    fun finishWechatAuthWait() {
        _loginState.update { it.copy(isAwaitingWechatAuth = false) }
    }

    /**
     * 微信授权 code 一次性：同一 code 只处理一次。
     * SharedFlow 带 replay，Activity/Component 重建后旧事件会被重放，
     * 如果不拦住就会拿过期 code 再请求一次，用户看到莫名其妙的「登录失败」。
     */
    fun markWechatCodeHandled(code: String): Boolean = handledWechatCodes.add(code)

    fun updateLoginStyle(style: com.shifenmiao.model.login.LoginStyle) {
        _loginState.update { it.copy(loginStyle = style) }
    }

    fun update(block: (LoginState) -> LoginState) {
        _loginState.update(block)
    }
}

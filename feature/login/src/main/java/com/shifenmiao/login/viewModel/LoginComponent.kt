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

package com.shifenmiao.login.viewModel

import android.util.Log
import androidx.compose.runtime.mutableStateOf
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.instancekeeper.InstanceKeeper
import com.arkivanov.essenty.instancekeeper.getOrCreate
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.core.R
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.login.state.LoginStateHolder
import com.shifenmiao.login.state.ProfileRefreshGuard
import com.shifenmiao.login.state.ProfileUpdateResult
import com.shifenmiao.model.login.LoginChannelConfig
import com.shifenmiao.model.login.ErrorState
import com.shifenmiao.model.login.LoginErrorState
import com.shifenmiao.model.login.LoginMethod
import com.shifenmiao.model.login.LoginState
import com.shifenmiao.model.login.LoginStyle
import com.shifenmiao.model.login.LoginType
import com.shifenmiao.login.state.LoginUiEvent
import com.shifenmiao.login.state.RegistrationErrorState
import com.shifenmiao.login.state.RegistrationState
import com.shifenmiao.login.state.RegistrationUiEvent
import com.shifenmiao.login.state.codeEmptyErrorState
import com.shifenmiao.login.state.codeIsDigitErrorState
import com.shifenmiao.login.state.codeLengthErrorState
import com.shifenmiao.login.state.captchaEmptyErrorState
import com.shifenmiao.login.state.captchaInvalidErrorState
import com.shifenmiao.login.state.confirmPasswordEmptyErrorState
import com.shifenmiao.login.state.emailEmptyErrorState
import com.shifenmiao.login.state.emailOrMobileEmptyErrorState
import com.shifenmiao.login.state.emailOrUsernameAlreadyTakenErrorState
import com.shifenmiao.login.state.passwordEmptyErrorState
import com.shifenmiao.login.state.passwordMismatchErrorState
import com.shifenmiao.login.state.userNameEmptyErrorState
import com.shifenmiao.model.common.Status
import com.shifenmiao.model.login.LoginEvent
import com.shifenmiao.model.pay.alipay.AlipayResult
import com.shifenmiao.model.pay.google.GooglePayVerifyRequest
import com.shifenmiao.model.pay.wechat.WechatPayQueryRequest
import com.shifenmiao.model.pay.wechat.WechatPayResult
import com.shifenmiao.model.points.ConsumePointsEvent
import com.wanbaohe.common.points.GamePointsManager
import com.shifenmiao.model.points.RewardPointsEvent
import com.wanbaohe.core.model.user.RefreshUserEvent
import com.shifenmiao.model.user.CaptchaResponse
import com.shifenmiao.model.user.Login
import com.shifenmiao.model.user.LoginRequest
import com.shifenmiao.model.user.RegisterRequest
import com.shifenmiao.model.user.SMSRequest
import com.shifenmiao.model.user.UserInviteRequest
import com.shifenmiao.model.user.VerifyCodeRequest
import com.shifenmiao.model.user.ForgotPasswordRequest
import com.shifenmiao.model.user.GoogleLoginRequest
import com.shifenmiao.model.user.ResetPasswordRequest
import com.shifenmiao.model.user.UpdateNicknameRequest
import com.shifenmiao.model.user.ChangePasswordRequest
import com.shifenmiao.model.user.SendBindEmailCodeRequest
import com.shifenmiao.model.user.BindEmailRequest
import com.shifenmiao.model.user.ConfirmEmailRequest
import com.shifenmiao.model.user.WechatLoginRequest
import com.shifenmiao.model.user.event.BindPhoneEvent
import com.shifenmiao.login.state.ForgotPasswordState
import com.shifenmiao.login.state.ForgotPasswordUiEvent
import com.shifenmiao.login.state.forgotPasswordCodeEmptyErrorState
import com.shifenmiao.login.state.forgotPasswordConfirmPasswordMismatchErrorState
import com.shifenmiao.login.state.forgotPasswordEmailEmptyErrorState
import com.shifenmiao.login.state.forgotPasswordNewPasswordEmptyErrorState
import com.shifenmiao.model.wechat.Wechat
import com.shifenmiao.model.wechat.common.WechatProtocol
import com.shifenmiao.model.wechat.event.WechatEvent
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.network.utils.NetworkUtils
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.logger.makeLog
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import retrofit2.Response
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.t8rin.imagetoolbox.core.utils.appContext
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicLong

private const val MAX_USERNAME_RETRY = 3
private const val DEFAULT_USERNAME_PREFIX = "user"
private const val CAPTCHA_REQUIRED = "CAPTCHA_REQUIRED"
private const val CAPTCHA_INVALID = "CAPTCHA_INVALID"

/** 拉起微信后等授权回调的上限：超时基本可以认定微信不会回话了，直接复位 loading */
private const val WECHAT_AUTH_CALLBACK_TIMEOUT_MS = 90_000L

/** 从微信回到前台后，留给授权回调到达的宽限时间（正常情况回调先于 resume 到达） */
private const val WECHAT_RESUME_CALLBACK_GRACE_MS = 1_500L

/**
 * 用于在 Activity 重建时保持登录回调的 Holder
 */
private class LoginCallbackHolder : InstanceKeeper.Instance {
    private var _onSuccessHandle: (Response<Login>) -> Unit = {}
    private var _onFailHandle: (Response<Login>) -> Unit = {}
    private var callbackConsumed = java.util.concurrent.atomic.AtomicBoolean(false)
    var bindPhoneEvent: BindPhoneEvent = BindPhoneEvent()

    var onSuccessHandle: (Response<Login>) -> Unit
        get() = _onSuccessHandle
        set(value) {
            _onSuccessHandle = value
            callbackConsumed.set(false) // 设置新回调时重置消费状态
        }

    var onFailHandle: (Response<Login>) -> Unit
        get() = _onFailHandle
        set(value) {
            _onFailHandle = value
            callbackConsumed.set(false) // 设置新回调时重置消费状态
        }

    /**
     * 执行成功回调，确保只执行一次
     */
    fun invokeSuccessOnce(response: Response<Login>) {
        if (callbackConsumed.compareAndSet(false, true)) {
            _onSuccessHandle(response)
            clearLoginHandle()
        }
    }

    /**
     * 执行失败回调，确保只执行一次
     */
    fun invokeFailOnce(response: Response<Login>) {
        if (callbackConsumed.compareAndSet(false, true)) {
            _onFailHandle(response)
            clearLoginHandle()
        }
    }

    fun clearLoginHandle() {
        _onSuccessHandle = {}
        _onFailHandle = {}
    }

    fun clearBindPhoneEvent() {
        bindPhoneEvent = BindPhoneEvent()
    }
}

/**
 * ViewModel for Login Screen
 */
class LoginComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    private val apiService: ApiService,
    private val loginStateHolder: LoginStateHolder,
    defaultDispatchersHolder: DispatchersHolder
) : BaseComponent(defaultDispatchersHolder, componentContext) {

    val loginState: StateFlow<LoginState> = loginStateHolder.loginState

    val registrationState: StateFlow<RegistrationState> = loginStateHolder.registrationState

    private fun updateRegistrationState(block: (RegistrationState) -> RegistrationState) {
        loginStateHolder.updateRegistrationState(block)
    }

    var forgotPasswordState = mutableStateOf(ForgotPasswordState())
        private set

    private var forgotPasswordTimerJob: kotlinx.coroutines.Job? = null
    private val captchaRequestGeneration = AtomicLong(0)

    /** 微信授权回调看门狗 */
    private var wechatAuthWatchdog: kotlinx.coroutines.Job? = null

    /** 从微信返回前台后的回调宽限计时 */
    private var wechatResumeRecoveryJob: kotlinx.coroutines.Job? = null

    // 使用 InstanceKeeper 保持回调，确保跳转第三方登录返回后回调不丢失
    private val callbackHolder: LoginCallbackHolder =
        instanceKeeper.getOrCreate("LoginCallbackHolder") { LoginCallbackHolder() }

    private var onSuccessHandle: (Response<Login>) -> Unit
        get() = callbackHolder.onSuccessHandle
        set(value) { callbackHolder.onSuccessHandle = value }

    private var onFailHandle: (Response<Login>) -> Unit
        get() = callbackHolder.onFailHandle
        set(value) { callbackHolder.onFailHandle = value }

    private var bindPhoneEvent: BindPhoneEvent
        get() = callbackHolder.bindPhoneEvent
        set(value) { callbackHolder.bindPhoneEvent = value }

    init {
        componentScope.launch {
            AppEventBus.wechatLoginEvents.collect { onWechatLoginEvent(it) }
        }
        componentScope.launch {
            AppEventBus.loginEvents.collect { onLoginEvent(it) }
        }
        componentScope.launch {
            AppEventBus.consumePointsEvents.collect { onConsumePointsEvent(it) }
        }
        componentScope.launch {
            AppEventBus.rewardPointsEvents.collect { onRewardPointsEvent(it) }
        }
        componentScope.launch {
            AppEventBus.refreshUserEvents.collect { onRefreshUserEvent(it) }
        }
        componentScope.launch {
            AppEventBus.bindPhoneEvents.collect { onBindPhoneEvent(it) }
        }
        // 启动后延迟一帧补同步上次未完成的游戏待扣积分（等 consumePointsEvents 订阅就绪）
        componentScope.launch {
            GamePointsManager.flushPending()
        }
    }

    fun onDestroy() {
        captchaRequestGeneration.incrementAndGet()
        wechatAuthWatchdog?.cancel()
        wechatResumeRecoveryJob?.cancel()
        forgotPasswordTimerJob?.cancel()
        clearLoginHandle()
        clearBindPhoneEvent()
    }

    private fun resetLoginCaptchaState() {
        captchaRequestGeneration.incrementAndGet()
        loginStateHolder.update {
            it.copy(
                captchaRequired = false,
                captchaToken = "",
                captchaImageBase64 = null,
                captchaCode = "",
                isCaptchaLoading = false,
                errorState = it.errorState.copy(captchaErrorState = ErrorState()),
            )
        }
    }

    private fun resetRegistrationCaptchaState() {
        captchaRequestGeneration.incrementAndGet()
        updateRegistrationState {
            it.copy(
                captchaRequired = false,
                captchaToken = "",
                captchaImageBase64 = null,
                captchaCode = "",
                isCaptchaLoading = false,
                errorState = it.errorState.copy(captchaErrorState = ErrorState()),
            )
        }
    }

    fun onLoginMethodChanged() {
        resetLoginCaptchaState()
    }

    private suspend fun fetchCaptcha(onFailure: (String) -> Unit): CaptchaResponse? {
        var networkError: String? = null
        val response = NetworkUtils.safeApiCall(onError = { networkError = it }) {
            apiService.getCaptcha()
        }
        if (response == null) {
            onFailure(networkError ?: AppContext.getString(R.string.captcha_load_failed))
            return null
        }
        if (!response.isSuccessful) {
            NetworkUtils.handleErrorResponse(response, onFriendlyErrorTip = onFailure)
            return null
        }
        val captcha = response.body()
        if (captcha == null || captcha.captchaToken.isBlank() || captcha.captchaImage.isBlank()) {
            onFailure(AppContext.getString(R.string.captcha_load_failed))
            return null
        }
        return captcha
    }

    fun refreshLoginCaptcha() {
        if (loginState.value.isCaptchaLoading) return
        val requestGeneration = captchaRequestGeneration.incrementAndGet()
        loginStateHolder.update {
            it.copy(
                captchaRequired = true,
                captchaToken = "",
                captchaImageBase64 = null,
                captchaCode = "",
                isCaptchaLoading = true,
            )
        }
        componentScope.launch(defaultDispatcher) {
            val captcha = fetchCaptcha(ActionUtils::showError)
            loginStateHolder.update { state ->
                if (requestGeneration != captchaRequestGeneration.get() || !state.captchaRequired) {
                    return@update state
                }
                state.copy(
                    captchaToken = captcha?.captchaToken.orEmpty(),
                    captchaImageBase64 = captcha?.captchaImage,
                    isCaptchaLoading = false,
                )
            }
        }
    }

    fun refreshRegistrationCaptcha() {
        if (registrationState.value.isCaptchaLoading) return
        val requestGeneration = captchaRequestGeneration.incrementAndGet()
        updateRegistrationState {
            it.copy(
                captchaRequired = true,
                captchaToken = "",
                captchaImageBase64 = null,
                captchaCode = "",
                isCaptchaLoading = true,
            )
        }
        componentScope.launch(defaultDispatcher) {
            val captcha = fetchCaptcha(ActionUtils::showError)
            updateRegistrationState { state ->
                if (requestGeneration != captchaRequestGeneration.get() || !state.captchaRequired) {
                    return@updateRegistrationState state
                }
                state.copy(
                    captchaToken = captcha?.captchaToken.orEmpty(),
                    captchaImageBase64 = captcha?.captchaImage,
                    isCaptchaLoading = false,
                )
            }
        }
    }

    fun prepareSmsCaptcha() {
        if (loginState.value.captchaToken.isEmpty() && !loginState.value.isCaptchaLoading) {
            refreshLoginCaptcha()
        }
    }

    private fun handleLoginCaptchaError(code: String): Boolean {
        if (code != CAPTCHA_REQUIRED && code != CAPTCHA_INVALID) return false
        loginStateHolder.update {
            it.copy(
                captchaRequired = true,
                captchaToken = "",
                captchaImageBase64 = null,
                captchaCode = "",
                isCaptchaLoading = false,
                errorState = it.errorState.copy(
                    captchaErrorState = if (code == CAPTCHA_INVALID) {
                        captchaInvalidErrorState
                    } else {
                        captchaEmptyErrorState
                    }
                ),
            )
        }
        refreshLoginCaptcha()
        return true
    }

    private fun handleRegistrationCaptchaError(code: String): Boolean {
        if (code != CAPTCHA_REQUIRED && code != CAPTCHA_INVALID) return false
        updateRegistrationState {
            it.copy(
                captchaRequired = true,
                captchaToken = "",
                captchaImageBase64 = null,
                captchaCode = "",
                isCaptchaLoading = false,
                errorState = it.errorState.copy(
                    captchaErrorState = if (code == CAPTCHA_INVALID) {
                        captchaInvalidErrorState
                    } else {
                        captchaEmptyErrorState
                    }
                ),
            )
        }
        refreshRegistrationCaptcha()
        return true
    }

    /**
     * ErrCode	ERR_OK = 0(用户同意) ERR_AUTH_DENIED = -4（用户拒绝授权） ERR_USER_CANCEL = -2（用户取消）
     * code	用户换取 access_token 的 code，仅在 ErrCode 为 0 时有效
     * state 第三方程序发送时用来标识其请求的唯一性的标志，由第三方程序调用 sendReq 时传入，由微信终端回传，state 字符串长度不能超过 1K
     * lang	微信客户端当前语言
     * country	微信用户当前国家信息
     *
     * 原则：不管微信回的是同意、取消、拒绝还是未知错误，都必须把 loading 收掉，
     * 否则用户从微信回到 App 会看到一个一直转圈、所有控件都点不动的登录页。
     */
    fun onWechatLoginEvent(event: WechatEvent) {
        CoroutineScope(defaultDispatcher).launch {
            val resp = event.message
            if (resp.type != WechatProtocol.COMMAND_SENDAUTH) {
                makeLog { "Wechat login ignored, resp type: ${resp.type}" }
                return@launch
            }
            wechatAuthWatchdog?.cancel()
            loginStateHolder.finishWechatAuthWait()
            when (resp.errCode) {
                WechatProtocol.ERR_OK -> {
                    val code = resp.code
                    when {
                        code.isBlank() -> {
                            finishWechatLogin()
                            ActionUtils.showError(R.string.wechat_login_failed)
                        }
                        // code 一次性：同一条历史结果被 replay 时不再重复换登录态
                        loginStateHolder.markWechatCodeHandled(code) -> {
                            wechatLogin(
                                code,
                                onFail = { ActionUtils.showError(it) }
                            )
                        }
                        else -> {
                            makeLog { "Wechat login ignored, duplicated auth result" }
                            finishWechatLogin()
                        }
                    }
                }

                // 用户主动取消：静默回到登录页，不再弹错误打断
                WechatProtocol.ERR_USER_CANCEL -> finishWechatLogin()

                // 拒绝授权 / 其他错误：复位 loading 并给一句可理解的提示
                else -> {
                    finishWechatLogin()
                    ActionUtils.showError(R.string.wechat_login_failed)
                }
            }
        }
    }

    fun onLoginEvent(event: LoginEvent) {
        CoroutineScope(defaultDispatcher).launch {
            showLoginAndCallback(
                onSuccess = {
                    event.onSuccess(it)
                    clearLoginHandle()
                },
                onFail = {
                    event.onFailure(it)
                    clearLoginHandle()
                }
            )
        }
    }

    fun onBindPhoneEvent(event: BindPhoneEvent) {
        CoroutineScope(defaultDispatcher).launch {
            bindPhoneEvent.source = event.source
            bindPhoneEvent.onSuccess = {
                event.onSuccess()
                clearBindPhoneEvent()
            }
            bindPhoneEvent.onError = {
                event.onError(it)
                clearBindPhoneEvent()
            }
            showBindPhone()
        }
    }


    fun onConsumePointsEvent(consumePointsEvent: ConsumePointsEvent) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val consumePoints = consumePointsEvent.consumePoints
            val response = NetworkUtils.safeApiCall(
                onError = { consumePointsEvent.notifyFailure(null, it) }
            ) {
                apiService.consumePoints(consumePoints)
            }
            response?.let { resp ->
                responseHandle(
                    response = resp,
                    onSuccess = consumePointsEvent.onSuccess,
                    onFail = { msg -> consumePointsEvent.notifyFailure(resp.code(), msg) },
                    onlyUpdate = true,
                    updateGuard = guard,
                    invokeSuccessOnAccountChanged = true,
                )
            }
        }
    }

    fun onRewardPointsEvent(event: RewardPointsEvent) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val rewardPoints = event.rewardPoints
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    event.notifyFailure(null, "", errorMsg)
                }
            ) {
                apiService.rewardPoints(rewardPoints)
            }
            response?.let { resp ->
                if (resp.isSuccessful) {
                    responseHandle(
                        response = resp,
                        onSuccess = event.onSuccess,
                        onFail = { msg -> event.notifyFailure(resp.code(), "", msg) },
                        onlyUpdate = true,
                        updateGuard = guard,
                    )
                } else {
                    val errorResult = NetworkUtils.parseErrorResponse(resp)
                    NetworkUtils.handleErrorResult(
                        errorResult = errorResult,
                        onFriendlyErrorTip = { msg ->
                            event.notifyFailure(resp.code(), errorResult.code, msg)
                        },
                    )
                }
            }
        }
    }

    fun onRefreshUserEvent(event: RefreshUserEvent) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        if (guard.userId <= 0) {
            event.onFailure("not_logged_in")
            return
        }
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    event.onFailure(errorMsg)
                }
            ) {
                apiService.getCurrentUser()
            }
            response?.let { resp ->
                val body = resp.body()
                if (resp.isSuccessful && body != null && body.jwt.isNotEmpty()) {
                    // 先经全局守卫校验账号/代数/序号再落 TokenStorage, 防止切号或慢响应污染全局登录态
                    if (loginStateHolder.applyProfileRefresh(body, guard) == ProfileUpdateResult.APPLIED) {
                        event.onSuccess(body)
                    } else {
                        event.onFailure("stale_profile_refresh")
                    }
                } else {
                    NetworkUtils.handleErrorResponse(resp, onFriendlyErrorTip = event.onFailure)
                }
            }
        }
    }

    private fun clearBindPhoneEvent() {
        bindPhoneEvent = BindPhoneEvent()
    }

    private fun clearLoginHandle() {
        callbackHolder.clearLoginHandle()
    }

    private fun showLoginModal() {
        loginStateHolder.showLoginModal()
    }

    fun hideLoginModal() {
        loginStateHolder.hideLoginModal()
    }

    fun showRegistration() {
        resetLoginCaptchaState()
        resetRegistrationCaptchaState()
        loginStateHolder.updateLoginStyle(LoginStyle.REGISTRATION)
    }

    fun hideRegistration() {
        resetRegistrationCaptchaState()
        loginStateHolder.updateLoginStyle(LoginStyle.LOGIN)
    }

    fun showForgotPassword() {
        resetLoginCaptchaState()
        loginStateHolder.updateLoginStyle(LoginStyle.FORGOT)
    }

    fun hideForgotPassword() {
        forgotPasswordTimerJob?.cancel()
        forgotPasswordTimerJob = null
        forgotPasswordState.value = ForgotPasswordState()
        loginStateHolder.updateLoginStyle(LoginStyle.LOGIN)
    }

    private fun responseHandle(
        response: Response<Login>,
        onSuccess: (str: Response<Login>) -> Unit = { _ -> },
        onFail: (str: String) -> Unit = { _ -> },
        onlyUpdate: Boolean = false,
        updateGuard: ProfileRefreshGuard? = null,
        invokeSuccessOnAccountChanged: Boolean = false,
    ) {
        if (response.isSuccessful) {
            val loginResponse = response.body()
            if (loginResponse == null) {
                onFail(AppContext.getContext().getString(R.string.login_response_empty))
                callbackHolder.invokeFailOnce(response)
                if (!onlyUpdate) endLogin()
                return
            }
            if (loginResponse.jwt.isNotEmpty()) {
                if (onlyUpdate) {
                    // 非登录回包一律经全局守卫校验账号与序号: 绝不借积分/资料回包切号或用旧余额覆盖新余额
                    val result = updateGuard?.let { loginStateHolder.applyProfileRefresh(loginResponse, it) }
                        ?: ProfileUpdateResult.REJECTED_ACCOUNT_CHANGED
                    if (result == ProfileUpdateResult.REJECTED_ACCOUNT_CHANGED) {
                        // 服务端已完成扣费但请求在途期间切号/登出：不覆写当前登录态，仍通知调用方按原账号清账防双扣
                        if (invokeSuccessOnAccountChanged) {
                            onSuccess(response)
                        }
                        return
                    }
                    onSuccess(response)
                    return
                }
                updateUserState(loginResponse)
                callbackHolder.invokeSuccessOnce(response)
                onSuccess(response)
                invokeGooglePushAfterLogin()
                endLogin()
                detectBindPhone()
            } else {
                NetworkUtils.handleErrorResponse(response, onFail)
                callbackHolder.invokeFailOnce(response)
                if (!onlyUpdate) endLogin()
            }
        } else {
            NetworkUtils.handleErrorResponse(response, onFail)
            callbackHolder.invokeFailOnce(response)
            if (!onlyUpdate) endLogin()
        }
    }

    private fun updateUserState(login: Login) {
        loginStateHolder.updateLoginState(login)
        resetRegistrationCaptchaState()
        GamePointsManager.flushPending()
    }

    /**
     * google 渠道登录成功后的推送接入: 立即上报 FCM token(含补报未登录期间的 pending token)。
     * 通知权限不在这里问, 等用户发出评论后再问(见 CommentsComponent)。
     * 类只在 app 模块 src/google 源集存在, 国内/foss 渠道反射找不到类即 no-op。
     */
    private fun invokeGooglePushAfterLogin() {
        runCatching {
            val cls = Class.forName("com.shifenmiao.app.push.FcmTokenUploader")
            // Kotlin object: 取 INSTANCE 作为接收者, 与 AppApplication 反射约定一致
            val instance = cls.getDeclaredField("INSTANCE").get(null)
            cls.getMethod("tryUpload", android.content.Context::class.java)
                .invoke(instance, AppContext.getContext())
        }
    }

    private fun startLogin(method: LoginMethod) {
        wechatAuthWatchdog?.cancel()
        loginStateHolder.startLogin(method)
    }

    private fun endLogin() {
        wechatAuthWatchdog?.cancel()
        loginStateHolder.finishLogin()
    }

    /**
     * 微信流程专用的收尾：只复位微信自己拉起的 loading，
     * 避免历史事件 replay 时把别的登录方式（邮箱/手机号）正在跑的请求也一起清掉。
     */
    private fun finishWechatLogin() {
        wechatAuthWatchdog?.cancel()
        wechatAuthWatchdog = null
        if (loginState.value.loggingInMethod == LoginMethod.WECHAT) {
            loginStateHolder.finishLogin()
        } else {
            loginStateHolder.finishWechatAuthWait()
        }
    }

    /**
     * 兜底看门狗：只要微信客户端/SDK 一直不回话，就自己把 loading 收掉，
     * 不让登录页永远停在「转圈 + 全灰」的状态。
     */
    private fun startWechatAuthWatchdog(timeoutMillis: Long) {
        wechatAuthWatchdog?.cancel()
        wechatAuthWatchdog = componentScope.launch {
            delay(timeoutMillis)
            makeLog { "Wechat auth got no result in ${timeoutMillis}ms, reset login state" }
            finishWechatLogin()
        }
    }

    /**
     * 登录页重新回到前台时调用（典型场景：用户从微信返回）。
     *
     * 微信有个已知的坑：用户取消授权、或微信侧直接拒绝处理时可能不会再回调
     * WXEntryActivity，此时 loading 会一直挂着——表现就是「登录页卡死」。
     * 这里留一小段时间等回调到达，仍然没有结果就主动复位。
     */
    fun onLoginScreenResumed() {
        if (!loginState.value.isAwaitingWechatAuth) return
        wechatResumeRecoveryJob?.cancel()
        wechatResumeRecoveryJob = componentScope.launch {
            delay(WECHAT_RESUME_CALLBACK_GRACE_MS)
            if (loginStateHolder.loginState.value.isAwaitingWechatAuth) {
                makeLog { "Wechat auth got no callback after resume, reset login state" }
                finishWechatLogin()
            }
        }
    }

    private fun wechatLogin(
        code: String,
        onSuccess: (str: Response<Login>) -> Unit = { _ -> },
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    onFail(errorMsg)
                    finishWechatLogin()
                }
            ) {
                apiService.wechatLogin(
                    loginRequest = WechatLoginRequest(
                        Wechat.appId,
                        code
                    )
                )
            }
            if (response == null) {
                finishWechatLogin()
                return@launch
            }
            responseHandle(response, onSuccess, onFail)
        }
    }

    private fun login(
        identifier: String,
        password: String,
        onSuccess: (str: Response<Login>) -> Unit = { _ -> },
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        CoroutineScope(defaultDispatcher).launch {
            startLogin(LoginMethod.ACCOUNT)
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    onFail(errorMsg)
                    endLogin()
                }
            ) {
                // 统一走 go-proxy 的 /api/login（支持邮箱或用户名），
                // 不再请求 Strapi 原生的 /api/auth/local
                apiService.loginUnified(
                    loginRequest = LoginRequest(
                        identifier = identifier,
                        password = password,
                        captchaToken = loginState.value.captchaToken.takeIf { it.isNotEmpty() },
                        captchaCode = loginState.value.captchaCode.takeIf { it.isNotEmpty() },
                    )
                )
            }
            if (response == null) {
                endLogin()
                return@launch
            }
            if (!response.isSuccessful) {
                val errorResult = NetworkUtils.parseErrorResponse(response)
                if (handleLoginCaptchaError(errorResult.code)) {
                    endLogin()
                    return@launch
                }
                NetworkUtils.handleErrorResult(errorResult, onFail)
                callbackHolder.invokeFailOnce(response)
                endLogin()
                return@launch
            }
            responseHandle(response, onSuccess, onFail)
        }
    }

    private fun loginByCode(
        code: String,
        onSuccess: (str: Response<Login>) -> Unit = { _ -> },
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        CoroutineScope(defaultDispatcher).launch {
            startLogin(LoginMethod.CODE)
            val response = NetworkUtils.safeApiCall {
                apiService.wechatPublicAccountLogin(code.toInt())
            }
            if (response == null) {
                endLogin()
                return@launch
            } else {
                responseHandle(response, onSuccess, onFail)
            }
        }
    }

    /**
     * 邮箱注册不再要求用户单独填写用户名：
     * 未触发图码时优先使用邮箱前缀，重名后追加随机数字后缀；触发图码后首次即使用随机后缀。
     * 图码已被消费时若仍撞名，换新图而不是用旧 token 重试。
     */
    private fun registerWithEmail(
        email: String,
        password: String,
        onSuccess: (str: Response<Login>) -> Unit = { _ -> },
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        if (!loginStateHolder.tryStartRegistration()) return
        startLogin(LoginMethod.REGISTER)

        CoroutineScope(defaultDispatcher).launch {
            try {
                val baseUsername = email.substringBefore('@')
                    .replace(Regex("[^A-Za-z0-9_]"), "")
                    .ifBlank { DEFAULT_USERNAME_PREFIX }

                for (attempt in 0..MAX_USERNAME_RETRY) {
                    val username = if (attempt == 0 && !registrationState.value.captchaRequired) {
                        baseUsername
                    } else {
                        "$baseUsername${(1000..9999).random()}"
                    }
                    var networkError = ""
                    val response = NetworkUtils.safeApiCall(
                        onError = { networkError = it }
                    ) {
                        apiService.register(
                            loginRequest = RegisterRequest(
                                username = username,
                                email = email,
                                password = password,
                                captchaToken = registrationState.value.captchaToken.takeIf { it.isNotEmpty() },
                                captchaCode = registrationState.value.captchaCode.takeIf { it.isNotEmpty() },
                            )
                        )
                    }
                    if (response == null) {
                        onFail(networkError)
                        return@launch
                    }
                    if (!response.isSuccessful) {
                        val errorResult = NetworkUtils.parseErrorResponse(response)
                        if (handleRegistrationCaptchaError(errorResult.code)) {
                            return@launch
                        }
                        var errorMessage = ""
                        NetworkUtils.handleErrorResult(
                            errorResult,
                            onFriendlyErrorTip = { errorMessage = it }
                        )
                        val usernameTaken = errorMessage.contains("Username already taken", ignoreCase = true)
                        if (usernameTaken && registrationState.value.captchaRequired) {
                            updateRegistrationState {
                                it.copy(errorState = it.errorState.copy(captchaErrorState = captchaEmptyErrorState))
                            }
                            refreshRegistrationCaptcha()
                            return@launch
                        }
                        if (attempt < MAX_USERNAME_RETRY && usernameTaken) {
                            continue
                        }
                        onFail(errorMessage)
                        callbackHolder.invokeFailOnce(response)
                        return@launch
                    }
                    responseHandle(response, onSuccess, onFail)
                    return@launch
                }
            } finally {
                loginStateHolder.finishRegistration()
                endLogin()
            }
        }
    }

    private fun forgotPassword(email: String) {
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall {
                apiService.forgotPassword(ForgotPasswordRequest(email))
            }
            if (response != null && response.isSuccessful) {
                ActionUtils.showToast(R.string.forgot_password_code_sent)
                forgotPasswordState.value = forgotPasswordState.value.copy(isCodeSent = true)
            } else if (response != null) {
                NetworkUtils.handleErrorResponse(response) {
                    ActionUtils.showError(it)
                }
            } else {
                ActionUtils.showToast(R.string.login_error_toast)
            }
        }
    }

    private fun resetPassword(email: String, code: String, newPassword: String) {
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall {
                apiService.resetPassword(
                    ResetPasswordRequest(email, code, newPassword)
                )
            }
            if (response != null && response.isSuccessful) {
                forgotPasswordState.value = forgotPasswordState.value.copy(isResetSuccessful = true)
            } else if (response != null) {
                NetworkUtils.handleErrorResponse(response) {
                    ActionUtils.showError(it)
                }
            } else {
                ActionUtils.showToast(R.string.login_error_toast)
            }
        }
    }

    fun onForgotPasswordUiEvent(event: ForgotPasswordUiEvent) {
        when (event) {
            is ForgotPasswordUiEvent.EmailChanged -> {
                forgotPasswordState.value = forgotPasswordState.value.copy(
                    email = event.inputValue,
                    errorState = forgotPasswordState.value.errorState.copy(
                        emailErrorState = if (event.inputValue.trim().isEmpty()) {
                            forgotPasswordEmailEmptyErrorState
                        } else {
                            ErrorState()
                        }
                    )
                )
            }

            is ForgotPasswordUiEvent.CodeChanged -> {
                forgotPasswordState.value = forgotPasswordState.value.copy(
                    code = event.inputValue,
                    errorState = forgotPasswordState.value.errorState.copy(
                        codeErrorState = if (event.inputValue.trim().isEmpty()) {
                            forgotPasswordCodeEmptyErrorState
                        } else {
                            ErrorState()
                        }
                    )
                )
            }

            is ForgotPasswordUiEvent.NewPasswordChanged -> {
                forgotPasswordState.value = forgotPasswordState.value.copy(
                    newPassword = event.inputValue,
                    errorState = forgotPasswordState.value.errorState.copy(
                        newPasswordErrorState = if (event.inputValue.trim().isEmpty()) {
                            forgotPasswordNewPasswordEmptyErrorState
                        } else {
                            ErrorState()
                        }
                    )
                )
            }

            is ForgotPasswordUiEvent.ConfirmPasswordChanged -> {
                forgotPasswordState.value = forgotPasswordState.value.copy(
                    confirmPassword = event.inputValue,
                    errorState = forgotPasswordState.value.errorState.copy(
                        confirmPasswordErrorState = when {
                            event.inputValue.trim().isEmpty() -> {
                                forgotPasswordNewPasswordEmptyErrorState
                            }
                            forgotPasswordState.value.newPassword.trim() != event.inputValue.trim() -> {
                                forgotPasswordConfirmPasswordMismatchErrorState
                            }
                            else -> ErrorState()
                        }
                    )
                )
            }

            is ForgotPasswordUiEvent.SendCode -> {
                val email = forgotPasswordState.value.email.trim()
                if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    forgotPasswordState.value = forgotPasswordState.value.copy(
                        errorState = forgotPasswordState.value.errorState.copy(
                            emailErrorState = forgotPasswordEmailEmptyErrorState
                        )
                    )
                    return
                }
                forgotPassword(email)
                forgotPasswordTimerJob?.cancel()
                forgotPasswordState.value = forgotPasswordState.value.copy(countdown = 60)
                forgotPasswordTimerJob = CoroutineScope(defaultDispatcher).launch {
                    while (forgotPasswordState.value.countdown > 0) {
                        kotlinx.coroutines.delay(1000L)
                        forgotPasswordState.value = forgotPasswordState.value.copy(
                            countdown = forgotPasswordState.value.countdown - 1
                        )
                    }
                }
            }

            is ForgotPasswordUiEvent.Submit -> {
                val state = forgotPasswordState.value
                val email = state.email.trim()
                val code = state.code.trim()
                val newPassword = state.newPassword.trim()
                val confirmPassword = state.confirmPassword.trim()

                val emailError = if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    forgotPasswordEmailEmptyErrorState
                } else ErrorState()

                val codeError = if (code.isEmpty()) forgotPasswordCodeEmptyErrorState else ErrorState()
                val passwordError = if (newPassword.isEmpty()) forgotPasswordNewPasswordEmptyErrorState else ErrorState()
                val confirmError = when {
                    confirmPassword.isEmpty() -> forgotPasswordNewPasswordEmptyErrorState
                    newPassword != confirmPassword -> forgotPasswordConfirmPasswordMismatchErrorState
                    else -> ErrorState()
                }

                if (emailError.hasError || codeError.hasError || passwordError.hasError || confirmError.hasError) {
                    forgotPasswordState.value = state.copy(
                        errorState = state.errorState.copy(
                            emailErrorState = emailError,
                            codeErrorState = codeError,
                            newPasswordErrorState = passwordError,
                            confirmPasswordErrorState = confirmError
                        )
                    )
                    return
                }

                resetPassword(email, code, newPassword)
            }
        }
    }

    fun applyInvitationCode(
        invitationCode: String,
        onSuccess: () -> Unit,
        onFail: (String) -> Unit
    ) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val lastPoints = loginState.value.points
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    onFail(errorMsg)
                }
            ) {
                apiService.applyInvitationCode(
                    userInviteRequest = UserInviteRequest(
                        invitationCode
                    )
                )
            }
            if (response == null) {
                return@launch
            }
            responseHandle(
                response,
                onSuccess = {
                    onSuccess()
                    val addPoints = loginState.value.points - lastPoints
                    if (addPoints > 0) {
                        ActionUtils.showToast(
                            AppContext.getContext().getString(
                                R.string.profile_invitation_code_success,
                                addPoints.toString()
                            )
                        )
                    }
                },
                onFail = {
                    onFail(it)
                },
                onlyUpdate = true,
                updateGuard = guard,
            )
        }
    }

    fun alipayReturnVerify(
        alipayResult: AlipayResult,
        onSuccess: () -> Unit,
        onFail: (String) -> Unit
    ) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    onFail(errorMsg)
                }
            ) {
                apiService.alipayReturnVerify(
                    alipayResult = alipayResult,
                )
            }
            if (response == null) {
                onFail(appContext.getString(R.string.error_message))
                return@launch
            }
            responseHandle(
                response,
                onSuccess = {
                    onSuccess()
                },
                onFail = {
                    onFail(it)
                },
                onlyUpdate = true,
                updateGuard = guard,
            )
        }
    }

    fun wechatReturnVerify(
        payResult: WechatPayResult,
        onSuccess: () -> Unit,
        onFail: (String) -> Unit
    ) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    onFail(errorMsg)
                }
            ) {
                apiService.wechatReturnVerify(
                    payRequest = WechatPayQueryRequest(
                        transactionId = payResult.transaction,
                        openId = payResult.openId,
                        outTradeNo = payResult.outTradeNo
                    )
                )
            }
            if (response == null) {
                return@launch
            }
            responseHandle(
                response,
                onSuccess = {
                    onSuccess()
                },
                onFail = {
                    onFail(it)
                },
                onlyUpdate = true,
                updateGuard = guard,
            )
        }
    }


    /** Google Play 验单: 服务端校验 purchaseToken 并幂等发放积分, 返回最新用户信息 */
    fun googlePlayReturnVerify(
        productId: String,
        purchaseToken: String,
        onSuccess: () -> Unit,
        onFail: (String) -> Unit
    ) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    onFail(errorMsg)
                }
            ) {
                apiService.googlePlayVerify(
                    request = GooglePayVerifyRequest(
                        productId = productId,
                        purchaseToken = purchaseToken
                    )
                )
            }
            if (response == null) {
                onFail(appContext.getString(R.string.error_message))
                return@launch
            }
            responseHandle(
                response,
                onSuccess = {
                    onSuccess()
                },
                onFail = {
                    onFail(it)
                },
                onlyUpdate = true,
                updateGuard = guard,
            )
        }
    }


    /**
     * Function called on any login event [LoginUiEvent]
     */
    fun onUiEvent(loginUiEvent: LoginUiEvent) {
        CoroutineScope(defaultDispatcher).launch {
            when (loginUiEvent) {
                // Email/Mobile changed
                is LoginUiEvent.EmailOrMobileChanged -> {
                    if (loginState.value.emailOrMobile != loginUiEvent.inputValue) {
                        resetLoginCaptchaState()
                    }
                    loginStateHolder.update { state ->
                        state.copy(
                            emailOrMobile = loginUiEvent.inputValue,
                            errorState = state.errorState.copy(
                                emailOrMobileErrorState = if (loginUiEvent.inputValue.trim()
                                        .isNotEmpty()
                                ) {
                                    ErrorState()
                                } else {
                                    emailOrMobileEmptyErrorState
                                }
                            )
                        )
                    }
                }

                // Password changed
                is LoginUiEvent.PasswordChanged -> {
                    loginStateHolder.update { state ->
                        state.copy(
                            password = loginUiEvent.inputValue,
                            errorState = state.errorState.copy(
                                passwordErrorState = if (loginUiEvent.inputValue.trim().isNotEmpty()) {
                                    ErrorState()
                                } else {
                                    passwordEmptyErrorState
                                }
                            )
                        )
                    }
                }

                is LoginUiEvent.CaptchaCodeChanged -> {
                    loginStateHolder.update { state ->
                        state.copy(
                            captchaCode = loginUiEvent.inputValue,
                            errorState = state.errorState.copy(captchaErrorState = ErrorState()),
                        )
                    }
                }

                is LoginUiEvent.Submit -> {
                    val inputsValidated = validateInputs()
                    if (inputsValidated) {
                        login(
                            identifier = loginState.value.emailOrMobile,
                            password = loginState.value.password,
                            onFail = {
                                ActionUtils.showToast(R.string.login_error_toast)
                            },
                            onSuccess = {
                                Log.d("LoginUiEvent.onSuccess", it.toString())
                            }
                        )
                    }
                }

                is LoginUiEvent.VerificationCodeChanged -> {
                    loginStateHolder.update { state ->
                        state.copy(
                            verificationCode = loginUiEvent.inputValue,
                            errorState = state.errorState.copy(
                                verificationCodeErrorState = validateCode(loginUiEvent.inputValue)
                            )
                        )
                    }
                }

                is LoginUiEvent.SubmitCode -> {
                    val inputsValidated = validateCodeInputs()
                    if (inputsValidated) {
                        loginByCode(
                            loginState.value.verificationCode,
                            onFail = {
                                ActionUtils.showToast(it)
                            },
                        )
                    }

                }
            }
        }
    }

    private fun validateCode(inputValue: String): ErrorState {
        return when {
            inputValue.trim().isEmpty() -> {
                codeEmptyErrorState
            }

            inputValue.trim().length > 6 -> {
                codeLengthErrorState
            }

            !inputValue.all { it.isDigit() } -> {
                codeIsDigitErrorState
            }

            else -> {
                ErrorState()
            }
        }
    }

    /**
     * Function to validate inputs
     * Ideally it should be on domain layer (use case)
     * @return true -> inputs are valid
     * @return false -> inputs are invalid
     */
    private fun validateInputs(): Boolean {
        val emailOrMobileString = loginState.value.emailOrMobile.trim()
        val passwordString = loginState.value.password
        return when {

            // Email/Mobile empty
            emailOrMobileString.isEmpty() -> {
                loginStateHolder.update {
                    it.copy(errorState = LoginErrorState(
                        emailOrMobileErrorState = emailOrMobileEmptyErrorState
                    ))
                }
                false
            }

            //Password Empty
            passwordString.isEmpty() -> {
                loginStateHolder.update {
                    it.copy(errorState = LoginErrorState(
                        passwordErrorState = passwordEmptyErrorState
                    ))
                }
                false
            }

            loginState.value.captchaRequired && loginState.value.captchaCode.length != 6 -> {
                loginStateHolder.update {
                    it.copy(errorState = LoginErrorState(captchaErrorState = captchaEmptyErrorState))
                }
                false
            }

            // No errors
            else -> {
                loginStateHolder.update { it.copy(errorState = LoginErrorState()) }
                true
            }
        }
    }

    private fun validateCodeInputs(): Boolean {
        val verificationCodeString = loginState.value.verificationCode.trim()
        return when {
            // Code empty
            verificationCodeString.isEmpty() -> {
                loginStateHolder.update {
                    it.copy(errorState = LoginErrorState(
                        verificationCodeErrorState = codeEmptyErrorState
                    ))
                }
                false
            }

            verificationCodeString.length != 6 -> {
                loginStateHolder.update {
                    it.copy(errorState = LoginErrorState(
                        verificationCodeErrorState = codeLengthErrorState
                    ))
                }
                false
            }

            verificationCodeString.any { !it.isDigit() } -> {
                loginStateHolder.update {
                    it.copy(errorState = LoginErrorState(
                        verificationCodeErrorState = codeIsDigitErrorState
                    ))
                }
                false
            }

            // No errors
            else -> {
                loginStateHolder.update {
                    it.copy(errorState = LoginErrorState(
                        verificationCodeErrorState = ErrorState()
                    ))
                }
                true
            }
        }
    }

    fun loginExit() {
        loginStateHolder.clearLoginState()
        loginStateHolder.resetRegistration()
        onSuccessHandle = {}
        onFailHandle = {}
    }

    private fun showLoginAndCallback(
        onSuccess: (response: Response<Login>) -> Unit = { _ -> },
        onFail: (response: Response<Login>) -> Unit = { _ -> },
    ) {
        onSuccessHandle = {
            onSuccess(it)
        }
        onFailHandle = {
            onFail(it)
        }
        showLoginModal()
    }


    /**
     * Function called on any login event [RegistrationUiEvent]
     */
    fun onRegistrationUiEvent(registrationUiEvent: RegistrationUiEvent) {
        when (registrationUiEvent) {

            // Email id changed event
            is RegistrationUiEvent.EmailChanged -> {
                if (registrationState.value.emailId != registrationUiEvent.inputValue) {
                    resetRegistrationCaptchaState()
                }
                updateRegistrationState { state ->
                    state.copy(
                        emailId = registrationUiEvent.inputValue,
                        errorState = state.errorState.copy(
                            emailIdErrorState = if (registrationUiEvent.inputValue.trim().isEmpty()) {
                                // Email id empty state
                                emailEmptyErrorState
                            } else {
                                // Valid state
                                ErrorState()
                            }

                        )
                    )
                }
            }

            // User Name changed event
            is RegistrationUiEvent.UsernameChanged -> {
                updateRegistrationState { state ->
                    state.copy(
                        username = registrationUiEvent.inputValue,
                        errorState = state.errorState.copy(
                            usernameErrorState = if (registrationUiEvent.inputValue.trim()
                                    .isEmpty()
                            ) {
                                // Mobile Number Empty state
                                userNameEmptyErrorState
                            } else {
                                // Valid state
                                ErrorState()
                            }

                        )
                    )
                }
            }

            // Password changed event
            is RegistrationUiEvent.PasswordChanged -> {
                updateRegistrationState { state ->
                    state.copy(
                        password = registrationUiEvent.inputValue,
                        errorState = state.errorState.copy(
                            passwordErrorState = if (registrationUiEvent.inputValue.trim().isEmpty()) {
                                // Password Empty state
                                passwordEmptyErrorState
                            } else {
                                // Valid state
                                ErrorState()
                            }

                        )
                    )
                }
            }

            // Confirm Password changed event
            is RegistrationUiEvent.ConfirmPasswordChanged -> {
                updateRegistrationState { state ->
                    state.copy(
                        confirmPassword = registrationUiEvent.inputValue,
                        errorState = state.errorState.copy(
                            confirmPasswordErrorState = when {

                                // Empty state of confirm password
                                registrationUiEvent.inputValue.trim().isEmpty() -> {
                                    confirmPasswordEmptyErrorState
                                }

                                // Password is different than the confirm password
                                state.password.trim() != registrationUiEvent.inputValue -> {
                                    passwordMismatchErrorState
                                }

                                // Valid state
                                else -> ErrorState()
                            }
                        )
                    )
                }
            }


            is RegistrationUiEvent.CaptchaCodeChanged -> {
                updateRegistrationState { state ->
                    state.copy(
                        captchaCode = registrationUiEvent.inputValue,
                        errorState = state.errorState.copy(captchaErrorState = ErrorState()),
                    )
                }
            }

            // Submit Registration event
            is RegistrationUiEvent.Submit -> {
                val inputsValidated = validateRegistrationInputs()
                if (inputsValidated) {
                    registerWithEmail(
                        email = registrationState.value.emailId.trim(),
                        password = registrationState.value.confirmPassword,
                        onSuccess = {
                            updateRegistrationState { it.copy(isRegistrationSuccessful = true) }
                        },
                        onFail = {
                            updateRegistrationState {
                                it.copy(
                                    errorState = RegistrationErrorState(
                                        emailIdErrorState = emailOrUsernameAlreadyTakenErrorState
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    /**
     * Function to validate inputs
     * Ideally it should be on domain layer (use case)
     * @return true -> inputs are valid
     * @return false -> inputs are invalid
     */
    private fun validateRegistrationInputs(): Boolean {
        val state = registrationState.value
        val emailString = state.emailId.trim()
        val passwordString = state.password.trim()
        val confirmPasswordString = state.confirmPassword.trim()

        return when {

            // Email empty
            emailString.isEmpty() -> {
                updateRegistrationState {
                    it.copy(
                        errorState = RegistrationErrorState(
                            emailIdErrorState = emailEmptyErrorState
                        )
                    )
                }
                false
            }

            //Password Empty
            passwordString.isEmpty() -> {
                updateRegistrationState {
                    it.copy(
                        errorState = RegistrationErrorState(
                            passwordErrorState = passwordEmptyErrorState
                        )
                    )
                }
                false
            }

            //Confirm Password Empty
            confirmPasswordString.isEmpty() -> {
                updateRegistrationState {
                    it.copy(
                        errorState = RegistrationErrorState(
                            confirmPasswordErrorState = confirmPasswordEmptyErrorState
                        )
                    )
                }
                false
            }

            // Password and Confirm Password are different
            passwordString != confirmPasswordString -> {
                updateRegistrationState {
                    it.copy(
                        errorState = RegistrationErrorState(
                            confirmPasswordErrorState = passwordMismatchErrorState
                        )
                    )
                }
                false
            }

            state.captchaRequired && state.captchaCode.length != 6 -> {
                updateRegistrationState {
                    it.copy(errorState = RegistrationErrorState(captchaErrorState = captchaEmptyErrorState))
                }
                false
            }

            // No errors
            else -> {
                // Set default error state
                updateRegistrationState { it.copy(errorState = RegistrationErrorState()) }
                true
            }
        }
    }

    fun reset() {
        CoroutineScope(defaultDispatcher).launch {
            if (!loginState.value.isLogin) {
                loginStateHolder.update { LoginState() }
                loginStateHolder.resetRegistration()
            }
        }
    }

    /**
     * 拉起微信授权。
     *
     * 老实现是无条件把 loading 打开再 sendReq，完全不管微信客户端在不在、
     * SDK 有没有把请求真正发出去——没装微信时微信永远不会回调，
     * 登录页就永久停在 loading 上（用户感知就是「卡死」）。
     * 现在：没装微信 / 请求没发出去都立刻收掉 loading 并给出替代提示。
     */
    fun loginByWechat() {
        if (loginState.value.isLoggingIn) return
        if (!Wechat.isInstalled()) {
            ActionUtils.showError(R.string.wechat_login_not_installed)
            return
        }
        startLogin(LoginMethod.WECHAT)
        val dispatched = runCatching {
            Wechat.auth(
                URLEncoder.encode(
                    "login_screen",
                    StandardCharsets.UTF_8.toString()
                )
            )
        }.getOrDefault(false)
        if (!dispatched) {
            makeLog { "Wechat auth request was not dispatched" }
            finishWechatLogin()
            ActionUtils.showError(R.string.wechat_login_failed)
            return
        }
        startWechatAuthWatchdog(WECHAT_AUTH_CALLBACK_TIMEOUT_MS)
    }

    fun loginByGoogle(
        idToken: String,
        onSuccess: (Response<Login>) -> Unit = { _ -> },
        onFail: (String) -> Unit = { _ -> }
    ) {
        CoroutineScope(defaultDispatcher).launch {
            startLogin(LoginMethod.GOOGLE)
            val response = NetworkUtils.safeApiCall(
                onError = { errorMsg ->
                    onFail(errorMsg)
                    endLogin()
                }
            ) {
                apiService.googleLogin(
                    loginRequest = GoogleLoginRequest(idToken)
                )
            }
            if (response == null) {
                endLogin()
                return@launch
            }
            responseHandle(response, onSuccess, onFail)
        }
    }

    fun loginOut() {
        CoroutineScope(ioDispatcher).launch {
            val response = NetworkUtils.safeApiCall {
                apiService.loginOut()
            }
            if (response != null) {
                if (response.isSuccessful) {
                    loginExit()
                } else {
                    NetworkUtils.handleErrorResponse(response) {
                        ActionUtils.showError(it)
                    }
                }
            }
        }
    }

    fun showBindPhone() {
        CoroutineScope(defaultDispatcher).launch {
            resetLoginCaptchaState()
            loginStateHolder.showBindPhone()
        }
    }

    fun hideBind() {
        CoroutineScope(defaultDispatcher).launch {
            resetLoginCaptchaState()
            loginStateHolder.hideBindPhone()
        }
    }

    fun sendCode(
        value: String,
        sendType: Int = 0,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit,
    ) {
        CoroutineScope(defaultDispatcher).launch {
            val response: Response<Status>?
            if (sendType == 0) {
                response = NetworkUtils.safeApiCall(
                    onError = onError
                ) {
                    apiService.sendCode(
                        smsRequest = SMSRequest(
                            phone = value,
                            captchaToken = loginState.value.captchaToken,
                            captchaCode = loginState.value.captchaCode,
                        )
                    )
                }
            } else {
                response = NetworkUtils.safeApiCall(
                    onError = onError
                ) {
                    apiService.sendCodeNoCheck(
                        smsRequest = SMSRequest(
                            phone = value,
                            captchaToken = loginState.value.captchaToken,
                            captchaCode = loginState.value.captchaCode,
                        )
                    )
                }
            }
            if (response != null) {
                if (response.isSuccessful) {
                    loginStateHolder.update {
                        it.copy(
                            captchaToken = "",
                            captchaImageBase64 = null,
                            captchaCode = "",
                            isCaptchaLoading = false,
                        )
                    }
                    onSuccess()
                } else {
                    val errorResult = NetworkUtils.parseErrorResponse(response)
                    if (handleLoginCaptchaError(errorResult.code)) {
                        onError(
                            AppContext.getString(
                                if (errorResult.code == CAPTCHA_INVALID) {
                                    R.string.captcha_code_invalid
                                } else {
                                    R.string.captcha_code_required
                                }
                            )
                        )
                        return@launch
                    }
                    NetworkUtils.handleErrorResult(
                        errorResult,
                        onFriendlyErrorTip = { onError(it) },
                        onFail = { makeLog { "sendCode$it" } }
                    )
                }
            }
        }
    }

    fun bindPhone(
        phone: String,
        code: String,
        onSuccess: (str: Response<Login>) -> Unit = { _ -> },
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall {
                apiService.bindPhone(
                    verifyCodeRequest = VerifyCodeRequest(
                        phone = phone,
                        code = code
                    )
                )
            }
            if (response == null) {
                return@launch
            } else {
                responseHandle(
                    response = response,
                    onSuccess = {
                        onSuccess(it)
                        bindPhoneEvent.onSuccess()
                    },
                    onFail = {
                        onFail(it)
                        bindPhoneEvent.onError(it)
                    },
                    onlyUpdate = true,
                    updateGuard = guard,
                )
            }
        }
    }

    /**
     * 修改昵称,成功后经 responseHandle 刷新 LoginStateHolder
     */
    fun updateNickname(
        nickname: String,
        onSuccess: () -> Unit = {},
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = onFail
            ) {
                apiService.updateNickname(UpdateNicknameRequest(nickname))
            }
            response?.let {
                responseHandle(
                    response = it,
                    onSuccess = { onSuccess() },
                    onFail = onFail,
                    onlyUpdate = true,
                    updateGuard = guard,
                )
            }
        }
    }

    /**
     * 向待绑定的新邮箱发送验证码(绑定邮箱用)
     */
    fun sendBindEmailCode(
        email: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit,
    ) {
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = onError
            ) {
                apiService.sendBindEmailCode(SendBindEmailCodeRequest(email))
            }
            if (response != null) {
                if (response.isSuccessful) {
                    onSuccess()
                } else {
                    NetworkUtils.handleErrorResponse(
                        response,
                        onFriendlyErrorTip = {
                            onError(it)
                        }) {
                        makeLog {
                            "sendBindEmailCode" + it
                        }
                    }
                }
            }
        }
    }

    /**
     * 验证码绑定新邮箱,成功后经 responseHandle 刷新 LoginStateHolder
     */
    fun bindEmail(
        email: String,
        code: String,
        onSuccess: () -> Unit = {},
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = onFail
            ) {
                apiService.bindEmail(
                    BindEmailRequest(
                        email = email,
                        code = code
                    )
                )
            }
            response?.let {
                responseHandle(
                    response = it,
                    onSuccess = { onSuccess() },
                    onFail = onFail,
                    onlyUpdate = true,
                    updateGuard = guard,
                )
            }
        }
    }

    /**
     * 向当前用户绑定的邮箱发送验证码(未绑手机时修改密码用)
     */
    fun sendChangePasswordEmailCode(
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit,
    ) {
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = onError
            ) {
                apiService.sendEmailCode()
            }
            if (response != null) {
                if (response.isSuccessful) {
                    onSuccess()
                } else {
                    NetworkUtils.handleErrorResponse(
                        response,
                        onFriendlyErrorTip = {
                            onError(it)
                        }) {
                        makeLog {
                            "sendChangePasswordEmailCode" + it
                        }
                    }
                }
            }
        }
    }

    /**
     * 验证码(短信或邮箱)修改密码,失败文案取后端 message
     */
    fun changePassword(
        code: String,
        newPassword: String,
        onSuccess: () -> Unit = {},
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = onFail
            ) {
                apiService.changePassword(
                    ChangePasswordRequest(
                        code = code,
                        newPassword = newPassword
                    )
                )
            }
            if (response != null) {
                if (response.isSuccessful) {
                    onSuccess()
                } else {
                    NetworkUtils.handleErrorResponse(
                        response,
                        onFriendlyErrorTip = onFail
                    ) {
                        makeLog {
                            "changePassword" + it
                        }
                    }
                }
            }
        }
    }

    /**
     * 向当前登录用户绑定的邮箱发送验证验证码(邮箱验证用)
     */
    fun sendConfirmEmailCode(
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit,
    ) {
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = onError
            ) {
                apiService.sendConfirmEmailCode()
            }
            if (response != null) {
                if (response.isSuccessful) {
                    onSuccess()
                } else {
                    NetworkUtils.handleErrorResponse(
                        response,
                        onFriendlyErrorTip = {
                            onError(it)
                        }) {
                        makeLog {
                            "sendConfirmEmailCode" + it
                        }
                    }
                }
            }
        }
    }

    /**
     * 验证码确认邮箱,成功后经 responseHandle 刷新 LoginStateHolder(confirmed=true)
     */
    fun confirmEmail(
        code: String,
        onSuccess: () -> Unit = {},
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        val guard = loginStateHolder.nextProfileRefreshGuard()
        CoroutineScope(defaultDispatcher).launch {
            val response = NetworkUtils.safeApiCall(
                onError = onFail
            ) {
                apiService.confirmEmail(ConfirmEmailRequest(code = code))
            }
            response?.let {
                responseHandle(
                    response = it,
                    onSuccess = { onSuccess() },
                    onFail = onFail,
                    onlyUpdate = true,
                    updateGuard = guard,
                )
            }
        }
    }

    private fun detectBindPhone() {
        if (ActionUtils.isNeedBindPhone()) {
            if (loginState.value.isLogin) {
                if (loginState.value.isWechat) {
                    if (RemoteConfigStorage.getRemoteConfig().needWechatBindPhone == true) {
                        if (loginState.value.phone.trim().isEmpty()) {
                            showBindPhone()
                        }
                    }
                } else if (loginState.value.phone.trim().isEmpty()) {
                    showBindPhone()
                }
            }
        }
    }

    fun getLoginList(): List<LoginType> {
        return LoginChannelConfig.getConfigByFlavor().loginTypes
    }

    fun getLoginType(): LoginType {
        return LoginChannelConfig.getConfigByFlavor().defaultLoginType
    }

    fun loginByPhone(
        phone: String,
        code: String,
        onSuccess: (str: Response<Login>) -> Unit = { _ -> },
        onFail: (str: String) -> Unit = { _ -> }
    ) {
        CoroutineScope(defaultDispatcher).launch {
            startLogin(LoginMethod.PHONE)
            val response = NetworkUtils.safeApiCall {
                apiService.loginByPhone(
                    verifyCodeRequest = VerifyCodeRequest(
                        phone = phone,
                        code = code
                    )
                )
            }
            if (response == null) {
                endLogin()
                return@launch
            } else {
                responseHandle(response, onSuccess, onFail)
            }
        }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext
        ): LoginComponent
    }
}

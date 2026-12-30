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

package com.shifenmiao.network.api

import com.shifenmiao.core.constants.Constants
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.CategoryList
import com.shifenmiao.model.DataItemLIst
import com.shifenmiao.model.StrapiImage
import com.shifenmiao.model.ai.Agent
import com.shifenmiao.model.ai.AgentItem
import com.shifenmiao.model.ai.ChatPrompt
import com.shifenmiao.model.ai.ChatPromptItem
import com.shifenmiao.model.app.UpdateLogs
import com.shifenmiao.model.blog.BlogItem
import com.shifenmiao.model.blog.FeedbackRequest
import com.shifenmiao.model.blog.Tag
import com.shifenmiao.network.model.comment.Comment
import com.shifenmiao.network.model.comment.CommentEnvelope
import com.shifenmiao.network.model.comment.CommentListResponse
import com.shifenmiao.network.model.comment.CreateCommentRequest
import com.shifenmiao.network.model.comment.MyCommentListResponse
import com.shifenmiao.network.model.comment.UpdateCommentRequest
import com.shifenmiao.network.model.notification.FcmTokenDeleteRequest
import com.shifenmiao.network.model.notification.FcmTokenRequest
import com.shifenmiao.network.model.notification.UnreadCountResponse
import com.shifenmiao.network.model.notification.UserNotificationListResponse
import com.shifenmiao.model.aidetect.AiDetectImageRequest
import com.shifenmiao.model.aidetect.AiDetectImageResponse
import com.shifenmiao.model.aidetect.AiDetectTextRequest
import com.shifenmiao.model.aidetect.AiDetectTextResponse
import com.shifenmiao.model.common.AnnouncementItem
import com.shifenmiao.model.common.DataList
import com.shifenmiao.network.model.textcard.TextCardPaperListResponse
import com.shifenmiao.model.common.DataObject
import com.shifenmiao.model.common.Status
import com.shifenmiao.model.moderation.SensitiveWordCheckRequest
import com.shifenmiao.model.moderation.SensitiveWordCheckResponse
import com.shifenmiao.model.pay.alipay.AlipayResult
import com.shifenmiao.model.pay.alipay.PayEncodeParamResult
import com.shifenmiao.model.pay.alipay.PayParams
import com.shifenmiao.model.pay.google.GooglePayVerifyRequest
import com.shifenmiao.model.pay.google.GooglePlayProduct
import com.shifenmiao.model.pay.wechat.WechatPayQueryRequest
import com.shifenmiao.model.pay.wechat.WechatPrepayRequest
import com.shifenmiao.model.pay.wechat.WechatPrepayResponse
import com.shifenmiao.model.points.ConsumePoints
import com.shifenmiao.model.points.RewardPoints
import com.wanbaohe.core.model.points.MysteryBoxClaimRequest
import com.wanbaohe.core.model.points.MysteryBoxClaimResponse
import com.wanbaohe.core.model.points.MysteryBoxDrawRequest
import com.wanbaohe.core.model.points.MysteryBoxDrawResponse
import com.wanbaohe.core.model.points.MysteryBoxStatusResponse
import com.wanbaohe.core.model.points.StartGameSessionRequest
import com.wanbaohe.core.model.points.StartGameSessionResponse
import com.shifenmiao.model.remote.FontCatalogEnvelope
import com.shifenmiao.model.remote.ProductLinkEnvelope
import com.shifenmiao.model.remote.ProductLinkRequest
import com.shifenmiao.model.remote.ProductRankingEnvelope
import com.shifenmiao.model.remote.RemoteConfigListResponse
import com.shifenmiao.model.remote.WallpaperCatalogEnvelope
import com.shifenmiao.model.user.CaptchaResponse
import com.shifenmiao.model.user.Login
import com.shifenmiao.model.user.LoginRequest
import com.shifenmiao.model.user.RegisterRequest
import com.shifenmiao.model.user.SMSRequest
import com.shifenmiao.model.user.UserInviteRequest
import com.shifenmiao.model.user.GoogleLoginRequest
import com.shifenmiao.model.user.VerifyCodeRequest
import com.shifenmiao.model.user.WechatLoginRequest
import com.shifenmiao.model.voice.BaiduAsrWsAuthResponse
import com.shifenmiao.model.user.ForgotPasswordRequest
import com.shifenmiao.model.user.ResetPasswordRequest
import com.shifenmiao.model.user.UpdateNicknameRequest
import com.shifenmiao.model.user.ChangePasswordRequest
import com.shifenmiao.model.user.SendBindEmailCodeRequest
import com.shifenmiao.model.user.BindEmailRequest
import com.shifenmiao.model.user.ConfirmEmailRequest
import com.shifenmiao.network.BuildConfig
import com.shifenmiao.storage.TokenStorage
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.DELETE
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query


/**
 * val retrofit = Retrofit.Builder()
 *     .baseUrl("https://your_base_url/")
 *     .addConverterFactory(ModelProvider.AppJson.asConverterFactory("application/json".toMediaType()))
 *     .build()
 *
 * val apiService = retrofit.create(ApiService::class.java)
 */
interface ApiService {
    /**
     * 增量同步条目。
     * @param updatedAfter ISO8601 时间戳，只拉取 updated_at > updatedAfter 的数据。
     * @param listType 列表类型，对应 list_types.type_id。
     * @param category 分类 documentId（Strapi v5 稳定标识），null/空表示不过滤。
     *   服务端兼容数字 id，但数字 id 重发后会漂移，客户端只应传 documentId。
     */
    @GET("api/items/sync")
    suspend fun fetchItemsSync(
        @Query("updatedAfter") updatedAfter: String?,
        @Query("listType") listType: Int,
        @Query("category") category: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = Constants.PAGE_SIZE,
        @Query("vipLevel") vipLevel: Int = TokenStorage.getUserVipLevel(),
        @Header("X-Force-Refresh") forceRefresh: Boolean? = null,
    ): Response<DataItemLIst>

    @GET("api/blogs")
    suspend fun fetchBlogs(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
        @Query("blogType") blogType: Int = 1,
    ): Response<DataList<BlogItem>>

    /** 文章详情。:id 服务端兼容数字 id 与 documentId，客户端优先传 documentId。 */
    @GET("api/blogs/{id}")
    suspend fun fetchBlog(
        @Path("id") id: String,
        @Query("blogType") blogType: Int? = null
    ): Response<DataObject<BlogItem>>

    @GET("api/blogs/tags")
    suspend fun fetchBlogTags(
    ): Response<DataList<Tag>>

    @POST("api/blogs/feedback")
    suspend fun createFeedback(
        @Body feedbackRequest: FeedbackRequest
    ): Response<BlogItem>


    /**
     * curl -X POST http://your-strapi-url/api/upload \
     *   -F "files=@/path/to/image.jpg" \
     *   -F "ref=api::restaurant.restaurant" \
     *   -F "refId=1" \
     *   -F "field=cover"
     */
    @Multipart
    @POST("api/upload")
    fun uploadFile(
        @Part file: MultipartBody.Part? = null,
        @Part("ref") ref: RequestBody? = null,
        @Part("refId") refId: RequestBody? = null,
        @Part("field") field: RequestBody? = null
    ): Call<List<StrapiImage>>


    /**
     * agent 详情。:id 服务端兼容数字 id 与 documentId，客户端统一传 documentId（空时降级数字 id）。
     */
    @GET("api/agents/{id}")
    suspend fun fetchAgent(
        @Path("id") id: String
    ): Response<AgentItem>

    @PUT("api/agents")
    suspend fun updateAgent(
        @Body agent: Agent
    ): Response<AgentItem>

    /**
     * prompt 详情。:id 服务端兼容数字 id 与 documentId，客户端统一传 documentId（空时降级数字 id）。
     */
    @GET("api/prompts/{id}")
    suspend fun fetchPrompt(
        @Path("id") id: String
    ): Response<ChatPromptItem>

    @PUT("api/prompts")
    suspend fun updatePrompt(
        @Body prompt: ChatPrompt
    ): Response<ChatPromptItem>

    /**
     * 获取 AI 引擎和模型配置
     * @param configVersion 当前本地配置版本号，用于增量更新
     */
    @GET("api/ai/config")
    suspend fun fetchAiConfig(
        @Query("configVersion") configVersion: String? = null
    ): Response<com.shifenmiao.model.ai.config.AiConfigResponse>

    /**
     * 提交 AI 模型到后台数据库
     */
    @POST("api/ai/models")
    suspend fun submitAiModels(
        @Body request: com.shifenmiao.model.ai.SubmitModelsRequest
    ): Response<ResponseBody>

    @GET("/api/announcements")
    suspend fun fetchAnnouncements(
        @Query("filters[type]") type: String? = null
    ): Response<DataList<AnnouncementItem>>


    @GET("/api/update-logs")
    suspend fun checkUpdate(
        @Query("filters[versionCode][\$gt]") versionCode: Int = 100
    ): Response<UpdateLogs>

    /** 图文卡片远程纸张背景(Strapi text-card-paper,按 sort 升序;sort<100 为旧版举牌背景) */
    @GET("api/text-card-papers?populate=image&sort=sort:asc")
    suspend fun fetchTextCardPapers(): Response<TextCardPaperListResponse>

    @GET("api/fonts/catalog")
    suspend fun fetchFontCatalog(
        @Query("channel") channel: String,
        @Query("region") region: String?,
    ): Response<FontCatalogEnvelope>

    @GET("api/wallpapers")
    suspend fun fetchWallpapers(
        @Header("X-Force-Refresh") forceRefresh: Boolean? = null,
    ): Response<WallpaperCatalogEnvelope>

    @GET("api/product-rankings")
    suspend fun fetchProductRanking(
        @Query("provider") provider: String = "pdd",
        @Query("tab") tab: String,
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int = 20,
        @Query("keyword") keyword: String? = null,
    ): Response<ProductRankingEnvelope>

    @POST("api/products/link")
    suspend fun createProductLink(
        @Body request: ProductLinkRequest,
    ): Response<ProductLinkEnvelope>

    @GET("api/categories")
    suspend fun fetchCategories(
        @Query(UrlConstants.NEED_CACHE_PARAM_NAME) needCache: Int = 720,
    ): Response<CategoryList>

    /**
     * 增量同步分类。
     * @param updatedAfter ISO8601 时间戳，只拉取 updated_at > updatedAfter 的数据。
     */
    @GET("api/categories/sync")
    suspend fun fetchCategoriesSync(
        @Query("updatedAfter") updatedAfter: String?,
        @Header("X-Force-Refresh") forceRefresh: Boolean? = null,
    ): Response<CategoryList>

    @GET("user/delete")
    suspend fun loginOut(
        @Query("userId") userId: Int = 0
    ): Response<Status>

    @POST("user/send-code-v2")
    suspend fun sendCode(
        @Body smsRequest: SMSRequest
    ): Response<Status>

    @POST("api/auth/send-code-v2")
    suspend fun sendCodeNoCheck(
        @Body smsRequest: SMSRequest
    ): Response<Status>

    @POST("user/bind-phone")
    suspend fun bindPhone(
        @Body verifyCodeRequest: VerifyCodeRequest
    ): Response<Login>

    @POST("api/auth/phone")
    suspend fun loginByPhone(
        @Body verifyCodeRequest: VerifyCodeRequest
    ): Response<Login>

    @GET("api/remote-configs")
    suspend fun updateRemoteConfig(
        @Query("versionCode") versionCode: Int = BuildConfig.VersionCode.toInt(),
        @Query("channel") channel: String = BuildConfig.FLAVOR
    ): Response<RemoteConfigListResponse>

    /** 百度实时语音识别短期 API Key, App 持短期凭据直连百度。 */
    @GET("api/voice/asr/baidu/ws-auth")
    suspend fun getBaiduAsrWsAuth(): Response<BaiduAsrWsAuthResponse>

    @POST("api/content/check-sensitive")
    suspend fun checkSensitiveWords(
        @Body request: SensitiveWordCheckRequest
    ): Response<SensitiveWordCheckResponse>

    // ─────────────── 朱雀 AIGC 检测(go-proxy 代理) ───────────────

    /** 文本 AI 检测:ratio_confidence 为疑似 AI 占比(0-1,越高越可能是 AI) */
    @POST("ai-detect/text")
    suspend fun detectAiText(
        @Body request: AiDetectTextRequest
    ): Response<AiDetectTextResponse>

    /** 图片 AI 检测:data.confidence 为 AI 生成置信度(0-1,越高越可能是 AI 生成) */
    @POST("ai-detect/image")
    suspend fun detectAiImage(
        @Body request: AiDetectImageRequest
    ): Response<AiDetectImageResponse>

    /**
     * 使用@Body注解将一个Item对象作为请求参数。
     * Retrofit会将此对象转换为JSON格式并将其包含在请求体中。
     */
    @GET("wechat/login")
    suspend fun wechatPublicAccountLogin(
        @Query("code") code: Int
    ): Response<Login>

    @POST("api/wechat-login")
    suspend fun wechatLogin(@Body loginRequest: WechatLoginRequest): Response<Login>

    @POST("api/google-login")
    suspend fun googleLogin(@Body loginRequest: GoogleLoginRequest): Response<Login>

    @POST("api/auth/local")
    suspend fun login(@Body loginRequest: LoginRequest): Response<Login>

    @GET("api/captcha")
    suspend fun getCaptcha(): Response<CaptchaResponse>

    @POST("api/register")
    suspend fun register(@Body loginRequest: RegisterRequest): Response<Login>

    @POST("api/login")
    suspend fun loginUnified(@Body loginRequest: LoginRequest): Response<Login>

    @POST("api/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<Status>

    @POST("api/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<Status>

    @POST("user/invite")
    suspend fun applyInvitationCode(@Body userInviteRequest: UserInviteRequest): Response<Login>

    /** 修改昵称,成功返回最新用户信息与新 JWT */
    @POST("user/update-nickname")
    suspend fun updateNickname(@Body request: UpdateNicknameRequest): Response<Login>

    /** 验证码(短信或邮箱)修改密码 */
    @POST("user/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): Response<Status>

    /** 向当前用户绑定的邮箱发送验证码(修改密码用) */
    @POST("user/send-email-code")
    suspend fun sendEmailCode(@Body body: Map<String, String> = emptyMap()): Response<Status>

    /** 向待绑定的新邮箱发送验证码(绑定邮箱用) */
    @POST("user/send-bind-email-code")
    suspend fun sendBindEmailCode(@Body request: SendBindEmailCodeRequest): Response<Status>

    /** 验证码绑定新邮箱,成功返回最新用户信息与新 JWT */
    @POST("user/bind-email")
    suspend fun bindEmail(@Body request: BindEmailRequest): Response<Login>

    /** 向当前登录用户绑定的邮箱发送验证验证码(邮箱验证用,60s 冷却) */
    @POST("user/send-confirm-email-code")
    suspend fun sendConfirmEmailCode(@Body body: Map<String, String> = emptyMap()): Response<Status>

    /** 验证码确认邮箱,成功返回完整登录响应(confirmed=true) */
    @POST("user/confirm-email")
    suspend fun confirmEmail(@Body request: ConfirmEmailRequest): Response<Login>

    @GET("user/me")
    suspend fun getCurrentUser(): Response<Login>

    @POST("game/session/start")
    suspend fun startGameSession(@Body request: StartGameSessionRequest): Response<StartGameSessionResponse>

    @POST("user/consume-points")
    suspend fun consumePoints(@Body consumePoints: ConsumePoints): Response<Login>

    @POST("user/reward-points")
    suspend fun rewardPoints(@Body rewardPoints: RewardPoints): Response<Login>

    @GET("user/mystery-box/status")
    suspend fun getMysteryBoxStatus(): Response<MysteryBoxStatusResponse>

    @POST("user/mystery-box/draw")
    suspend fun drawMysteryBox(@Body request: MysteryBoxDrawRequest): Response<MysteryBoxDrawResponse>

    @POST("user/mystery-box/claim")
    suspend fun claimMysteryBox(@Body request: MysteryBoxClaimRequest): Response<MysteryBoxClaimResponse>


    @POST("alipay/alipay-return")
    suspend fun alipayReturnVerify(
        @Body alipayResult: AlipayResult
    ): Response<Login>

    @POST("alipay/payment")
    suspend fun getAliPayOrder(
        @Body payParams: PayParams
    ): Response<PayEncodeParamResult>

    @POST("wechat/pay/transaction")
    suspend fun wechatReturnVerify(
        @Body payRequest: WechatPayQueryRequest
    ): Response<Login>

    @POST("wechat/pay/prepare")
    suspend fun wechatPayOrder(
        @Body payParams: WechatPrepayRequest
    ): Response<WechatPrepayResponse>

    // ─────────────── Google Play Billing (google 渠道积分商品) ───────────────

    /** google 渠道商品目录: productId 与积分的映射 */
    @GET("google/pay/products")
    suspend fun googlePlayProducts(): Response<List<GooglePlayProduct>>

    /** 服务端验单(Google Play Developer API)并幂等发放积分, 返回最新用户信息 */
    @POST("google/pay/verify")
    suspend fun googlePlayVerify(
        @Body request: GooglePayVerifyRequest
    ): Response<Login>


    // ─────────────── 评论 (strapi-plugin-comments via go-proxy) ───────────────
    //
    // 路径对齐 go-proxy 任务三输出:
    //   GET    /api/comments/{documentId}                 -> 列表 (允许游客)
    //   POST   /api/comments/{documentId}                 -> 发表评论 (JWT)
    //   POST   /api/comments/{documentId}/{parentId}      -> 回复评论 (JWT)
    //   DELETE /api/comments/admin/{commentId}            -> 管理员删除 (JWT+Admin)
    //   PUT    /api/comments/admin/{commentId}            -> 管理员屏蔽 (JWT+Admin)

    @GET("api/comments/{documentId}")
    suspend fun listComments(
        @Path("documentId") documentId: String,
        @Query("uid") uid: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): Response<CommentListResponse>

    @POST("api/comments/{documentId}")
    suspend fun createComment(
        @Path("documentId") documentId: String,
        @Query("uid") uid: String? = null,
        @Body body: CreateCommentRequest,
    ): Response<CommentEnvelope>

    @POST("api/comments/{documentId}/{parentId}")
    suspend fun replyComment(
        @Path("documentId") documentId: String,
        @Path("parentId") parentId: Int,
        @Query("uid") uid: String? = null,
        @Body body: CreateCommentRequest,
    ): Response<CommentEnvelope>

    /** 我发表的评论(消息中心"我发表的评论" section,需 JWT) */
    @GET("api/comments/mine")
    suspend fun listMyComments(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): Response<MyCommentListResponse>

    @DELETE("api/comments/admin/{commentId}")
    suspend fun adminDeleteComment(
        @Path("commentId") commentId: Int,
    ): Response<CommentEnvelope>

    @PUT("api/comments/admin/{commentId}")
    suspend fun adminUpdateComment(
        @Path("commentId") commentId: Int,
        @Body body: UpdateCommentRequest,
    ): Response<CommentEnvelope>

    // ─────────────── 消息中心 (go-proxy, 需 JWT) ───────────────

    /** 通知列表(read / type 传 null 表示不过滤) */
    @GET("/api/user-notifications")
    suspend fun listUserNotifications(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Query("read") read: Boolean? = null,
        @Query("type") type: String? = null,
    ): Response<UserNotificationListResponse>

    /** 单条标记已读 */
    @POST("/api/user-notifications/{id}/read")
    suspend fun markNotificationRead(
        @Path("id") id: Int,
    ): Response<ResponseBody>

    /** 全部标记已读 */
    @POST("/api/user-notifications/read-all")
    suspend fun markAllNotificationsRead(): Response<ResponseBody>

    /** 未读数 */
    @GET("/api/user-notifications/unread-count")
    suspend fun unreadNotificationCount(): Response<UnreadCountResponse>

    // ─────────────── FCM 推送 token (go-proxy, 需登录 JWT) ───────────────

    /** 上报/绑定 FCM token */
    @POST("user/fcm-token")
    suspend fun uploadFcmToken(
        @Body body: FcmTokenRequest,
    ): Response<ResponseBody>

    /** 解绑 FCM token(DELETE 带 body 需显式 hasBody) */
    @HTTP(method = "DELETE", path = "user/fcm-token", hasBody = true)
    suspend fun deleteFcmToken(
        @Body body: FcmTokenDeleteRequest,
    ): Response<ResponseBody>
}

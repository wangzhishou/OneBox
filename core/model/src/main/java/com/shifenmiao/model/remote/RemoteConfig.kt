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

package com.shifenmiao.model.remote

import android.os.Parcelable
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.Constants
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.BuildConfig
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.common.Meta
import com.shifenmiao.model.webview.WebResourceRuleDto
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import java.util.Objects

@Parcelize
@Serializable
data class RemoteConfig(
    /**
     * 当前版本号
     */
    val version: Int? = 0,
    /**
     * 是否网络缓存
     */
    val networkCache: Boolean? = true,
    /**
     * 是否显示Map
     * key 是 screen 的 id
     * value 是 布尔值
     */
    /**
     * 在页面打开的时候兼听则明, 如果用户没有绑定手机号,提示绑定手机号
     */
    val forceBindPhone: Boolean? = false,

    /**
     * 微信登录以后是否绑定手机号
     */
    val needWechatBindPhone: Boolean? = false,

    /**
     * 登录的时候绑定手机号
     */
    val loginBindPhone: Boolean? = ShowBindPhoneConfig.getConfigByFlavor().isShow,

    /**
     * 管理员权限对应的最低 VIP 等级。
     *
     * 该字段故意默认 `null`：
     * - 服务端未下发时，由消费端回退到本地默认值（当前为 10）；
     * - 避免因为 data class 默认值参与反序列化，导致“未下发”被误判为“显式下发默认值”。
     */
    val adminVipLevel: Int? = null,

    /**
     * AI 图像处理（百度图像处理，如 markup-layers「AI 处理」）单次消耗积分。
     *
     * 与 [adminVipLevel] 同款意图：默认 `null` 表示服务端未下发，
     * 由消费端回退到本地默认值（当前为 200），避免“未下发”被误判为“显式下发默认值”。
     */
    val aiImageProcessPoints: Int? = null,

    /**
     * AI 解读类能力(如健康记录「AI 解读」)单次消耗积分。
     *
     * 与 [aiImageProcessPoints] 同款意图:默认 `null` 表示服务端未下发,
     * 由消费端回退到本地默认值(当前为 200)。
     */
    val aiHealthInsightPoints: Int? = null,

    /**
     * Agent 单个工具的默认执行超时。
     *
     * 单位秒；默认 `null` 表示服务端未下发，由消费端回退到本地默认值（当前为 60）。
     * 工具自身声明的 ToolExecutionConfig.executionTimeoutMs 优先级高于本字段。
     */
    val agentToolTimeoutSeconds: Int? = null,

    /**
     * 网络请求访问的token。
     * 按渠道隔离：国内渠道与 google 渠道使用不同的默认 token，
     * 见 core/r 中 src/domestic / src/google 的 UrlConstantsFlavor。
     */
    val accessToken: String? = UrlConstants.REMOTE_CONFIG_ACCESS_TOKEN,

    /**
     * 请求网络的URL
     */
    val requestUrl: String? = null,

    /**
     * AI Agent 更新间隔
     */
    val aiAgentUpdateInterval: Int? = Constants.AI_AGENT_UPDATE_INTERVAL,

    /**
     * AI内容提示
     */
    val aiNotice: String? = AppContext.getString(R.string.ai_content_notice),
    val defaultEngines: List<String>? = AiEngineConfig.getFlavorFallbackEngines(FlavorType.fromName()),
    val aiCanSetting: Boolean? = AiEngineConfig.getCanAISetting(FlavorType.fromName()),

    /**
     * AI 聊天快速开始文案，支持远程下发（兼容旧版客户端）。
     * 可以配置多条，前端每次随机展示其中 4 条。
     *
     * 各模块入口（笔记/网址/象棋/五子棋/国际象棋）的「AI 创建」预填词已解耦为独立
     * 字符串资源（ai_prefill_*），不再依赖本列表下标。
     */
    val chatQuickStartPrompts: List<String>? = defaultChatQuickStartPrompts(),

    /**
     * AI 聊天快速开始条目(文案 + 模块标识),支持远程下发。
     *
     * 与旧字段 [chatQuickStartPrompts] 并存:老客户端不认识本字段(AppJson ignoreUnknownKeys),
     * 会继续用旧字段渲染 chip;新客户端在本字段非空时优先用它渲染卡片(按 module 取 Screen
     * 同款图标),否则回退旧字段/本地兜底。module 为 Screen 的 simpleName
     * (见 core:ui 的 ScreenUtils.simpleName(),如 "Bookkeeping"、"Schedule"),
     * null = 通用文案,用默认图标。
     */
    val chatQuickStartItems: List<ChatQuickStartItem>? = null,

    /**
     *  网络超时时间, 单位分钟
     */
    val timeOut: Long? = 3L,

    /**
     * 提示词催眠,有些AI胡咧咧,政治不正确, 用于紧急狗头保命
     */
    val aiPromptSuffix: String? = AppContext.getString(R.string.ai_prompt_suffix),

    /**
     * 缓存时间
     * 单位秒
     */
    val cacheTimeout: Int? = 24 * 60 * 60,

    /**
     * 手动下拉刷新冷却时间。
     * 单位秒，默认 30 秒；服务端可动态调整。
     */
    val manualRefreshCooldown: Int? = 30,

    /**
     * App 启动全量同步间隔。
     * 单位秒，默认 3 天；服务端可动态调整。
     * 配合 lastFullSyncAt 水位线控制启动时的全量同步频率。
     */
    val appLaunchSyncIntervalSeconds: Int? = 3 * 24 * 60 * 60,

    /**
     * 进入列表页增量同步的冷却时间。
     * 单位秒，默认 1 天，按 listType 维度持久化（杀进程不重置）；
     * 内容更新频率低时可在服务端调大，无需发版。
     */
    val pageEnterSyncIntervalSeconds: Int? = 24 * 60 * 60,

    /**
     * 博客列表
     */
    val helpBlogIds: Map<String, Int>? = mapOf(
        "AISetting" to 7
    ),

    /**
     * 默认工作引擎名称（DEFAULT 槽位）
     */
    val defaultWorkingEngine: String? = AiEngineConfig.getDefaultWorkingEngine(),

    /**
     * 默认工作模型名称（DEFAULT 槽位），null 表示使用该引擎第一个可用模型
     */
    val defaultWorkingModel: String? = AiEngineConfig.getDefaultWorkingModel(),

    /**
     * 默认快速任务引擎名称（FAST 槽位）
     */
    val defaultFastEngine: String? = AiEngineConfig.getDefaultFastEngine(),

    /**
     * 默认快速任务模型名称（FAST 槽位），null 表示使用该引擎第一个可用模型
     */
    val defaultFastModel: String? = AiEngineConfig.getDefaultFastModel(),

    /**
     * 默认 AI 互聊引擎 A 名称（DUEL_A 槽位）
     */
    val defaultDuelAEngine: String? = AiEngineConfig.getDefaultDuelAEngine(),

    /**
     * 默认 AI 互聊模型 A 名称（DUEL_A 槽位），null 表示使用该引擎第一个可用模型
     */
    val defaultDuelAModel: String? = AiEngineConfig.getDefaultDuelAModel(),

    /**
     * 默认 AI 互聊引擎 B 名称（DUEL_B 槽位）
     */
    val defaultDuelBEngine: String? = AiEngineConfig.getDefaultDuelBEngine(),

    /**
     * 默认 AI 互聊模型 B 名称（DUEL_B 槽位），null 表示使用该引擎第一个可用模型
     */
    val defaultDuelBModel: String? = AiEngineConfig.getDefaultDuelBModel(),

    /**
     * WebView 资源拦截规则。
     *
     * 由 feature:webview 的 [com.shifenmiao.webview.resource.WebResourceEngine] 消费；
     * 与代码内硬编码的内置规则（tailwindcss 等）一起构成完整的资源加载策略。
     * `null` 或空列表表示服务端未下发任何规则，仅使用内置规则。
     *
     * 完整字段说明 + JSON 示例见 [WebResourceRuleDto]。
     *
     * 服务端最小下发示例（仅一条 host → asset 规则）：
     * ```json
     * {
     *   "webViewResourceRules": [
     *     {
     *       "matchKind": "host",
     *       "matchValue": "cdn.tailwindcss.com",
     *       "ruleKind": "asset",
     *       "assetPath": "js/tailwindcss.js"
     *     }
     *   ]
     * }
     * ```
     */
    val webViewResourceRules: List<WebResourceRuleDto>? = null,

    /**
     * 保存 Prompt（新增/编辑）前是否进行敏感词校验
     */
    val enablePromptSensitiveCheck: Boolean? = PromptSensitiveCheckConfig.getConfigByFlavor().isEnabled,

    /**
     * 保存 Agent（新增/编辑）前是否进行敏感词校验
     */
    val enableAgentSensitiveCheck: Boolean? = AgentSensitiveCheckConfig.getConfigByFlavor().isEnabled,

    /**
     * 微信群二维码图片URL，动态下发
     */
    val wechatGroupQrcodeUrl: String? = null,

    /**
     * 中国古诗词接口地址，动态下发
     */
    val poemApiUrl: String? = null,

    /** 中国象棋 Fairy-Stockfish 权重地址。其他棋类字段追加在 Parcelable 末尾。 */
    val xiangqiEngineWeightsUrl: String? = null,

    /**
     * 设置ai token的权限,动态下发
     */
    val canSetAiToken: Boolean? = false,

    /**
     * AIGC 隐式标识中使用的主体统一社会信用代码。
     *
     * 远端可动态下发，用于在不发版的情况下更换服务提供者主体信息。
     * 应为 18 位统一社会信用代码；不合规时消费端回退到本地默认值。
     */
    val aigcSubjectUscc: String? = "91110114MACY9KQ17M",

    /**
     * 躲避 30 秒小游戏通关奖励积分。
     *
     * 远端可动态调整，用于运营活动或 AB 实验；未下发时默认 100 分（与服务端策略一致）。
     */
    val survive30sWinPoints: Int? = 100,

    /**
     * 「广告看看看」单次激励广告观看奖励积分。
     *
     * 远端可动态调整；默认 `null` 表示服务端未下发，
     * 消费端(feature/ad-watch)回退到本地默认 15 分。
     */
    val adWatchRewardPoints: Int? = null,

    /**
     * 「广告看看看」是否启用第三方广告平台服务端回调 (SSV) 入账。
     *
     * `true` 时客户端看完激励广告不再直报 `/user/reward-points`，改为刷新 `/user/me` 同步服务端已入账余额；
     * 在 AdMob / GroMore 后台配置完成并校验回调后由远程配置统一切换。
     */
    val adWatchSsvEnabled: Boolean? = null,

    /**
     * 祈福墙各 tab 文案，远程下发。
     *
     * 出于合规（宗教类文案）考虑，APK 内置仅为中性兜底文案；
     * `null`、空列表或缺少对应 type 的条目时，消费端回退到本地兜底文案。
     * 字段说明与 JSON 示例见 [BlessingWallTabText]。
     */
    val blessingWallTabTexts: List<BlessingWallTabText>? = null,

    /**
     * 语音输入配置，远程下发。
     *
     * 海外渠道走系统语音识别；国内渠道默认走百度实时识别（或按 [VoiceInputConfig.engine] 走自建 FunASR）。
     */
    val voiceInput: VoiceInputConfig? = null,

    /**
     * 开源版本更新提醒配置，远程下发。
     *
     * 网关按 channel + versionCode ≤ 本机取"最近一行"配置，因此本字段既能对全部装机生效，
     * 也能只对某个版本段生效（例如只催特别老、必须升级的版本）。
     * 默认 `null` = 未下发 = 不弹窗：不认识本字段的老客户端只会继续用设置页里的角标与副标题，
     * 所以新增本字段对线上老版本零影响。详见 [AppUpdateConfig]。
     */
    val appUpdate: AppUpdateConfig? = null,

    /**
     * 端侧 OCR 模型压缩包下载地址，动态下发；未下发或为空时回退到内置地址。
     * 仅用于换源，更换模型内容仍需同步更新客户端的包 ID 与 SHA-256。
     */
    val ocrModelPackUrl: String? = null,

    /**
     * Chat 端侧 Gemma 3 1B 模型下载地址，动态下发；未下发或为空时回退到内置地址。
     */
    val localChatGemma3ModelUrl: String? = null,

    /**
     * Chat 端侧 Qwen3 0.6B 模型下载地址，动态下发；未下发或为空时回退到内置地址。
     */
    val localChatQwen3ModelUrl: String? = null,

    /** 旧版翻译页腾讯 Hy-MT2 端侧模型下载地址；新版本保留此字段供旧客户端使用。 */
    val localTranslationModelUrl: String? = null,

    /**
     * Agent 单个工具结果的默认字符上限。
     *
     * 作为所有工具的全局上限：工具自身声明的 maxResultLength 更小时以工具为准；
     * 未声明时直接使用本值。默认 `null` 表示服务端未下发，由消费端回退到本地默认值
     * （当前 8192）。端侧/小上下文模型在回灌上下文时还会按上下文窗口进一步收紧。
     *
     * 注意：RemoteConfig 是 Parcelable，本字段必须追加在类末尾；老缓存按字段声明顺序
     * 读取，插在中间会让后续字段整体错位。
     */
    val agentToolMaxResultChars: Int? = null,

    /**
     * LiteRT 端侧 OCR 模型包配置（动态下发，替代旧 ONNX 版 [ocrModelPackUrl]）。
     * 老版本客户端仍读取 [ocrModelPackUrl]，互不影响；新版本服务端可随时热更新 packId/url/sha256。
     *
     * 必须追加在 Parcelable 末尾。
     */
    val litertOcrModel: LiteRtOcrModelConfig? = null,

    /**
     * LiteRT 端侧抠图模型配置（动态下发 `.tflite` 版本、地址与 SHA-256）。
     *
     * 必须追加在 Parcelable 末尾。
     */
    val litertCutoutModel: LiteRtCutoutModelConfig? = null,

    /**
     * 页面帮助/动态内容文章的 Strapi documentId，key 为页面标识。
     * 页面可提供本地默认值；远程值优先，空字符串用于隐藏入口。必须追加在 Parcelable 末尾。
     */
    val helpBlogDocumentIds: Map<String, String>? = null,

    /**
     * Hy-MT3 端侧翻译模型下载地址。与旧版 [localTranslationModelUrl] 分离，避免旧客户端
     * 把新模型下载成 Hy-MT2 文件名；未下发或为空时回退 [LocalTranslationModel.DEFAULT_DOWNLOAD_URL]。
     * 必须追加在 Parcelable 末尾。
     */
    val localTranslationModelV3Url: String? = null,

    /**
     * FOSS 渠道外部浏览器打赏渠道列表（如 Ko-fi、GitHub Sponsors、爱发电等），动态下发；
     * 每项包含标题与网址，未下发或为空时回退默认 Ko-fi（`https://ko-fi.com/wangzhishou`）。
     * 必须追加在 Parcelable 末尾。
     *
     * 服务端下发示例：
     * ```json
     * {
     *   "fossDonateChannels": [
     *     { "title": "Ko-fi", "url": "https://ko-fi.com/wangzhishou" }
     *   ]
     * }
     * ```
     */
    val fossDonateChannels: List<ExternalDonateChannel>? = defaultFossDonateChannels(),

    /**
     * 棋类（中国象棋、国际象棋、五子棋）人机标准开局战胜专业引擎单次奖励积分。
     *
     * 远端可动态调整；未下发时默认 100 分，下发 <= 0 可关闭奖励。
     * 必须追加在 Parcelable 末尾。
     */
    val boardGameWinRewardPoints: Int? = 100,

    /**
     * 赚积分小游戏的辅助/续命消耗策略（棋类悔棋、弹球续命、坚持30秒复活等）。
     * 未下发时使用客户端内置默认值；单项单价 <= 0 表示该项全免费。
     * 必须追加在 Parcelable 末尾。
     */
    val gamePointsConfig: GamePointsConfig? = null,

    /**
     * 端侧语音转录主力模型下载地址（海外渠道默认 Parakeet-TDT 0.6B v3）。
     * 未下发或为空时回退 LocalAsrModel.defaultDownloadUrl。必须追加在 Parcelable 末尾。
     */
    val localAsrModelUrl: String? = null,

    /**
     * 端侧语音转录旧版兼容模型下载地址（Whisper Tiny，供旧客户端与已安装模型使用）。
     * 未下发或为空时回退 LocalAsrModel.legacyDefaultDownloadUrl。必须追加在 Parcelable 末尾。
     */
    val localAsrLegacyModelUrl: String? = null,

    /**
     * 围棋 KataGo、五子棋 Rapfi、国际象棋 Stockfish 权重镜像地址。
     * 与中国象棋一样，缺失或 null 保留上次配置，空字符串恢复内置源。
     * 仅允许换源，文件长度和 SHA-256 仍由客户端校验。
     */
    val weiqiEngineWeightsUrl: String? = null,
    val gomokuEngineWeightsUrl: String? = null,
    val chessEngineWeightsUrl: String? = null,

    /**
     * 主列表信息流广告配置（开关 + 灰度比例 + 间隔 + 各渠道代码位 ID）。
     * 默认 null 表示未下发，消费端（feature/ads）保持关闭。
     * 必须追加在 Parcelable 末尾。
     */
    val homeFeedAds: HomeFeedAdsConfig? = null,

    /** 古诗词离线语料库压缩包下载地址，未下发时回退内置默认地址。必须追加在 Parcelable 末尾。 */
    val poemDbUrl: String? = null,

    /** 古诗词离线语料库压缩包 SHA-256，与 poemDbUrl 配套下发；仅使用内置地址时回退内置校验值。 */
    val poemDbSha256: String? = null,

    /**
     * R2 大文件短期签名下载配置；默认 null/false 保持原有公开裸链下载。
     * 必须追加在 Parcelable 末尾。详见 [R2DownloadConfig]。
     */
    val r2Download: R2DownloadConfig? = null,

    /**
     * 奇匣盲盒远程开关与限额配置；默认 null 使用客户端内置默认值。
     * 必须追加在 Parcelable 末尾。详见 [MysteryBoxRemoteConfig]。
     */
    val mysteryBox: MysteryBoxRemoteConfig? = null,

    /**
     * AI 生成图片显式标识提示文案；默认 null 使用本地多语言字符串 ai_generated_image_notice。
     * 仅国内渠道展示，海外(google / foss)忽略。必须追加在 Parcelable 末尾。
     */
    val aiImageNotice: String? = null,

    /** 邀请好友奖励积分展示值（须与服务端实发一致）；默认 500，下发 <=0 时隐藏积分页邀请卡片。必须追加在 Parcelable 末尾。 */
    val inviteRewardPoints: Int? = 500,
) : Parcelable {

    /**
     * Merge remote config coming from network as a *patch* on top of current config.
     *
     * Contract — for each field, override current value **iff** the network side
     * has a configured value AND that value differs from the current one:
     * - "Configured" = non-null (and non-blank for `String` except explicit board engine URL resets).
     * - "Differs"    = `netValue != currentValue` via `equals`.
     *
     * Otherwise the current value is preserved. This avoids two failure modes:
     *  1. Server omits a key (serialized as `null`): without this, naively
     *     overwriting the whole local config would drop locally-cached values
     *     for those fields (e.g. `requestUrl` reset to `null`, AI engine
     *     defaults wiped, etc.).
     *  2. Server echoes the same value back: without the equality check, every
     *     poll would trigger a redundant MMKV write for nothing.
     *
     * Known limitation:
     * For fields with a **non-null data class default** (e.g. `version: Int? = 0`,
     * `networkCache: Boolean? = true`), kotlinx-serialization applies the
     * default when the key is absent from the server payload. That makes
     * "server omitted the key" indistinguishable from "server explicitly sent
     * the default value", so an absent field can still overwrite a divergent
     * local value with the data class default. To eliminate this, change all
     * field defaults to `null` and provide fallbacks at consumer sites.
     */
    fun mergeWithNetwork(net: RemoteConfig): RemoteConfig = copy(
        version = mergeField(net.version, version),
        networkCache = mergeField(net.networkCache, networkCache),
        forceBindPhone = mergeField(net.forceBindPhone, forceBindPhone),
        needWechatBindPhone = mergeField(net.needWechatBindPhone, needWechatBindPhone),
        loginBindPhone = mergeField(net.loginBindPhone, loginBindPhone),
        adminVipLevel = mergeField(net.adminVipLevel, adminVipLevel),
        aiImageProcessPoints = mergeField(net.aiImageProcessPoints, aiImageProcessPoints),
        aiHealthInsightPoints = mergeField(net.aiHealthInsightPoints, aiHealthInsightPoints),
        agentToolTimeoutSeconds = mergeField(net.agentToolTimeoutSeconds, agentToolTimeoutSeconds),
        agentToolMaxResultChars = mergeField(net.agentToolMaxResultChars, agentToolMaxResultChars),
        accessToken = mergeField(net.accessToken, accessToken) { !it.isNullOrBlank() },
        requestUrl = mergeField(net.requestUrl, requestUrl) { !it.isNullOrBlank() },
        aiAgentUpdateInterval = mergeField(net.aiAgentUpdateInterval, aiAgentUpdateInterval),
        aiNotice = mergeField(net.aiNotice, aiNotice),
        defaultEngines = mergeField(net.defaultEngines, defaultEngines),
        aiCanSetting = mergeField(net.aiCanSetting, aiCanSetting),
        chatQuickStartPrompts = mergeField(net.chatQuickStartPrompts, chatQuickStartPrompts),
        chatQuickStartItems = mergeField(net.chatQuickStartItems, chatQuickStartItems),
        timeOut = mergeField(net.timeOut, timeOut),
        aiPromptSuffix = mergeField(net.aiPromptSuffix, aiPromptSuffix),
        cacheTimeout = mergeField(net.cacheTimeout, cacheTimeout),
        manualRefreshCooldown = mergeField(net.manualRefreshCooldown, manualRefreshCooldown),
        appLaunchSyncIntervalSeconds = mergeField(net.appLaunchSyncIntervalSeconds, appLaunchSyncIntervalSeconds),
        pageEnterSyncIntervalSeconds = mergeField(net.pageEnterSyncIntervalSeconds, pageEnterSyncIntervalSeconds),
        helpBlogIds = mergeField(net.helpBlogIds, helpBlogIds),
        helpBlogDocumentIds = mergeField(net.helpBlogDocumentIds, helpBlogDocumentIds),
        defaultWorkingEngine = mergeField(net.defaultWorkingEngine, defaultWorkingEngine) { !it.isNullOrBlank() },
        defaultWorkingModel = mergeField(net.defaultWorkingModel, defaultWorkingModel) { !it.isNullOrBlank() },
        defaultFastEngine = mergeField(net.defaultFastEngine, defaultFastEngine) { !it.isNullOrBlank() },
        defaultFastModel = mergeField(net.defaultFastModel, defaultFastModel) { !it.isNullOrBlank() },
        defaultDuelAEngine = mergeField(net.defaultDuelAEngine, defaultDuelAEngine) { !it.isNullOrBlank() },
        defaultDuelAModel = mergeField(net.defaultDuelAModel, defaultDuelAModel) { !it.isNullOrBlank() },
        defaultDuelBEngine = mergeField(net.defaultDuelBEngine, defaultDuelBEngine) { !it.isNullOrBlank() },
        defaultDuelBModel = mergeField(net.defaultDuelBModel, defaultDuelBModel) { !it.isNullOrBlank() },
        webViewResourceRules = mergeField(net.webViewResourceRules, webViewResourceRules),
        enablePromptSensitiveCheck = mergeField(net.enablePromptSensitiveCheck, enablePromptSensitiveCheck),
        enableAgentSensitiveCheck = mergeField(net.enableAgentSensitiveCheck, enableAgentSensitiveCheck),
        wechatGroupQrcodeUrl = mergeField(net.wechatGroupQrcodeUrl, wechatGroupQrcodeUrl) { !it.isNullOrBlank() },
        poemApiUrl = mergeField(net.poemApiUrl, poemApiUrl) { !it.isNullOrBlank() },
        xiangqiEngineWeightsUrl = mergeField(net.xiangqiEngineWeightsUrl, xiangqiEngineWeightsUrl),
        weiqiEngineWeightsUrl = mergeField(net.weiqiEngineWeightsUrl, weiqiEngineWeightsUrl),
        gomokuEngineWeightsUrl = mergeField(net.gomokuEngineWeightsUrl, gomokuEngineWeightsUrl),
        chessEngineWeightsUrl = mergeField(net.chessEngineWeightsUrl, chessEngineWeightsUrl),
        ocrModelPackUrl = mergeField(net.ocrModelPackUrl, ocrModelPackUrl) { !it.isNullOrBlank() },
        localChatGemma3ModelUrl = mergeField(net.localChatGemma3ModelUrl, localChatGemma3ModelUrl) { !it.isNullOrBlank() },
        localChatQwen3ModelUrl = mergeField(net.localChatQwen3ModelUrl, localChatQwen3ModelUrl) { !it.isNullOrBlank() },
        localTranslationModelUrl = mergeField(net.localTranslationModelUrl, localTranslationModelUrl) { !it.isNullOrBlank() },
        canSetAiToken = mergeField(net.canSetAiToken, canSetAiToken),
        aigcSubjectUscc = mergeField(net.aigcSubjectUscc, aigcSubjectUscc) { !it.isNullOrBlank() },
        survive30sWinPoints = mergeField(net.survive30sWinPoints, survive30sWinPoints),
        adWatchRewardPoints = mergeField(net.adWatchRewardPoints, adWatchRewardPoints),
        adWatchSsvEnabled = mergeField(net.adWatchSsvEnabled, adWatchSsvEnabled),
        blessingWallTabTexts = mergeField(net.blessingWallTabTexts, blessingWallTabTexts),
        voiceInput = mergeField(net.voiceInput, voiceInput),
        appUpdate = mergeField(net.appUpdate, appUpdate),
        litertOcrModel = mergeField(net.litertOcrModel, litertOcrModel),
        litertCutoutModel = mergeField(net.litertCutoutModel, litertCutoutModel),
        localTranslationModelV3Url = mergeField(net.localTranslationModelV3Url, localTranslationModelV3Url) { !it.isNullOrBlank() },
        fossDonateChannels = mergeField(net.fossDonateChannels, fossDonateChannels) { !it.isNullOrEmpty() },
        boardGameWinRewardPoints = mergeField(net.boardGameWinRewardPoints, boardGameWinRewardPoints),
        gamePointsConfig = mergeField(net.gamePointsConfig, gamePointsConfig),
        localAsrModelUrl = mergeField(net.localAsrModelUrl, localAsrModelUrl) { !it.isNullOrBlank() },
        localAsrLegacyModelUrl = mergeField(net.localAsrLegacyModelUrl, localAsrLegacyModelUrl) { !it.isNullOrBlank() },
        homeFeedAds = mergeField(net.homeFeedAds, homeFeedAds),
        poemDbUrl = mergeField(net.poemDbUrl, poemDbUrl) { !it.isNullOrBlank() },
        poemDbSha256 = mergeField(net.poemDbSha256, poemDbSha256) { !it.isNullOrBlank() },
        r2Download = mergeField(net.r2Download, r2Download),
        mysteryBox = mergeField(net.mysteryBox, mysteryBox),
        aiImageNotice = mergeField(net.aiImageNotice, aiImageNotice) { !it.isNullOrBlank() },
        inviteRewardPoints = mergeField(net.inviteRewardPoints, inviteRewardPoints),
    )

    /**
     * Patch a single field: return [netValue] if it is [isConfigured] AND differs
     * from [currentValue], otherwise keep [currentValue]. The `isConfigured`
     * predicate defaults to "non-null"; pass [String::isNotBlank] for strings
     * where empty / whitespace should be treated as "not set".
     */
    private fun <T> mergeField(
        netValue: T?,
        currentValue: T?,
        isConfigured: (T?) -> Boolean = { it != null }
    ): T? = if (isConfigured(netValue) && netValue != currentValue) netValue else currentValue

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RemoteConfig) return false

        return version == other.version &&
                accessToken == other.accessToken &&
                requestUrl == other.requestUrl &&
                aiAgentUpdateInterval == other.aiAgentUpdateInterval &&
                aiNotice == other.aiNotice &&
                defaultEngines == other.defaultEngines &&
                aiCanSetting == other.aiCanSetting &&
                chatQuickStartPrompts == other.chatQuickStartPrompts &&
                chatQuickStartItems == other.chatQuickStartItems &&
                timeOut == other.timeOut &&
                aiPromptSuffix == other.aiPromptSuffix &&
                cacheTimeout == other.cacheTimeout &&
                manualRefreshCooldown == other.manualRefreshCooldown &&
                appLaunchSyncIntervalSeconds == other.appLaunchSyncIntervalSeconds &&
                pageEnterSyncIntervalSeconds == other.pageEnterSyncIntervalSeconds &&
                networkCache == other.networkCache &&
                forceBindPhone == other.forceBindPhone &&
                needWechatBindPhone == other.needWechatBindPhone &&
                loginBindPhone == other.loginBindPhone &&
                adminVipLevel == other.adminVipLevel &&
                aiImageProcessPoints == other.aiImageProcessPoints &&
                aiHealthInsightPoints == other.aiHealthInsightPoints &&
                agentToolTimeoutSeconds == other.agentToolTimeoutSeconds &&
                agentToolMaxResultChars == other.agentToolMaxResultChars &&
                helpBlogIds == other.helpBlogIds &&
                helpBlogDocumentIds == other.helpBlogDocumentIds &&
                webViewResourceRules == other.webViewResourceRules &&
                defaultWorkingEngine == other.defaultWorkingEngine &&
                defaultWorkingModel == other.defaultWorkingModel &&
                defaultFastEngine == other.defaultFastEngine &&
                defaultFastModel == other.defaultFastModel &&
                defaultDuelAEngine == other.defaultDuelAEngine &&
                defaultDuelAModel == other.defaultDuelAModel &&
                defaultDuelBEngine == other.defaultDuelBEngine &&
                defaultDuelBModel == other.defaultDuelBModel &&
                enablePromptSensitiveCheck == other.enablePromptSensitiveCheck &&
                enableAgentSensitiveCheck == other.enableAgentSensitiveCheck &&
                wechatGroupQrcodeUrl == other.wechatGroupQrcodeUrl &&
                poemApiUrl == other.poemApiUrl &&
                xiangqiEngineWeightsUrl == other.xiangqiEngineWeightsUrl &&
                weiqiEngineWeightsUrl == other.weiqiEngineWeightsUrl &&
                gomokuEngineWeightsUrl == other.gomokuEngineWeightsUrl &&
                chessEngineWeightsUrl == other.chessEngineWeightsUrl &&
                ocrModelPackUrl == other.ocrModelPackUrl &&
                localChatGemma3ModelUrl == other.localChatGemma3ModelUrl &&
                localChatQwen3ModelUrl == other.localChatQwen3ModelUrl &&
                localTranslationModelUrl == other.localTranslationModelUrl &&
                canSetAiToken == other.canSetAiToken &&
                aigcSubjectUscc == other.aigcSubjectUscc &&
                survive30sWinPoints == other.survive30sWinPoints &&
                adWatchRewardPoints == other.adWatchRewardPoints &&
                adWatchSsvEnabled == other.adWatchSsvEnabled &&
                blessingWallTabTexts == other.blessingWallTabTexts &&
                voiceInput == other.voiceInput &&
                appUpdate == other.appUpdate &&
                litertOcrModel == other.litertOcrModel &&
                litertCutoutModel == other.litertCutoutModel &&
                localTranslationModelV3Url == other.localTranslationModelV3Url &&
                fossDonateChannels == other.fossDonateChannels &&
                boardGameWinRewardPoints == other.boardGameWinRewardPoints &&
                gamePointsConfig == other.gamePointsConfig &&
                localAsrModelUrl == other.localAsrModelUrl &&
                localAsrLegacyModelUrl == other.localAsrLegacyModelUrl &&
                homeFeedAds == other.homeFeedAds &&
                poemDbUrl == other.poemDbUrl &&
                poemDbSha256 == other.poemDbSha256 &&
                r2Download == other.r2Download &&
                mysteryBox == other.mysteryBox &&
                aiImageNotice == other.aiImageNotice &&
                inviteRewardPoints == other.inviteRewardPoints
    }

    override fun hashCode(): Int {
        return Objects.hash(
            version,
            accessToken,
            requestUrl,
            aiAgentUpdateInterval,
            aiNotice,
            defaultEngines,
            aiCanSetting,
            chatQuickStartPrompts,
            chatQuickStartItems,
            timeOut,
            aiPromptSuffix,
            cacheTimeout,
            manualRefreshCooldown,
            appLaunchSyncIntervalSeconds,
            pageEnterSyncIntervalSeconds,
            networkCache,
            forceBindPhone,
            needWechatBindPhone,
            loginBindPhone,
            adminVipLevel,
            aiImageProcessPoints,
            aiHealthInsightPoints,
            agentToolTimeoutSeconds,
            agentToolMaxResultChars,
            helpBlogIds,
            helpBlogDocumentIds,
            webViewResourceRules,
            defaultWorkingEngine,
            defaultWorkingModel,
            defaultFastEngine,
            defaultFastModel,
            defaultDuelAEngine,
            defaultDuelAModel,
            defaultDuelBEngine,
            defaultDuelBModel,
            enablePromptSensitiveCheck,
            enableAgentSensitiveCheck,
            wechatGroupQrcodeUrl,
            poemApiUrl,
            xiangqiEngineWeightsUrl,
            weiqiEngineWeightsUrl,
            gomokuEngineWeightsUrl,
            chessEngineWeightsUrl,
            ocrModelPackUrl,
            localChatGemma3ModelUrl,
            localChatQwen3ModelUrl,
            localTranslationModelUrl,
            canSetAiToken,
            aigcSubjectUscc,
            survive30sWinPoints,
            adWatchRewardPoints,
            adWatchSsvEnabled,
            blessingWallTabTexts,
            voiceInput,
            appUpdate,
            litertOcrModel,
            litertCutoutModel,
            localTranslationModelV3Url,
            fossDonateChannels,
            boardGameWinRewardPoints,
            gamePointsConfig,
            localAsrModelUrl,
            localAsrLegacyModelUrl,
            homeFeedAds,
            poemDbUrl,
            poemDbSha256,
            r2Download,
            mysteryBox,
            aiImageNotice,
            inviteRewardPoints
        )
    }
}

/**
 * 奇匣盲盒远程配置（控制总开关、入口展示与每日可领奖上限展示）。
 * 实际发奖额度与风控以后端 runtimeconfig 为准。
 */
@Parcelize
@Serializable
data class MysteryBoxRemoteConfig(
    val enabled: Boolean? = null,
    val dailyLimit: Int? = null,
    val maxPoints: Int? = null,
    val entryVisibleInEarnCenter: Boolean? = null,
) : Parcelable

/**
 * 游戏辅助/续命积分消耗配置（远程可热调，留给后续更多游戏扩展）。
 */
@Parcelize
@Serializable
data class GamePointsConfig(
    /** 解压弹球每关最多原地续命次数（默认 2）。 */
    val pinballMaxRevives: Int? = null,
    /** 解压弹球原地续命单次消耗积分（默认 15；<= 0 关闭扣分）。 */
    val pinballRevivePoints: Int? = null,
    /** 贪吃蛇单局最多原地复活次数（默认 2）。 */
    val snakeMaxRevives: Int? = null,
    /** 贪吃蛇原地复活单次消耗积分（默认 15；<= 0 关闭扣分）。 */
    val snakeRevivePoints: Int? = null,
    /** 坚持30秒单局最多原地复活次数（默认 1）。 */
    val survive30sMaxRevives: Int? = null,
    /** 坚持30秒原地复活单次消耗积分（默认 20；<= 0 关闭扣分）。 */
    val survive30sRevivePoints: Int? = null,
    /** 坚持30秒展示复活入口的最短坚持秒数（默认 10）。 */
    val survive30sReviveMinSeconds: Int? = null,
    /** 每局达标奖励，默认 1 分，非正数关闭。 */
    val snakeClassicRewardPoints: Int? = null,
    val snakeArenaRewardPoints: Int? = null,
    val snakeArenaTargetLength: Int? = null,
) : Parcelable

/**
 * AI 聊天快速开始条目:文案 + 模块标识。
 *
 * 与旧版纯文案(chatQuickStartPrompts)相比多了 [module]:Screen 的 simpleName
 * (见 core:ui 的 ScreenUtils.simpleName(),如 "QR_Code"、"Bookkeeping"),
 * 客户端按它取对应模块同款图标;null = 通用文案,用默认图标。
 */
@Parcelize
@Serializable
data class ChatQuickStartItem(
    val text: String,
    val module: String? = null
) : Parcelable

@Parcelize
@Serializable
data class VoiceInputConfig(
    /**
     * 语音输入引擎后台开关(客户端支持版本读它):"self" = 自建 FunASR(需已登录),"baidu" = 百度实时识别。
     * 国内未下发或旧的 "iflytek" 值在新客户端统一解析为百度;老版本客户端仍只读它们自己的 provider 逻辑。
     */
    val engine: String? = null,
) : Parcelable

@Parcelize
@Serializable
data class AppUpdateConfig(
    /**
     * 普通催更弹窗开关（`forceUpdate = true` 时无需开启本字段，强制模式自身即启用弹窗）。
     *
     * `true` = 启动后发现有新版本就弹窗提醒；未下发 / `false` = 只保留"我的"页角标与副标题，
     * 不打断用户。默认关闭，需要催更时后台改这一行即可（最迟 5 分钟生效）。
     */
    val dialogEnabled: Boolean? = null,

    /**
     * 仅当本机 versionCode **小于**该值时才弹窗；未下发 = 不限制。
     *
     * 典型用法：整行配置对所有版本下发 `dialogEnabled = true`，
     * 再用本字段把弹窗收窄到"特别老、必须升级"的版本段，避免打扰新版本用户。
     * 强制模式下若未配 `minSupportedVersionCode`，本字段作为兜底阈值。
     */
    val dialogForVersionBelow: Int? = null,

    /**
     * 同一个新版本 tag 的弹窗冷却小时数；未下发 = [DEFAULT_DIALOG_COOLDOWN_HOURS]。
     *
     * 用户点"稍后"后按 tag 记录时间；冷却期内不重复弹，出了更新的 tag 会重新弹。
     */
    val dialogCooldownHours: Int? = null,

    /**
     * 更新目标地址覆盖（可选，优先级高于 release 自带页面地址）。
     * 支持 https 下载页/直链、market:// 商店链接，以及 onebox://、app://、站内 App Link 深链（应用内跳转）。
     * 未下发或为空时按渠道取默认地址：海外走 GitHub release 页，国内走 GitCode releases 页。
     * 注意：强制模式不支持站内深链（避免跳转后弹窗仍遮挡或绕过强制），强制下误配深链会忽略并回退外部默认地址。
     */
    val updateUrl: String? = null,

    /**
     * 是否强制升级（可选，默认 false = 可「稍后」/返回键/点外部关闭的普通催更弹窗）。
     *
     * `true` 时：自身即开启弹窗（不依赖 [dialogEnabled]）；无「稍后」按钮，返回键与点外部不可关闭，
     * 另提供「退出应用」出口；点「立即更新」只打开外部链接、不关闭弹窗（打开失败会在弹窗内显示错误提示）。
     * 触发范围：
     * - 配了 `minSupportedVersionCode`（或兜底 [dialogForVersionBelow]）：本机 versionCode < 阈值即弹，不依赖开源仓库检查；
     * - 两者都没配：仍要求开源仓库确有新版本（isNewer）才弹，避免误伤已是最新版的用户。
     * 运营注意：阈值与 updateUrl 必须同步维护（升级目标链接须能提供 ≥ 阈值的包），发版后及时抬阈值或关开关。
     */
    val forceUpdate: Boolean? = null,

    /**
     * 强制升级目标最低 versionCode（可选，仅 forceUpdate = true 时优先读取）：
     * 本机 versionCode 低于该值即强制弹窗；已 >= 该值的用户不弹。未下发时回退读 [dialogForVersionBelow]。
     */
    val minSupportedVersionCode: Int? = null,
) : Parcelable {
    companion object {
        const val DEFAULT_DIALOG_COOLDOWN_HOURS = 24
    }
}

@Parcelize
@Serializable
data class LiteRtOcrModelConfig(
    /** 模型包唯一标识（用于本地目录隔离与版本切换，更换后自动下载新包并清理旧目录） */
    val packId: String? = null,
    /** 模型压缩包下载地址 */
    val url: String? = null,
    /** 压缩包 SHA-256 校验值（64 位小写 hex）；未下发或为空时跳过校验 */
    val sha256: String? = null,
) : Parcelable

@Parcelize
@Serializable
data class LiteRtCutoutModelConfig(
    /** 模型版本标识（用于本地文件名隔离，如 "u2net_fp16_v1"；更换后自动下载新模型并清理旧文件） */
    val version: String? = null,
    /** `.tflite` 模型下载地址 */
    val url: String? = null,
    /** 模型文件 SHA-256 校验值（64 位小写 hex）；未下发或为空时跳过校验 */
    val sha256: String? = null,
    /** 最小有效文件字节数，防止下载到损坏文件或错误页 */
    val minBytes: Long? = null,
) : Parcelable

/**
 * 外部浏览器打赏渠道配置（用于 FOSS 等无内置支付渠道的远程下发列表）。
 */
/**
 * R2 签名下载客户端开关。只有 `enabled == true` 时，匹配 hosts/prefixes 的下载才先向 Go 网关换取短期 URL。
 * 下载器内部以去掉 `exp`/`sig` 后的规范 URL 标识同一文件，短期 URL 不写入本地完成标记。
 */
@Parcelize
@Serializable
data class R2DownloadConfig(
    val enabled: Boolean? = null,
    /** 默认 ["images.oneboxable.com"] */
    val hosts: List<String>? = null,
    /** 默认 ["models/"]，与 Worker 的 PROTECTED_PREFIXES 保持一致 */
    val prefixes: List<String>? = null,
) : Parcelable

@Parcelize
@Serializable
data class ExternalDonateChannel(
    /** 渠道名称，如 "Ko-fi"、"GitHub Sponsors"、"爱发电" */
    val title: String,
    /** 外部浏览器打开的打赏链接 */
    val url: String,
    /** 可选副标题/说明，留空不展示 */
    val subtitle: String? = null,
) : Parcelable

fun defaultFossDonateChannels(): List<ExternalDonateChannel> = listOf(
    ExternalDonateChannel(
        title = "Ko-fi",
        url = "https://ko-fi.com/wangzhishou",
    ),
)

@Parcelize
@Serializable
data class DataConfig(
    val id: Int = 0,
    val version: Int = 0,
    val versionCode: Int = BuildConfig.VersionCode.toInt(),
    val config: RemoteConfig = RemoteConfig()
) : Parcelable

@Serializable
@Parcelize
data class RemoteConfigListResponse(
    val data: List<DataConfig> = emptyList(),
    val meta: Meta = Meta()
) : Parcelable

fun defaultChatQuickStartPrompts(): List<String> = listOf(
    AppContext.getString(R.string.ai_chat_quick_start_1),
    AppContext.getString(R.string.ai_chat_quick_start_2),
    AppContext.getString(R.string.ai_chat_quick_start_3),
    AppContext.getString(R.string.ai_chat_quick_start_4),
    AppContext.getString(R.string.ai_chat_quick_start_5),
    AppContext.getString(R.string.ai_chat_quick_start_6),
    AppContext.getString(R.string.ai_chat_quick_start_7),
    AppContext.getString(R.string.ai_chat_quick_start_8),
    AppContext.getString(R.string.ai_chat_quick_start_9),
    AppContext.getString(R.string.ai_chat_quick_start_10),
    AppContext.getString(R.string.ai_chat_quick_start_11),
    AppContext.getString(R.string.ai_chat_quick_start_12),
    AppContext.getString(R.string.ai_chat_quick_start_13),
    AppContext.getString(R.string.ai_chat_quick_start_14),
    AppContext.getString(R.string.ai_chat_quick_start_15),
    AppContext.getString(R.string.ai_chat_quick_start_16),
    AppContext.getString(R.string.ai_chat_quick_start_17),
    AppContext.getString(R.string.ai_chat_quick_start_18),
    AppContext.getString(R.string.ai_chat_quick_start_19),
    AppContext.getString(R.string.ai_chat_quick_start_20),
)

/**
 * [RemoteConfig.chatQuickStartItems] 的本地兜底:与 [defaultChatQuickStartPrompts] 同源的 20 条,
 * 逐条标注模块标识(module 取值 = Screen 的 simpleName,见 core:ui 的 ScreenUtils.simpleName();
 * 能确定归属模块的给对应值,通用文案给 null 用默认图标)。
 */
fun defaultChatQuickStartItems(): List<ChatQuickStartItem> = listOf(
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_1), module = "Bookkeeping"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_2), module = "MarkTodoRouter"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_3), module = "Schedule"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_4), module = "HabitTracker"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_5), module = "DecisionWheelScreen"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_6), module = "HouseholdItems"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_7), module = "RecordCenter"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_8), module = "LifeTime"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_9), module = "Teleprompter"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_10), module = "Text_Card"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_11), module = "PaletteTools"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_12), module = "CreateHtml"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_13), module = "Checksum_Tools"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_14), module = "Base64_Tools"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_15), module = "AiDetect"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_16), module = "ChessRouter"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_17), module = "GomokuRouter"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_18), module = "ThemeSettings"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_19), module = "Search"),
    ChatQuickStartItem(AppContext.getString(R.string.ai_chat_quick_start_20), module = "WebBrowser"),
)


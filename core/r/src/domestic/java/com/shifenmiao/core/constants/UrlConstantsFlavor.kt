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

package com.shifenmiao.core.constants

import com.shifenmiao.core.BuildConfig

/**
 * 国内渠道（onebox / xiaomi / yyb / oppo / vivo / huawei）默认配置。
 *
 * 注意：该类在各 flavor sourceSet 中签名必须保持一致，
 * 否则 src/main 中的 UrlConstants 无法引用。
 */
internal object UrlConstantsFlavor {
    // 域名与 token 由 keystore.properties 注入 BuildConfig (见 build-logic convention 插件),
    // 不入库; 未配置时(如开源构建)为空串, 不会触达生产服务器
    val RELEASE_URL: String = BuildConfig.ApiBaseUrlDomestic
    val DEBUG_URL: String = BuildConfig.ApiDebugUrlDomestic
    const val USER_AGREEMENT_URL = "https://www.shifenmiao.com/privacy/agreement.html"
    const val PRIVACY_POLICY_URL = "https://www.shifenmiao.com/privacy/index.html"

    /** 隐私弹窗版本号：本次新增国内 OAID 与广告 SDK 明示，升至 2 让存量用户重新同意 */
    const val PRIVACY_POLICY_VERSION = 2

    val ACCESS_TOKEN: String = BuildConfig.GuestAccessToken

    /**
     * RemoteConfig.accessToken 的完整默认 token，google 渠道使用另一份（见 src/google）。
     */
    val REMOTE_CONFIG_ACCESS_TOKEN: String = BuildConfig.RemoteConfigAccessTokenDomestic

    const val OFFICIAL_WEBSITE = "https://www.wanbaohe.com"
    const val WECHAT_CUSTOMER_SERVICE = "https://work.weixin.qq.com/kfid/kfc3880f5e004ce5a8b"

    /** 联系邮箱: 国内渠道使用国内域名邮箱 */
    const val EMAIL = "admin@shifenmiao.com"

    val BAIDU_OCR_BASE_URL: String = RELEASE_URL

    /** 是否显示备案号/备案查询入口（仅国内渠道需要，海外渠道无此监管要求） */
    const val SHOW_BEI_AN_ENTRY = true

    const val BEI_AN_NUMBER = "京ICP备2023031661号-3A"
    const val BEI_AN_QUERY: String = "https://beian.miit.gov.cn/"
    const val BEI_AN_AI_QUERY: String = "https://beian.cac.gov.cn/#/index"
    const val BEI_AN_BAIDU_NUMBER = "网信算备110108645502801230035号"
    const val BEI_AN_ALI_NUMBER = "网信算备330110507206401240101号"
    const val BEI_AN_KIMI_NUMBER = "网信算备110108896786101240023号"
    const val BEI_AN_DOUBAO_NUMBER = "网信算备110108823483901230065号"
    const val BEI_AN_TENCENT_NUMBER = "网信算备440305295988701230071号"
    const val BEI_AN_ONEBOX_NUMBER = "网信算备110114085306301240013号"
    const val BEI_AN_DEEPSEEK_NUMBER = "网信算备330105747635301240017号"
}

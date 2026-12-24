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

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * 打开当前渠道对应的应用商店详情页进行评分(供个人页、悬浮助手长按菜单等手动入口复用)。
 *
 * 为什么不走 Play In-App Review 半屏层:该 API 有配额,配额耗尽后静默不弹且无回调,
 * 手动点击会表现为"无反应"。手动入口统一直接跳商店详情页,保证点击必有反馈。
 */
object AppStoreReviewLauncher {

    /**
     * @param context 用于发起 [Intent.ACTION_VIEW] 的上下文
     * @param flavor 当前构建渠道名(如 `foss`、`google`、`huawei` 等)
     * @return 首选 fallback URI(若全部打开失败可用于错误提示);成功打开时返回 null
     */
    fun openStore(context: Context, flavor: String): String? {
        val packageName = context.packageName
        val uris = if (flavor == "foss") {
            // foss 上架 F-Droid, 不上 Play 商店, 且与 Play 版签名不同:
            // 一旦落到 market:// 被 Play 接管, 用户点"更新"必然装不上
            // (INSTALL_FAILED_UPDATE_INCOMPATIBLE), 所以这条分支只给 F-Droid 页面
            listOf("https://f-droid.org/packages/$packageName")
        } else {
            buildList {
                when (flavor) {
                    "huawei" -> add("appmarket://details?id=$packageName")
                    "xiaomi" -> add("mimarket://details?id=$packageName")
                    "oppo" -> add("oppomarket://details?packagename=$packageName")
                    "vivo" -> add("vivomarket://details?id=$packageName")
                    "yyb" -> add("tmast://appdetails?pname=$packageName")
                }
                add("market://details?id=$packageName")
                add("https://play.google.com/store/apps/details?id=$packageName")
            }
        }
        for (uri in uris) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, uri.toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return null
            } catch (_: Exception) {
            }
        }
        return uris.firstOrNull().orEmpty()
    }
}

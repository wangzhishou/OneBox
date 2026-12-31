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

package com.wanbaohe.app.update

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.shifenmiao.common.handle.UrlNavigator
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.remote.AppUpdateConfig
import com.shifenmiao.network.update.OpenSourceRelease
import com.shifenmiao.network.update.OpenSourceReleaseChecker
import com.shifenmiao.network.update.OpenSourceReleaseEntryPoint
import com.shifenmiao.storage.RemoteConfigStorage
import dagger.hilt.android.EntryPointAccessors

/**
 * 开源版更新提醒的公共入口。
 *
 * 提醒有三个层次，从弱到强：
 * 1. "我的"tab 上的小红点（[rememberUpdateAvailable]）——默认就有，任何页面都能看见；
 * 2. "我的 → 关于 → 开源项目"那一行的彩色副标题——滚动到就看见；
 * 3. 启动弹窗（[AppUpdateConfig.dialogEnabled] 普通催更 / [AppUpdateConfig.forceUpdate] 强制升级）——远程配置开启，用来催特别老的版本。
 *
 * 检查本身由 [OpenSourceReleaseChecker] 完成（6 小时内存缓存、失败静默），
 * 这里只负责把版本号、远程配置和"稍后"记录拼成判定输入。
 */

/** 本机 versionName；取不到时返回空串（版本比较对空串安全，任何 tag 都会被视为更新）。 */
fun currentVersionName(context: Context): String = runCatching {
    @Suppress("DEPRECATION")
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
}.getOrDefault("")

/** 本机 longVersionCode；取不到时返回 0。 */
fun currentVersionCode(context: Context): Long = runCatching {
    @Suppress("DEPRECATION")
    context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
}.getOrDefault(0L)

/** 按渠道取开源仓库地址：海外（google / foss）走 GitHub，国内渠道走 GitCode（国内直连不上 GitHub）。 */
fun defaultRepoUrl(): String =
    if (FlavorType.fromName().isOverseas) UrlConstants.GITHUB_REPO else UrlConstants.GITCODE_REPO

/**
 * 更新页地址：
 * - 优先远程配置 appUpdate.updateUrl 覆盖（强制模式下忽略站内深链，避免跳转后被不可关弹窗遮挡）；
 * - 普通模式其次用 release 自带页面地址（国内为 GitCode releases 页），回退开源仓库；
 * - 强制模式回退外部商店/发布页：google 走 Play 商品页（避免引导侧载）、foss 走 F-Droid、国内走 GitCode releases 页。
 */
fun resolveUpdateUrl(context: Context, release: OpenSourceRelease?, config: AppUpdateConfig?): String {
    val force = config?.forceUpdate == true
    val override = config?.updateUrl?.takeIf { it.isNotBlank() }
        ?.takeUnless { force && isInAppDeepLink(it) }
    if (override != null) return override
    if (force) {
        return when (FlavorType.fromName()) {
            FlavorType.GOOGLE -> "https://play.google.com/store/apps/details?id=${context.packageName}"
            FlavorType.FOSS -> "https://f-droid.org/packages/${context.packageName}"
            else -> release?.url?.takeIf { it.isNotBlank() }
                ?: "${UrlConstants.GITCODE_REPO}/releases"
        }
    }
    return release?.url?.takeIf { it.isNotBlank() } ?: defaultRepoUrl()
}

/** 用系统浏览器或外部应用打开链接；失败返回 false 由调用方反馈。 */
fun openExternalUrl(context: Context, url: String): Boolean =
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess

/** 退出应用（结束当前任务栈全部 Activity），供强制升级弹窗提供退出通道。 */
fun exitApp(context: Context) {
    findActivity(context)?.finishAffinity()
}

private tailrec fun findActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> findActivity(context.baseContext)
    else -> null
}

/**
 * 打开更新目标链接：onebox://、app:// 与站内 App Link 走应用内深链导航；
 * http(s) 网页/下载直链与 market:// 等外部协议交给系统处理。深链无法解析时回退系统打开。
 */
fun openUpdateLink(context: Context, url: String, urlNavigator: UrlNavigator): Boolean {
    if (isInAppDeepLink(url)) {
        val handled = runCatching { urlNavigator.navigate(url) }.getOrDefault(false)
        if (handled) return true
    }
    return openExternalUrl(context, url)
}

private fun isInAppDeepLink(url: String): Boolean {
    val uri = runCatching { url.toUri() }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase().orEmpty()
    if (scheme == "onebox" || scheme == "app") return true
    if (scheme != "http" && scheme != "https") return false
    val host = uri.host.orEmpty()
    val isAppLinkHost = host.equals(UrlConstants.APP_LINK_HOST, ignoreCase = true) ||
        host.equals(UrlConstants.APP_LINK_HOST.removePrefix("www."), ignoreCase = true)
    val path = uri.path.orEmpty()
    val prefix = UrlConstants.APP_LINK_PATH_PREFIX
    return isAppLinkHost && (path == prefix || path.startsWith("$prefix/"))
}

/** 取单例检查器（Hilt EntryPoint，与设置页用的是同一个实例，共享 6 小时缓存）。 */
fun openSourceReleaseChecker(context: Context): OpenSourceReleaseChecker =
    EntryPointAccessors.fromApplication(
        context = context.applicationContext,
        entryPoint = OpenSourceReleaseEntryPoint::class.java,
    ).openSourceReleaseChecker()

/**
 * 弹窗判定（纯函数，便于推理）：
 * - 普通模式要求 [AppUpdateConfig.dialogEnabled] 为 true；强制模式（[AppUpdateConfig.forceUpdate] = true）自身即启用；
 * - 普通模式要求开源仓库确实有新版本（isNewer），且同一个 tag 在冷却期内点过「稍后」就不再打扰，出了更新的 tag 会重新弹；
 * - 配了阈值时都要求本机 versionCode 小于它（普通读 dialogForVersionBelow，强制优先读 minSupportedVersionCode、回退 dialogForVersionBelow）；
 * - 强制模式：配了阈值时本机 versionCode 小于阈值即弹，不依赖开源仓库检查（仓库无 release 或接口失败也弹）；
 *   未配任何阈值时仍要求确实有新版本，避免把最新版用户锁死在弹窗里；强制弹窗不参与「稍后」冷却。
 */
fun shouldShowUpdateDialog(
    isNewer: Boolean,
    tag: String,
    localVersionCode: Long,
    config: AppUpdateConfig?,
    dismissedTag: String,
    dismissedAtMs: Long,
    nowMs: Long,
): Boolean {
    if (config == null) return false
    val force = config.forceUpdate == true
    if (!force && config.dialogEnabled != true) return false

    val threshold = if (force) {
        config.minSupportedVersionCode ?: config.dialogForVersionBelow
    } else {
        config.dialogForVersionBelow
    }
    if (threshold != null && localVersionCode >= threshold) return false

    if (!force || threshold == null) {
        if (!isNewer || tag.isBlank()) return false
    }
    if (force) return true

    if (dismissedTag != tag) return true
    val cooldownHours = config.dialogCooldownHours ?: AppUpdateConfig.DEFAULT_DIALOG_COOLDOWN_HOURS
    if (cooldownHours <= 0) return true
    return nowMs - dismissedAtMs >= cooldownHours * 60L * 60L * 1000L
}

/** 是否有新版本可用（供底部导航角标 / 侧边栏角标订阅）。 */
@Composable
fun rememberUpdateAvailable(): Boolean {
    val context = LocalContext.current
    val checker = remember(context) { openSourceReleaseChecker(context) }
    val release by checker.latestRelease.collectAsState()
    return release?.isNewer == true
}

/** 当前生效的更新提醒配置；远程配置下发后自动刷新。 */
@Composable
fun rememberAppUpdateConfig(): AppUpdateConfig? {
    val configVersion = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        RemoteConfigStorage.rulesChanged.collect { configVersion.intValue++ }
    }
    return remember(configVersion.intValue) { RemoteConfigStorage.getRemoteConfig().appUpdate }
}

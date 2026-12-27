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

package com.wanbaohe.visual.automation.service

import android.app.Activity
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 宿主 Activity 生命周期与窗口焦点状态，供 UI 自动化给出精确诊断，
 * 避免系统权限弹窗/分享面板触发 `onPause()` 后直接空指针报错。
 */
enum class HostActivityLifecycle {
    RESUMED,
    PAUSED,
    STOPPED,
    NONE,
}

/**
 * 提供当前宿主 Activity 给 UI 自动化使用。
 *
 * 相比旧版在 `onPause()` 直接清空引用，这里使用弱引用 + 生命周期/焦点状态追踪：
 * - 前台可交互（[HostActivityLifecycle.RESUMED]）：正常执行截图与事件注入；
 * - 临时失去焦点/暂停（[HostActivityLifecycle.PAUSED]）：精准提示被系统弹窗或其它窗口遮挡；
 * - 已退后台（[HostActivityLifecycle.STOPPED]）：精准提示 App 处于后台。
 */
@Singleton
class CurrentActivityProvider @Inject constructor() {

    @Volatile
    private var activityRef: WeakReference<Activity>? = null

    @Volatile
    private var lifecycle: HostActivityLifecycle = HostActivityLifecycle.NONE

    @Volatile
    private var hasWindowFocus: Boolean = false

    fun onActivityCreated(activity: Activity) {
        activityRef = WeakReference(activity)
        if (lifecycle == HostActivityLifecycle.NONE) {
            lifecycle = HostActivityLifecycle.PAUSED
        }
    }

    fun onActivityResumed(activity: Activity) {
        activityRef = WeakReference(activity)
        lifecycle = HostActivityLifecycle.RESUMED
        hasWindowFocus = activity.hasWindowFocus()
    }

    fun onActivityPaused(activity: Activity) {
        if (activityRef?.get() === activity) {
            lifecycle = HostActivityLifecycle.PAUSED
        }
    }

    fun onActivityStopped(activity: Activity) {
        if (activityRef?.get() === activity) {
            lifecycle = HostActivityLifecycle.STOPPED
            hasWindowFocus = false
        }
    }

    fun onActivityDestroyed(activity: Activity) {
        if (activityRef?.get() === activity) {
            activityRef = null
            lifecycle = HostActivityLifecycle.NONE
            hasWindowFocus = false
        }
    }

    fun onWindowFocusChanged(activity: Activity, hasFocus: Boolean) {
        if (activityRef?.get() === activity) {
            hasWindowFocus = hasFocus
        }
    }

    /** 兼容旧调用点。 */
    fun setCurrentActivity(activity: Activity?) {
        if (activity == null) {
            lifecycle = HostActivityLifecycle.PAUSED
        } else {
            onActivityResumed(activity)
        }
    }

    fun getCurrentActivity(): Activity? =
        activityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }

    fun getLifecycleState(): HostActivityLifecycle =
        if (getCurrentActivity() == null) HostActivityLifecycle.NONE else lifecycle

    fun isWindowFocused(): Boolean = getCurrentActivity() != null && hasWindowFocus

    /**
     * 获取当前可用且位于前台的宿主 Activity；若处于暂停/后台，给出可供 Agent 理解的结构化说明。
     */
    fun requireActivity(allowPausedForRead: Boolean = false): Activity {
        val activity = getCurrentActivity()
            ?: error(
                "No host Activity available. Open OneBox in the foreground before running UI automation."
            )
        return when (lifecycle) {
            HostActivityLifecycle.RESUMED -> activity
            HostActivityLifecycle.PAUSED -> {
                if (allowPausedForRead) {
                    activity
                } else {
                    error(
                        "OneBox is temporarily occluded by a system dialog, picker, or external window " +
                            "(Activity paused). Wait or ask the user to dismiss it before acting."
                    )
                }
            }
            HostActivityLifecycle.STOPPED -> error(
                "OneBox is currently in the background. Bring the app to the foreground before running UI automation."
            )
            HostActivityLifecycle.NONE -> error(
                "Host Activity is not ready yet."
            )
        }
    }
}

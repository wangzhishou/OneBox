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

package com.shifenmiao.common.robot

import kotlinx.coroutines.flow.StateFlow

/**
 * 跨 App 系统级悬浮助手控制接口（依赖倒置）。
 *
 * 由 `feature:app` 提供基于 `FloatingRobotService` 的具体实现，
 * 供 `feature:ai-assistant` 等业务模块查询可用性、订阅运行态及切换开关。
 */
interface SystemFloatingRobotController {
    /** 当前渠道/构建是否支持系统级悬浮窗（Google Play 渠道按合规策略裁剪为 false） */
    val isSupported: Boolean

    /** 系统级悬浮窗当前是否正在运行 */
    val isRunning: StateFlow<Boolean>

    /** 是否已授予系统悬浮窗权限 */
    fun hasOverlayPermission(): Boolean

    /**
     * 开启或关闭系统级悬浮助手；未授权时记录待开启标记并引导前往系统设置页。
     * @return 是否已立即启动服务（进入系统设置等待授权时返回 false）
     */
    fun setEnabled(enabled: Boolean): Boolean

    /**
     * 页面 ON_RESUME 时检查：若用户刚从系统悬浮窗授权页返回且已授权，自动启动服务并清除待开启标记。
     * @return 是否触发了自动启动
     */
    fun resumePendingEnableIfGranted(): Boolean

    /** 跳转系统悬浮窗权限设置页 */
    fun requestOverlayPermission()
}

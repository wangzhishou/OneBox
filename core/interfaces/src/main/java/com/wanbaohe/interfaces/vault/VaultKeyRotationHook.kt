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
 *     http://www.apache.org/licenses/LICENSE-2.0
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

package com.wanbaohe.interfaces.vault

/**
 * 密码保险箱与全局授权码之间的密钥轮换与会话锁定钩子。
 *
 * 定义在 `core:interfaces` 以解除 `core:base` 与 `feature:password-vault` 之间的反向依赖：
 * - [onAuthCodeChanged] 在全局授权码修改事务内被调用，负责重包密码本 DEK（仅在复用全局授权码模式生效），
 *   失败时事务回滚，避免授权码被覆盖后历史加密数据永久无法解密。
 * - [onVaultSessionLocked] 在一键锁定或退后台超时自动锁定时被调用，用于立即清零内存中的 DEK。
 * - [onAppForegrounded] / [onAppBackgrounded] 用于同步感知退后台超时锁定策略（即使密码本已升级为独立主口令也能生效）。
 */
interface VaultKeyRotationHook {
    suspend fun onAuthCodeChanged(oldCode: String, newCode: String): Result<Unit>

    fun onVaultSessionLocked()

    fun isVaultUnlocked(): Boolean = false

    fun getAutoLockTimeoutMillis(): Long = DEFAULT_AUTO_LOCK_TIMEOUT_MILLIS

    companion object {
        const val DEFAULT_AUTO_LOCK_TIMEOUT_MILLIS = 60_000L
    }
}

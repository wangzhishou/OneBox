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

package com.wanbaohe.passwordvault.security

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.wanbaohe.core.ui.utils.ComposeActivity
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity

/**
 * 页面级防截屏与最近任务遮罩保护。
 *
 * 进入密码保险箱即通过 [ComposeActivity.acquirePageSecureMode] 启用 `FLAG_SECURE`，
 * 退出后按引用计数恢复用户的全局安全模式设置。
 */
@Composable
fun VaultScreenSecureEffect() {
    val activity = LocalComponentActivity.current
    DisposableEffect(activity) {
        val composeActivity = activity as? ComposeActivity
        composeActivity?.acquirePageSecureMode()
        onDispose {
            composeActivity?.releasePageSecureMode()
        }
    }
}

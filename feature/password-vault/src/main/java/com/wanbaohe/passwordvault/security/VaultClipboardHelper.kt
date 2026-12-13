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

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import com.wanbaohe.passwordvault.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 密码本剪贴板安全助手。
 *
 * 复制密码 / 2FA 验证码 / 私密字段时：
 * 1. 打上 `ClipDescription.EXTRA_IS_SENSITIVE = true`，隐藏 Android 13+ 系统左下角明文预览；
 * 2. 延迟 30 秒后校验剪贴板当前内容仍为该密文时自动清空，避免敏感信息长期滞留剪贴板。
 */
@Singleton
class VaultClipboardHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var clearJob: Job? = null

    fun copySensitive(
        value: String,
        label: String = "password_vault_secret",
        toastResId: Int = R.string.password_vault_copied_sensitive,
    ) {
        if (value.isEmpty()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        val clip = ClipData.newPlainText(label, value).apply {
            description.extras = PersistableBundle().apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                } else {
                    putBoolean(EXTRA_IS_SENSITIVE_COMPAT, true)
                }
            }
        }
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, toastResId, Toast.LENGTH_SHORT).show()

        clearJob?.cancel()
        clearJob = scope.launch {
            delay(AUTO_CLEAR_DELAY_MS)
            clearIfMatches(clipboard, value)
        }
    }

    fun copyPlain(
        value: String,
        label: String = "password_vault",
        toastResId: Int = R.string.password_vault_copied,
    ) {
        if (value.isEmpty()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, toastResId, Toast.LENGTH_SHORT).show()
    }

    private fun clearIfMatches(clipboard: ClipboardManager, expected: String) {
        runCatching {
            val current = clipboard.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.text
                ?.toString()
            if (current == expected) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    clipboard.clearPrimaryClip()
                } else {
                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        }
    }

    companion object {
        const val AUTO_CLEAR_DELAY_MS = 30_000L
        private const val EXTRA_IS_SENSITIVE_COMPAT = "android.content.extra.IS_SENSITIVE"
    }
}

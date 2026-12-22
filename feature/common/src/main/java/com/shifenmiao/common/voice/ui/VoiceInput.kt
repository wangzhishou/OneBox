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

package com.shifenmiao.common.voice.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.shifenmiao.common.voice.VoiceInputEngine
import com.shifenmiao.common.voice.resolveVoiceInputEngine
import com.shifenmiao.core.R
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.event.PermissionRequest
import com.shifenmiao.storage.RemoteConfigStorage
import com.wanbaohe.common.speech.SpeechAccess
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils
import java.util.Locale
import kotlinx.coroutines.launch

/** 各输入场景共用同一语音入口规则，并跟随远程配置实时更新。 */
@Composable
fun rememberVoiceInputEnabled(): Boolean {
    val context = LocalContext.current
    var remoteConfig by remember { mutableStateOf(RemoteConfigStorage.getRemoteConfig()) }
    LaunchedEffect(Unit) {
        RemoteConfigStorage.rulesChanged.collect {
            remoteConfig = RemoteConfigStorage.getRemoteConfig()
        }
    }
    val systemVoiceAvailable = remember { isSystemSpeechRecognitionAvailable(context) }
    return when (resolveVoiceInputEngine(remoteConfig.voiceInput)) {
        VoiceInputEngine.SELF,
        VoiceInputEngine.BAIDU -> true
        VoiceInputEngine.SYSTEM -> FlavorType.fromName().isOverseas && systemVoiceAvailable
    }
}

/**
 * 语音输入:输入框为空时发送按钮切换为麦克风,点击后按远程配置分流:
 * - 国内使用百度时:先在入口走登录/核验/积分门控(未登录只弹登录窗,不与录音面板叠加),
 *   通过后申请录音权限并回调 [onShowVoiceSheet] 自动打开识别面板;自建 FunASR 直接申请权限打开面板;
 * - 其余(海外系统识别):唤起系统语音识别界面(Google 渠道即 Google 语音输入),结果经 [onResult] 回填。
 *   系统识别由系统服务持有录音权限,应用无需申请 RECORD_AUDIO(google 渠道 manifest 也未声明该权限)。
 */
@Composable
fun rememberVoiceInputLauncher(
    onResult: (String) -> Unit,
    onShowVoiceSheet: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val recognitionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let(onResult)
        }
    }

    return remember(context, scope, recognitionLauncher, onResult, onShowVoiceSheet) {
        {
            val engine = resolveVoiceInputEngine(RemoteConfigStorage.getRemoteConfig().voiceInput)
            if (engine != VoiceInputEngine.SYSTEM) {
                val requestPermissionAndOpen = {
                    ContextUtils.requestPermissionAndExecute(
                        permissions = arrayOf(Manifest.permission.RECORD_AUDIO),
                        permissionRequest = PermissionRequest.MICROPHONE,
                        onGranted = onShowVoiceSheet
                    )
                }
                if (engine == VoiceInputEngine.BAIDU) {
                    scope.launch {
                        if (SpeechAccess.authorize(1, source = SpeechAccess.SOURCE_VOICE_ASR)) {
                            requestPermissionAndOpen()
                        }
                    }
                } else {
                    requestPermissionAndOpen()
                }
            } else {
                launchSpeechRecognition(context) { intent ->
                    recognitionLauncher.launch(intent)
                }
            }
        }
    }
}

/** 系统语音识别是否可用(无 GMS / 去服务化的设备上不可用) */
fun isSystemSpeechRecognitionAvailable(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        SpeechRecognizer.isRecognitionAvailable(context)
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.queryIntentActivities(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH),
            0
        ).isNotEmpty()
    }

private fun launchSpeechRecognition(
    context: Context,
    launch: (Intent) -> Unit
) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        putExtra(
            RecognizerIntent.EXTRA_PROMPT,
            context.getString(R.string.ai_input_voice_prompt)
        )
    }
    if (!isSystemSpeechRecognitionAvailable(context)) {
        AppToastHost.showToast(R.string.ai_input_voice_unavailable)
        return
    }
    try {
        launch(intent)
    } catch (e: ActivityNotFoundException) {
        AppToastHost.showToast(R.string.ai_input_voice_unavailable)
    }
}

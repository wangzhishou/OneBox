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

package com.wanbaohe.blessingwall.service

import android.content.Context
import com.shifenmiao.base.audio.NetworkAudioPlayer
import com.shifenmiao.tts.service.TTSService
import com.t8rin.logger.makeLog
import com.wanbaohe.blessingwall.audio.BlessingAcousticEngine
import com.wanbaohe.blessingwall.model.BlessingType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 祈福音效服务（全代码化物理器物声学 + 可选主动朗读心愿）。
 *
 * - 全部 12 主题敲击、长按蓄力、周期里程碑、落印均由 [BlessingAcousticEngine] 实时物理合成，
 *   0 音频文件、低延迟、支持高频连击与立体声声像；
 * - 原 TTS 朗读不再于点击时自动触发，仅保留为主动“朗读心愿”菜单项；
 * - 关闭音效、切换主题或退后台时立即静音并挂起音频线程。
 */
@Singleton
class BlessingSoundService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ttsService: TTSService,
    private val networkAudioPlayer: NetworkAudioPlayer,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val acousticEngine = BlessingAcousticEngine()

    private val _soundEnabled = MutableStateFlow(prefs.getBoolean(KEY_SOUND_ENABLED, true))
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    private val _ambientEnabled = MutableStateFlow(prefs.getBoolean(KEY_AMBIENT_ENABLED, false))
    val ambientEnabled: StateFlow<Boolean> = _ambientEnabled.asStateFlow()

    private val blessingSpeechActive = AtomicBoolean(false)
    private val blessingSpeechGeneration = AtomicInteger(0)

    init {
        acousticEngine.enabled = _soundEnabled.value
        acousticEngine.ambientEnabled = _ambientEnabled.value
    }

    fun setSoundEnabled(enabled: Boolean) {
        _soundEnabled.value = enabled
        acousticEngine.enabled = enabled
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
        if (!enabled) {
            stopSpeech()
        }
    }

    fun setAmbientEnabled(enabled: Boolean) {
        _ambientEnabled.value = enabled
        acousticEngine.ambientEnabled = enabled
        prefs.edit().putBoolean(KEY_AMBIENT_ENABLED, enabled).apply()
    }

    fun setActiveTheme(type: BlessingType) {
        acousticEngine.setThemeContext(type)
    }

    fun getLastSelectedTypeKey(): String? {
        return prefs.getString(KEY_LAST_TYPE, null)?.takeIf { it.isNotBlank() }
    }

    fun saveLastSelectedTypeKey(typeKey: String) {
        prefs.edit().putString(KEY_LAST_TYPE, typeKey).apply()
    }

    fun pauseAudio() {
        stopSpeech()
        acousticEngine.pause()
    }

    fun resumeAudio() {
        acousticEngine.resume()
    }

    fun stopBlessingAudio() {
        stopSpeech()
        acousticEngine.pause()
    }

    fun playTap(type: BlessingType, pan: Float = 0f, stepCount: Int = 0) {
        if (!_soundEnabled.value) return
        acousticEngine.resume()
        acousticEngine.playTap(type = type, pan = pan, stepCount = stepCount)
    }

    fun playChannelRelease(type: BlessingType, pan: Float = 0f) {
        if (!_soundEnabled.value) return
        acousticEngine.resume()
        acousticEngine.playChannelRelease(type = type, pan = pan)
    }

    fun playMilestone(type: BlessingType, grand: Boolean) {
        if (!_soundEnabled.value) return
        acousticEngine.resume()
        acousticEngine.playMilestone(type = type, grand = grand)
    }

    fun playWishSeal() {
        if (!_soundEnabled.value) return
        acousticEngine.resume()
        acousticEngine.playWishSeal()
    }

    fun playSwitchSanctuary() {
        if (!_soundEnabled.value) return
        acousticEngine.resume()
        acousticEngine.playSwitchSanctuary()
    }

    /** 仅在用户主动点击「朗读心愿」菜单项时调用。 */
    suspend fun speakWish(type: BlessingType, text: String) {
        if (!_soundEnabled.value || text.isBlank()) return
        if (!blessingSpeechActive.compareAndSet(false, true)) return
        val generation = blessingSpeechGeneration.incrementAndGet()
        runCatching {
            val tag = "blessing-${type.key}"
            val cached = ttsService.getAudioByTextAndTag(text, tag)
            val file = cached?.let { File(it.filePath) }
                ?: ttsService.synthesize(text = text, tag = tag).getOrNull()
            if (blessingSpeechGeneration.get() != generation || !_soundEnabled.value) {
                finishBlessingSpeech(generation)
                return@runCatching
            }
            if (file == null || !file.exists() || file.length() <= 0L) {
                finishBlessingSpeech(generation)
                return@runCatching
            }
            networkAudioPlayer.playLocalFile(file) { finishBlessingSpeech(generation) }
        }.onFailure {
            finishBlessingSpeech(generation)
            it.makeLog("BlessingSoundService")
        }
        delay(BLESSING_SPEECH_GUARD_MS)
        finishBlessingSpeech(generation)
    }

    private fun stopSpeech() {
        blessingSpeechGeneration.incrementAndGet()
        blessingSpeechActive.set(false)
        networkAudioPlayer.stopEffect()
    }

    private fun finishBlessingSpeech(generation: Int) {
        if (blessingSpeechGeneration.get() == generation) {
            blessingSpeechActive.set(false)
        }
    }

    private companion object {
        const val PREFS_NAME = "blessing_wall_settings"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_AMBIENT_ENABLED = "ambient_enabled"
        const val KEY_LAST_TYPE = "last_type_key"
        const val BLESSING_SPEECH_GUARD_MS = 15_000L
    }
}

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

package com.shifenmiao.tts.service

import com.shifenmiao.model.tts.TTSAudioEntry
import com.shifenmiao.model.tts.TTSConfig
import com.shifenmiao.model.tts.TTSProviderDescriptor
import com.shifenmiao.model.tts.TTSProviderType
import com.shifenmiao.model.tts.TTSSpeechRequest
import com.shifenmiao.tts.repository.TTSAudioRepository
import com.shifenmiao.tts.repository.TTSConfigRepository
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SpeechVoiceOption
import com.wanbaohe.tts.service.SystemTTSProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TTSServiceImpl @Inject constructor(
    private val configRepository: TTSConfigRepository,
    private val audioRepository: TTSAudioRepository,
    private val cacheManager: TTSCacheManager,
    private val providerRegistry: TTSProviderRegistry,
    private val storageRegistry: AppStorageRegistry,
) : TTSService {

    override suspend fun synthesize(
        text: String,
        voice: String?,
        speed: Double?,
        tag: String,
    ): Result<File> = synthesizeInternal(
        config = configRepository.getConfig(),
        text = text,
        voice = voice,
        speed = speed,
        tag = tag,
        forceRefresh = false,
    )

    override suspend fun synthesizeWithConfig(
        config: TTSConfig,
        text: String,
        voice: String?,
        speed: Double?,
        tag: String,
        forceRefresh: Boolean,
        beforeProxyRequest: suspend () -> Unit,
    ): Result<File> = synthesizeInternal(
        config = config,
        text = text,
        voice = voice,
        speed = speed,
        tag = tag,
        forceRefresh = forceRefresh,
        beforeProxyRequest = beforeProxyRequest,
    )

    override suspend fun regenerate(
        text: String,
        voice: String?,
        speed: Double?,
        tag: String,
    ): Result<File> = synthesizeInternal(
        config = configRepository.getConfig(),
        text = text,
        voice = voice,
        speed = speed,
        tag = tag,
        forceRefresh = true,
    )

    private suspend fun synthesizeInternal(
        config: TTSConfig,
        text: String,
        voice: String?,
        speed: Double?,
        tag: String,
        forceRefresh: Boolean,
        beforeProxyRequest: suspend () -> Unit = {},
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            storageRegistry.prepare(StorageDirectory.TTS_CACHE)
            val resolvedVoice = voice ?: config.defaultVoice
            val resolvedSpeed = speed ?: config.defaultSpeed
            val hash = computeHash(
                text = text,
                voice = resolvedVoice,
                speed = resolvedSpeed,
                config = config,
            )

            val provider = providerRegistry.get(config.providerType)
            val extension = provider.descriptor.outputExtension

            if (forceRefresh) {
                cacheManager.deleteCache(hash, extension)
                audioRepository.deleteAudio(hash)
            }

            if (!forceRefresh) {
                cacheManager.getCacheFile(hash, extension)?.takeIf { it.length() > 0L }?.let { cachedFile ->
                    audioRepository.getAudioByHash(hash)?.let { cached ->
                        // 试听产生的缓存被正式合成命中时归入正式业务, 否则这次作品在历史里找不到;
                        // 其它业务的记录不抢占(正式作品与缓存解耦需要独立作品表)
                        if (cached.tag == TTSService.PREVIEW_TAG && tag != TTSService.PREVIEW_TAG) {
                            audioRepository.saveAudio(cached.copy(tag = tag, createdAt = System.currentTimeMillis()))
                        }
                        return@withContext Result.success(cachedFile)
                    }
                }
            }

            val request = TTSSpeechRequest(
                model = config.model,
                input = text,
                voice = resolvedVoice,
                speed = resolvedSpeed,
            )
            if (provider.isProxyRoute(config)) beforeProxyRequest()
            val file = cacheManager.resolveCacheFile(hash, extension)
            provider.synthesizeToFile(config, request, file).getOrThrow()
            require(file.exists() && file.length() > 0L) { "TTS synthesis produced empty audio file" }

            val entry = TTSAudioEntry(
                id = hash,
                text = text,
                voice = resolvedVoice,
                speed = resolvedSpeed,
                filePath = file.absolutePath,
                createdAt = System.currentTimeMillis(),
                tag = tag,
                providerType = config.providerType,
            )
            audioRepository.saveAudio(entry)

            Result.success(file)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    override fun getProviderDescriptors(): List<TTSProviderDescriptor> =
        providerRegistry.getDescriptors()

    override fun createDefaultConfig(providerType: TTSProviderType): TTSConfig =
        providerRegistry.createDefaultConfig(providerType)

    override fun isProxyRoute(config: TTSConfig): Boolean =
        providerRegistry.get(config.providerType).isProxyRoute(config)

    override suspend fun checkProviderStatus(config: TTSConfig): SpeechEngineStatus =
        providerRegistry.get(config.providerType).checkStatus(config)

    override suspend fun listVoices(config: TTSConfig): List<SpeechVoiceOption> =
        providerRegistry.get(config.providerType).listVoices(config)

    override fun getAudiosByTag(tag: String): Flow<List<TTSAudioEntry>> {
        return audioRepository.getAudiosByTag(tag)
    }

    override suspend fun getAudioByTextAndTag(text: String, tag: String): TTSAudioEntry? {
        return audioRepository.getAudioByTextAndTag(text, tag)
    }

    override suspend fun deleteAudio(id: String): Boolean {
        storageRegistry.prepare(StorageDirectory.TTS_CACHE)
        cacheManager.deleteCache(id, extension = "mp3")
        cacheManager.deleteCache(id, extension = "wav")
        return audioRepository.deleteAudio(id)
    }

    override suspend fun deleteAudiosByTag(tag: String): Int {
        storageRegistry.prepare(StorageDirectory.TTS_CACHE)
        val audios = audioRepository.getAudiosByTagList(tag)
        audios.forEach {
            val ext = if (providerRegistry.contains(it.providerType)) {
                providerRegistry.get(it.providerType).descriptor.outputExtension
            } else {
                "mp3"
            }
            cacheManager.deleteCache(it.id, ext)
        }
        return audioRepository.deleteAudiosByTag(tag)
    }

    override fun getConfig(): TTSConfig = configRepository.getConfig()

    override suspend fun updateConfig(config: TTSConfig) {
        configRepository.updateConfig(config)
    }

    override fun observeConfig(): Flow<TTSConfig> = configRepository.config

    override suspend fun clearAllCache() {
        storageRegistry.prepare(StorageDirectory.TTS_CACHE)
        cacheManager.clearAllCache()
        audioRepository.deleteAllAudios()
    }

    override suspend fun getCacheSize(): Long {
        storageRegistry.prepare(StorageDirectory.TTS_CACHE)
        return cacheManager.getCacheSize()
    }

    private fun computeHash(
        text: String,
        voice: String,
        speed: Double,
        config: TTSConfig,
    ): String {
        val content = buildString {
            append(text)
            append('|')
            append(voice)
            append('|')
            append(speed)
            append('|')
            append(config.providerType.name)
            append('|')
            append(config.model)
            append('|')
            append(config.resolveBaseUrl().trim())
            // 系统默认音色按当前语言实时解析, 语言变了不能复用旧语言的音频
            if (config.providerType == TTSProviderType.SYSTEM && voice == SystemTTSProvider.DEFAULT_VOICE) {
                append('|')
                append(Locale.getDefault().toLanguageTag())
            }
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(content.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}

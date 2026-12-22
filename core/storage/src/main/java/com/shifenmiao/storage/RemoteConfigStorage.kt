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

package com.shifenmiao.storage

import com.shifenmiao.model.remote.RemoteConfig
import com.t8rin.imagetoolbox.core.utils.LocaleUtils
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object RemoteConfigStorage {

    // 按语言隔离：远程配置按 locale 拉取，内含本地化文案与 defaultEngines
    private val mmkv: MMKV get() = localizedMmkv(MMKVName.REMOTE_CONFIG)
    private var remoteConfigCache: RemoteConfig? = null
    private var cacheLocaleTag: String? = null

    // 升级 key：RemoteConfig 新增中间字段后，旧的 Parcelable 缓存格式不兼容，
    // 继续使用旧缓存会导致字段错位/列表中出现 null。改为新 key 后首次读取会回退到默认 RemoteConfig。
    // v2: 新增 aiImageProcessPoints（旧缓存解码会让该字段读到错位垃圾值）
    // v3: 新增 poemApiUrl 字段
    // v4: 新增 agentToolTimeoutSeconds 字段
    // v5: 新增 voiceInput 字段
    // v6: 新增 appUpdate 字段（更新提醒弹窗开关）
    // v7: 新增 chatQuickStartItems 字段（快捷指令文案+模块标识）
    // v8: 新增 OCR 与 Chat 本地模型下载地址字段
    // v9: 新增翻译端侧模型下载地址
    // v10: VoiceInputConfig 下线讯飞字段, Parcelable 布局变化
    // 约定：RemoteConfig 新增字段必须追加到类末尾；只有往中间插字段才需要换 key。
    private const val KEY_REMOTE_CONFIG = "one_remote_config_v10"

    /**
     * 远程配置写入事件。replay=1 让新订阅者立刻收到"最近一次"事件以兜底
     * (订阅早于 saveRemoteConfigToLocalStorage 发生的场景)。
     */
    private val _rulesChanged: MutableSharedFlow<Unit> = MutableSharedFlow(replay = 1)

    /** 远程配置变更通知。订阅方收到后应重新读取 [getRemoteConfig] 并刷新派生状态。 */
    val rulesChanged: SharedFlow<Unit> = _rulesChanged.asSharedFlow()

    fun saveRemoteConfigToLocalStorage(remoteConfig: RemoteConfig) {
        remoteConfigCache = remoteConfig
        cacheLocaleTag = LocaleUtils.getCurrentLocaleTag()
        mmkv.encode(KEY_REMOTE_CONFIG, remoteConfig)
        _rulesChanged.tryEmit(Unit)
    }

    private fun getRemoteConfigFromLocalStorage(): RemoteConfig {
        var remoteConfig = mmkv.decodeParcelable(KEY_REMOTE_CONFIG, RemoteConfig::class.java)
        if (remoteConfig == null) {
            remoteConfig = RemoteConfig()
        }
        remoteConfigCache = remoteConfig
        cacheLocaleTag = LocaleUtils.getCurrentLocaleTag()
        return remoteConfig
    }

    fun getRemoteConfig(): RemoteConfig {
        if (remoteConfigCache == null || cacheLocaleTag != LocaleUtils.getCurrentLocaleTag()) {
            remoteConfigCache = getRemoteConfigFromLocalStorage()
        }

        return remoteConfigCache ?: RemoteConfig()
    }

    fun clearRemoteConfig() {
        remoteConfigCache = null
        cacheLocaleTag = null
        mmkv.remove(KEY_REMOTE_CONFIG)
        _rulesChanged.tryEmit(Unit)
    }
}
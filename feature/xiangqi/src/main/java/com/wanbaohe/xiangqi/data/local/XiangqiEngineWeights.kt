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

package com.wanbaohe.xiangqi.data.local

import com.shifenmiao.model.remote.RemoteConfig
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.network.r2.R2DownloadUrlResolver
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class XiangqiEngineWeights @Inject constructor(
    registry: AppStorageRegistry,
    dispatchers: DispatchersHolder,
    r2DownloadUrlResolver: R2DownloadUrlResolver,
) : EngineWeights(
    registry, dispatchers, StorageDirectory.XIANGQI_WEIGHTS, FILE_NAME, EXPECTED_BYTES, SHA256,
    DEFAULT_DOWNLOAD_URL, RemoteConfig::xiangqiEngineWeightsUrl,
    r2DownloadUrlResolver,
) {
    companion object {
        /** 权重文件名内嵌 sha256 前 12 位,换权重时换文件名即可并存 */
        const val FILE_NAME = "xiangqi-83f16c17fe26.nnue"

        /**
         * 内置兜底地址(RemoteConfig 未下发时使用)。国内渠道同用此默认值;
         * 若国内实测速度不理想,不必发版 —— 在 CMS 下发 `xiangqiEngineWeightsUrl` 即可切到镜像。
         */
        const val DEFAULT_DOWNLOAD_URL = "https://images.oneboxable.com/models/$FILE_NAME"

        const val EXPECTED_BYTES = 11_261_915L
        const val SHA256 = "83f16c17fe266f8d0904cb7cd8997777ee6a618a82b5d7fd32d52f570c760a25"
    }
}

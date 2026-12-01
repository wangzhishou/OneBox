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

package com.wanbaohe.markuplayers.data.image

import android.graphics.Bitmap
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.logger.makeLog
import com.t8rin.opencv_tools.cutout.SubjectCutout
import com.wanbaohe.markuplayers.domain.model.NormalizedRect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 本地离线主体抠图抽象接口。
 */
interface SubjectCutoutEngine {
    val onnxModelState: StateFlow<OnnxCutoutModelState>

    suspend fun downloadOnnxModel(): Result<Unit>

    suspend fun removeBackground(
        source: Bitmap,
        roi: NormalizedRect? = null,
    ): Bitmap
}

/**
 * 端侧双引擎离线主体抠图：
 * 1. 优先使用按需下载的 LiteRT U²-Net FP16 神经网络模型（~84 MB，人像/发丝/物体通用精抠）；
 * 2. 若模型尚未下载、用户指定了自定义 ROI 或推理异常，自动无缝回退至 OpenCV 原生 GrabCut。
 */
@Singleton
class LocalSubjectCutoutEngine @Inject constructor(
    dispatchersHolder: DispatchersHolder,
    private val modelStore: OnnxCutoutModelStore,
    private val onnxRunner: OnnxSubjectCutoutRunner,
) : SubjectCutoutEngine, DispatchersHolder by dispatchersHolder {

    override val onnxModelState: StateFlow<OnnxCutoutModelState>
        get() = modelStore.state

    override suspend fun downloadOnnxModel(): Result<Unit> =
        modelStore.ensureDownloaded().map { Unit }

    override suspend fun removeBackground(
        source: Bitmap,
        roi: NormalizedRect?,
    ): Bitmap = withContext(defaultDispatcher) {
        currentCoroutineContext().ensureActive()
        if (roi == null && modelStore.isReady()) {
            try {
                return@withContext onnxRunner.removeBackground(source)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                error.makeLog("LocalSubjectCutoutEngine")
            }
        }
        val rect = roi?.let { floatArrayOf(it.left, it.top, it.right, it.bottom) }
        SubjectCutout.removeBackground(
            image = source,
            normalizedRect = rect,
        )
    }
}

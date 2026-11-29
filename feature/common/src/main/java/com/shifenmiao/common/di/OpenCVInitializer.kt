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

package com.shifenmiao.common.di

import android.app.Application
import android.content.Context
import com.t8rin.opencv_tools.utils.OpenCV
import dagger.hilt.android.qualifiers.ApplicationContext
import org.opencv.android.OpenCVLoader
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OpenCVInitializer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var initialized: Boolean = false

    init {
        ensureInitialized()
    }

    /**
     * 幂等确保 OpenCV 上下文与 native 库（OpenCVLoader.initLocal）均已加载成功。
     * 仅在 OpenCVLoader.initLocal() 返回 true 时才标记 initialized = true，
     * 防止 Release 下未加载 libopencv_java 时调用 Mat() 触发 UnsatisfiedLinkError。
     */
    fun ensureInitialized(): Boolean {
        if (initialized) return true
        return synchronized(this) {
            if (initialized) return@synchronized true
            val app = context.applicationContext as? Application ?: return@synchronized false
            runCatching {
                OpenCV.init(app)
                val loaded = OpenCVLoader.initLocal()
                if (loaded) {
                    initialized = true
                }
                loaded
            }.getOrDefault(false)
        }
    }
}

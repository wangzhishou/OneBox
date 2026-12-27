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

package android.print

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 静默驱动 [PrintDocumentAdapter] 直接输出 PDF 文件，不拉起系统打印预览页。
 *
 * 置于 `android.print` 包下仅为了合法访问 SDK 中包级可见的
 * [PrintDocumentAdapter.LayoutResultCallback] 与 [PrintDocumentAdapter.WriteResultCallback]
 * 构造器，不依赖反射或隐藏 API。
 */
object SilentPdfPrinter {

    /** 默认 A4 300 DPI 无外边距（文档自身的 `@page` 与页边距由页面 CSS 控制）。 */
    fun defaultA4Attributes(): PrintAttributes = PrintAttributes.Builder()
        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
        .setResolution(PrintAttributes.Resolution("onebox_pdf", "PDF", 300, 300))
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
        .build()

    /**
     * 在主线程执行 [adapter] 的 layout + write 周期并将矢量 PDF 写入 [outputFile]。
     */
    suspend fun printToFile(
        adapter: PrintDocumentAdapter,
        outputFile: File,
        attributes: PrintAttributes = defaultA4Attributes(),
    ): File = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine { cont ->
            val cancellation = CancellationSignal()
            val finished = AtomicBoolean(false)
            var pfd: ParcelFileDescriptor? = null

            fun closePfd() {
                runCatching { pfd?.close() }
                pfd = null
            }

            fun succeed() {
                if (!finished.compareAndSet(false, true)) return
                closePfd()
                runCatching { adapter.onFinish() }
                if (cont.isActive) cont.resume(outputFile)
            }

            fun fail(error: Throwable) {
                if (!finished.compareAndSet(false, true)) return
                closePfd()
                runCatching { adapter.onFinish() }
                runCatching { if (outputFile.exists() && outputFile.length() == 0L) outputFile.delete() }
                if (cont.isActive) cont.resumeWithException(error)
            }

            cont.invokeOnCancellation {
                if (finished.compareAndSet(false, true)) {
                    runCatching { cancellation.cancel() }
                    closePfd()
                    runCatching { adapter.onFinish() }
                }
            }

            try {
                outputFile.parentFile?.mkdirs()
                adapter.onStart()
                adapter.onLayout(
                    null,
                    attributes,
                    cancellation,
                    object : PrintDocumentAdapter.LayoutResultCallback() {
                        override fun onLayoutFinished(info: PrintDocumentInfo?, changed: Boolean) {
                            if (finished.get()) return
                            val descriptor = runCatching {
                                ParcelFileDescriptor.open(
                                    outputFile,
                                    ParcelFileDescriptor.MODE_CREATE or
                                        ParcelFileDescriptor.MODE_TRUNCATE or
                                        ParcelFileDescriptor.MODE_WRITE_ONLY,
                                )
                            }.getOrElse { error ->
                                fail(error)
                                return
                            }
                            pfd = descriptor
                            try {
                                adapter.onWrite(
                                    arrayOf(PageRange.ALL_PAGES),
                                    descriptor,
                                    cancellation,
                                    object : PrintDocumentAdapter.WriteResultCallback() {
                                        override fun onWriteFinished(pages: Array<out PageRange>?) {
                                            closePfd()
                                            if (outputFile.length() <= 0L) {
                                                fail(IOException("Generated PDF file is empty"))
                                            } else {
                                                succeed()
                                            }
                                        }

                                        override fun onWriteFailed(error: CharSequence?) {
                                            fail(IOException(error?.toString().orEmpty().ifBlank { "PDF write failed" }))
                                        }

                                        override fun onWriteCancelled() {
                                            fail(IOException("PDF write cancelled"))
                                        }
                                    },
                                )
                            } catch (t: Throwable) {
                                fail(t)
                            }
                        }

                        override fun onLayoutFailed(error: CharSequence?) {
                            fail(IOException(error?.toString().orEmpty().ifBlank { "PDF layout failed" }))
                        }

                        override fun onLayoutCancelled() {
                            fail(IOException("PDF layout cancelled"))
                        }
                    },
                    Bundle(),
                )
            } catch (t: Throwable) {
                fail(t)
            }
        }
    }
}

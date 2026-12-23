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

package com.shifenmiao.webview.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.WebView
import android.widget.Toast
import com.shifenmiao.common.file.TempBitmapFileUtils
import com.shifenmiao.webview.R
import com.t8rin.logger.makeLog
import kotlin.math.sqrt

/**
 * WebView 导出工具类
 */
object WebViewExportUtils {

    private const val MAX_CAPTURE_BITMAP_PIXELS = 24_000_000

    /**
     * 导出 WebView 内容为 PDF（指定URI和文件名）
     */
    fun exportToPdf(
        webView: WebView,
        context: Context,
        fileName: String? = null,
        onComplete: (Boolean, Uri?) -> Unit = { _, _ ->}
    ) {
        try {
            val jobName = fileName ?: "WebPage_${System.currentTimeMillis()}"
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val printAdapter = webView.createPrintDocumentAdapter(jobName)

            printManager.print(
                jobName,
                printAdapter,
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(PrintAttributes.Resolution("pdf", "pdf", 600, 600))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
            Toast.makeText(context, context.getString(R.string.webview_pdf_export_preparing), Toast.LENGTH_SHORT).show()
            onComplete(true, null)
        } catch (e: Exception) {
            e.makeLog("WebViewExportUtils")
            Toast.makeText(context, context.getString(R.string.webview_pdf_export_failed), Toast.LENGTH_SHORT).show()
            onComplete(false, null)
        }
    }

    /**
     * 捕获 WebView 为位图。
     *
     * 使用 [WebView.capturePicture] 获取完整页面内容，避免 [WebView.draw] 在部分机型上
     * 只渲染可视区域的问题。
     *
     * 必须在主线程调用。当 WebView 尚未完成渲染（progress<100 / 宽高未测量）时，
     * 抛 [IllegalStateException]，由上层决定重试或提示用户。
     */
    @Suppress("DEPRECATION")
    fun captureWebViewToBitmap(webView: WebView): Bitmap {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "captureWebViewToBitmap must be called on the main thread"
        }

        val viewWidth = webView.width
        val viewHeight = webView.height
        if (viewWidth <= 0 || viewHeight <= 0) {
            throw IllegalStateException(webView.context.getString(R.string.webview_capture_not_ready))
        }
        if (webView.progress < 100) {
            throw IllegalStateException(webView.context.getString(R.string.webview_capture_not_ready))
        }

        val picture = webView.capturePicture()
        val picWidth = picture.width.coerceAtLeast(viewWidth)
        val picHeight = picture.height.coerceAtLeast(viewHeight)

        if (picWidth.toLong() * picHeight.toLong() > MAX_CAPTURE_BITMAP_PIXELS) {
            return captureVisibleWebViewToBitmap(webView)
        }

        return try {
            val bitmap = Bitmap.createBitmap(
                picWidth,
                picHeight,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bitmap)
            picture.draw(canvas)

            if (bitmap.isEntirelyTransparent()) {
                bitmap.recycle()
                captureVisibleWebViewToBitmap(webView)
            } else {
                bitmap
            }
        } catch (e: Exception) {
            e.makeLog("WebViewExportUtils")
            captureVisibleWebViewToBitmap(webView)
        }
    }

    /**
     * 使用已废弃但稳定的 [WebView.capturePicture] 截取长图。
     * 当 draw(canvas) 全透明或 OOM 时作为兜底方案。
     */
    @Suppress("DEPRECATION")
    fun captureWebViewPicture(webView: WebView): Bitmap {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "captureWebViewPicture must be called on the main thread"
        }
        val picture = webView.capturePicture()
        val width = picture.width.coerceAtLeast(webView.width)
        val height = picture.height.coerceAtLeast(webView.height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        picture.draw(canvas)
        return bitmap
    }

    /**
     * 截取 WebView 完整内容为 Bitmap。
     *
     * 先尝试 [WebView.capturePicture] 快速获取完整页面；在部分机型/WebView 版本中，
     * capturePicture 仍只返回可视区域（高宽等于 view 尺寸），此时会回退到“按完整滚动
     * 范围重新 measure/layout 后再 draw”的方式，确保截取长页面。
     *
     * 当总像素超过 [maxPixels] 时，会等比缩放而不是裁剪，避免 OOM。
     *
     * @param webView 目标 WebView
     * @param maxPixels 输出 Bitmap 最大像素数
     */
    @Suppress("DEPRECATION")
    fun captureWebViewFullPageBitmap(
        webView: WebView,
        maxPixels: Int = MAX_CAPTURE_BITMAP_PIXELS
    ): Bitmap {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "captureWebViewFullPageBitmap must be called on the main thread"
        }

        val viewWidth = webView.width.coerceAtLeast(1)
        val viewHeight = webView.height.coerceAtLeast(1)
        if (viewWidth <= 0 || viewHeight <= 0) {
            throw IllegalStateException(webView.context.getString(R.string.webview_capture_not_ready))
        }
        if (webView.progress < 100) {
            throw IllegalStateException(webView.context.getString(R.string.webview_capture_not_ready))
        }

        // 1. 先尝试 capturePicture（高效且通常已包含完整页面）
        try {
            val picture = webView.capturePicture()
            val picWidth = picture.width.coerceAtLeast(viewWidth)
            val picHeight = picture.height.coerceAtLeast(viewHeight)

            if (picWidth > viewWidth || picHeight > viewHeight) {
                val (finalWidth, finalHeight) = computeScaledSize(picWidth, picHeight, maxPixels)
                val bitmap = Bitmap.createBitmap(finalWidth, finalHeight, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                if (finalWidth != picWidth || finalHeight != picHeight) {
                    canvas.scale(
                        finalWidth.toFloat() / picWidth.toFloat(),
                        finalHeight.toFloat() / picHeight.toFloat()
                    )
                }
                picture.draw(canvas)

                if (!bitmap.isEntirelyTransparent()) {
                    return bitmap
                }
                bitmap.recycle()
            }
        } catch (e: Exception) {
            e.makeLog("WebViewExportUtils")
        }

        // 2. capturePicture 只拿到可视区域时，强制按完整内容高度重新 layout 再 draw
        return captureWebViewByFullLayout(webView, maxPixels)
    }

    /**
     * 按完整滚动范围强制 WebView 重新 measure/layout 后绘制到 Bitmap。
     *
     * 这是 capturePicture 失效机型上的兜底方案：把 WebView 当成一个高度等于完整内容
     * 高度的普通 View 进行绘制，因此 canvas 能覆盖整个页面，而不是当前可视窗口。
     */
    @Suppress("DEPRECATION")
    private fun captureWebViewByFullLayout(
        webView: WebView,
        maxPixels: Int
    ): Bitmap {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "captureWebViewByFullLayout must be called on the main thread"
        }

        val originalLayerType = webView.layerType
        val originalScrollX = webView.scrollX
        val originalScrollY = webView.scrollY

        val viewWidth = webView.width.coerceAtLeast(1)
        val viewHeight = webView.height.coerceAtLeast(1)
        // contentHeight 返回的是 CSS 像素高度，乘以当前缩放比例得到物理像素高度
        val contentWidth = viewWidth
        val contentHeight = (webView.contentHeight * webView.scale).toInt().coerceAtLeast(viewHeight)

        val (finalWidth, finalHeight) = computeScaledSize(contentWidth, contentHeight, maxPixels)

        return try {
            webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            webView.scrollTo(0, 0)

            val widthSpec = View.MeasureSpec.makeMeasureSpec(contentWidth, View.MeasureSpec.EXACTLY)
            val heightSpec = View.MeasureSpec.makeMeasureSpec(contentHeight, View.MeasureSpec.EXACTLY)
            webView.measure(widthSpec, heightSpec)
            webView.layout(0, 0, contentWidth, contentHeight)

            val bitmap = Bitmap.createBitmap(finalWidth, finalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            if (finalWidth != contentWidth || finalHeight != contentHeight) {
                canvas.scale(
                    finalWidth.toFloat() / contentWidth.toFloat(),
                    finalHeight.toFloat() / contentHeight.toFloat()
                )
            }
            webView.draw(canvas)

            if (bitmap.isEntirelyTransparent()) {
                bitmap.recycle()
                captureVisibleWebViewToBitmap(webView)
            } else {
                bitmap
            }
        } catch (e: Exception) {
            e.makeLog("WebViewExportUtils")
            captureVisibleWebViewToBitmap(webView)
        } finally {
            webView.setLayerType(originalLayerType, null)
            webView.scrollTo(originalScrollX, originalScrollY)
            webView.requestLayout()
        }
    }

    private fun computeScaledSize(width: Int, height: Int, maxPixels: Int): Pair<Int, Int> {
        if (width.toLong() * height.toLong() <= maxPixels) {
            return width to height
        }
        val scale = sqrt(maxPixels.toFloat() / (width * height).toFloat())
        return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
    }

    /**
     * 检查 Bitmap 是否所有像素都是完全透明。
     */
    private fun Bitmap.isEntirelyTransparent(): Boolean {
        if (width <= 0 || height <= 0) return true
        // 小图直接遍历；大图取 5 条扫描线采样，兼顾性能与准确性
        return if (width * height <= 25_000) {
            IntArray(width * height).also { pixels ->
                getPixels(pixels, 0, width, 0, 0, width, height)
            }.all { it ushr 24 == 0 }
        } else {
            val sampleRows = 5
            val rowStep = (height / sampleRows).coerceAtLeast(1)
            val buffer = IntArray(width)
            for (row in 0 until height step rowStep) {
                getPixels(buffer, 0, width, 0, row, width, 1)
                if (buffer.any { it ushr 24 != 0 }) return false
            }
            true
        }
    }

    /**
     * 捕获 WebView 当前可见区域为位图。
     *
     * 完整文档超过像素上限或 draw 全透明时的兜底方案，仅捕获当前视口，保证非 0。
     */
    fun captureVisibleWebViewToBitmap(webView: WebView): Bitmap {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "captureVisibleWebViewToBitmap must be called on the main thread"
        }

        val width = webView.width.coerceAtLeast(1)
        val height = webView.height.coerceAtLeast(1)

        val originalLayerType = webView.layerType
        val originalScrollX = webView.scrollX
        val originalScrollY = webView.scrollY

        return try {
            webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            webView.buildLayer()

            val bitmap = Bitmap.createBitmap(
                width,
                height,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bitmap)
            canvas.translate(-originalScrollX.toFloat(), -originalScrollY.toFloat())
            webView.draw(canvas)

            if (bitmap.isEntirelyTransparent()) {
                bitmap.recycle()
                return captureWebViewPicture(webView)
            }
            bitmap
        } catch (e: Exception) {
            e.makeLog("WebViewExportUtils")
            captureWebViewPicture(webView)
        } finally {
            webView.setLayerType(originalLayerType, null)
            webView.scrollTo(originalScrollX, originalScrollY)
        }
    }

    /**
     * 保存位图到临时文件并返回URI字符串
     */
    fun saveBitmapToTempFile(context: Context, bitmap: Bitmap): String {
        return TempBitmapFileUtils.saveBitmapToTempFile(
            context = context,
            bitmap = bitmap
        )
    }

}

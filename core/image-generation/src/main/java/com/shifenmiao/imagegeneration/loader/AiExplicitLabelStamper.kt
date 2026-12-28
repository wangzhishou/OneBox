package com.shifenmiao.imagegeneration.loader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import androidx.core.graphics.ColorUtils
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * 国内合规明示 AI 水印:在生成图片底部拼接一段「纸签式」落款条。
 * 视觉语言参考图片取色(StudyRenderer):纸面取图片底边平均色、羽化过渡、按对比度选墨色、
 * 等宽字体排生成时间与编号。烘进位图后任何外部 App、文件浏览或保存相册都自带标识。
 */
internal object AiExplicitLabelStamper {
    private const val TAG = "AiExplicitLabelStamper"
    private const val ARTBOARD_WIDTH = 1080f
    private const val FEATHER_HEIGHT = 48f
    private const val FOOTER_HEIGHT = 176f
    private const val FEATHER_ROWS = 32
    fun markerFile(file: File): File = File(file.parentFile, ".${file.name}.ailabel")

    fun ensureStamped(
        file: File,
        label: String,
        generatedAtMillis: Long,
    ): Boolean {
        val marker = markerFile(file)
        if (marker.isFile) return true
        val cleanLabel = label.trim()
        if (cleanLabel.isEmpty() || file.extension.equals("gif", ignoreCase = true)) return false

        return runCatching {
            stampInPlace(file, cleanLabel, generatedAtMillis)
            runCatching { marker.writeText("1") }
            true
        }.getOrElse { error ->
            Log.w(TAG, "Failed to stamp AI label on ${file.name}: ${error.message}")
            false
        }
    }

    private fun stampInPlace(file: File, label: String, generatedAtMillis: Long) {
        val raw = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: error("Unable to decode generated image")
        val oriented = applyExifOrientation(raw, readOrientation(file))
        if (oriented != raw) raw.recycle()

        val width = oriented.width
        val photoHeight = oriented.height
        val scale = width / ARTBOARD_WIDTH
        val featherHeight = (FEATHER_HEIGHT * scale).roundToInt().coerceAtLeast(16)
        val footerHeight = (FOOTER_HEIGHT * scale).roundToInt()
        val totalHeight = photoHeight + featherHeight + footerHeight

        val paperEdge = readPaperEdge(oriented)
        val paper = paperEdge.color
        val ink = if (ColorUtils.calculateContrast(Color.WHITE, paper) >=
            ColorUtils.calculateContrast(Color.BLACK, paper)
        ) Color.WHITE else Color.BLACK
        val muted = ColorUtils.blendARGB(ink, paper, 0.55f)
            .takeIf { ColorUtils.calculateContrast(it, paper) >= 4.0 } ?: ink

        val output = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            paint.color = paper
            canvas.drawRect(0f, 0f, width.toFloat(), totalHeight.toFloat(), paint)
            canvas.drawBitmap(oriented, 0f, 0f, paint)

            val feather = paperEdge.feather
            if (feather != null) {
                try {
                    canvas.drawBitmap(feather, null, Rect(0, photoHeight, width, photoHeight + featherHeight), paint)
                } finally {
                    feather.recycle()
                }
            }

            drawFooter(
                canvas = canvas,
                footerTop = (photoHeight + featherHeight).toFloat(),
                scale = scale,
                paper = paper,
                ink = ink,
                muted = muted,
                label = label,
                generatedAtMillis = generatedAtMillis,
                serialSource = file.nameWithoutExtension,
            )
            writeAtomically(file, output)
        } finally {
            output.recycle()
            oriented.recycle()
        }
    }

    private fun drawFooter(
        canvas: Canvas,
        footerTop: Float,
        scale: Float,
        paper: Int,
        ink: Int,
        muted: Int,
        label: String,
        generatedAtMillis: Long,
        serialSource: String,
    ) {
        val margin = 56f * scale
        val badge = RectF(
            margin,
            footerTop + 32f * scale,
            margin + 102f * scale,
            footerTop + 86f * scale,
        )
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val mono = Typeface.MONOSPACE
        val boldSans = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.style = Paint.Style.FILL
        paint.color = ink
        canvas.drawRoundRect(badge, 27f * scale, 27f * scale, paint)

        paint.color = paper
        paint.typeface = boldSans
        paint.textSize = 34f * scale
        val badgeCenterY = badge.centerY()
        canvas.drawText(
            "AI",
            badge.centerX() - paint.measureText("AI") / 2f,
            badgeCenterY - (paint.descent() + paint.ascent()) / 2f,
            paint,
        )

        paint.color = ink
        paint.textSize = 40f * scale
        val labelX = badge.right + 24f * scale
        val maxLabelWidth = (canvas.width - margin - labelX).coerceAtLeast(1f)
        val displayLabel = TextUtils.ellipsize(label, paint, maxLabelWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(
            displayLabel,
            labelX,
            badgeCenterY - (paint.descent() + paint.ascent()) / 2f,
            paint,
        )

        paint.color = muted
        paint.typeface = mono
        paint.textSize = 27f * scale
        val metaBaseline = footerTop + 134f * scale
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            .format(Date(generatedAtMillis))
        canvas.drawText(timestamp, margin, metaBaseline, paint)

        val serial = serialSource.filter(Char::isLetterOrDigit).uppercase().take(12)
            .chunked(4).joinToString("-")
        if (serial.isNotEmpty()) {
            val serialText = "NO. $serial"
            canvas.drawText(
                serialText,
                canvas.width - margin - paint.measureText(serialText),
                metaBaseline,
                paint,
            )
        }
    }

    private class PaperEdge(val color: Int, val feather: Bitmap?)

    private fun readPaperEdge(image: Bitmap): PaperEdge {
        val row = IntArray(image.width)
        for (y in image.height - 1 downTo 0) {
            image.getPixels(row, 0, image.width, 0, y, image.width, 1)
            var weight = 0L
            var red = 0L
            var green = 0L
            var blue = 0L
            for (pixel in row) {
                val alpha = Color.alpha(pixel).toLong()
                weight += alpha
                red += Color.red(pixel) * alpha
                green += Color.green(pixel) * alpha
                blue += Color.blue(pixel) * alpha
            }
            if (weight == 0L) continue
            fun channel(sum: Long) = ((sum + weight / 2) / weight).toInt()
            val paper = Color.rgb(channel(red), channel(green), channel(blue))
            val feather = if (y == image.height - 1 && row.any { it != paper }) {
                buildFeather(row, paper)
            } else null
            return PaperEdge(paper, feather)
        }
        return PaperEdge(Color.BLACK, null)
    }

    private fun buildFeather(row: IntArray, paper: Int): Bitmap {
        val width = row.size
        val red = IntArray(width + 1)
        val green = IntArray(width + 1)
        val blue = IntArray(width + 1)
        for (x in row.indices) {
            val pixel = ColorUtils.compositeColors(row[x], paper)
            red[x + 1] = red[x] + Color.red(pixel)
            green[x + 1] = green[x] + Color.green(pixel)
            blue[x + 1] = blue[x] + Color.blue(pixel)
        }
        val pixels = IntArray(width * FEATHER_ROWS)
        for (y in 0 until FEATHER_ROWS) {
            val t = y.toFloat() / (FEATHER_ROWS - 1)
            val radius = (width * t * (0.05f + t * 0.45f)).roundToInt()
            val fade = t * t * (3f - 2f * t)
            for (x in row.indices) {
                val start = maxOf(0, x - radius)
                val end = minOf(width, x + radius + 1)
                val count = end - start
                val local = Color.rgb(
                    (red[end] - red[start]) / count,
                    (green[end] - green[start]) / count,
                    (blue[end] - blue[start]) / count,
                )
                pixels[y * width + x] = ColorUtils.blendARGB(local, paper, fade)
            }
        }
        return Bitmap.createBitmap(pixels, width, FEATHER_ROWS, Bitmap.Config.ARGB_8888)
    }

    private fun readOrientation(file: File): Int = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.postRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun writeAtomically(target: File, bitmap: Bitmap) {
        val temporary = File(target.parentFile, "${target.name}.${UUID.randomUUID()}.part")
        val backup = File(target.parentFile, "${target.name}.${UUID.randomUUID()}.bak")
        val format = when (target.extension.lowercase(Locale.ROOT)) {
            "jpg", "jpeg" -> Bitmap.CompressFormat.JPEG
            "webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.PNG
        }
        val quality = if (format == Bitmap.CompressFormat.PNG) 100 else 96
        try {
            FileOutputStream(temporary).use { output ->
                check(bitmap.compress(format, quality, output)) { "Failed to encode stamped image" }
                output.fd.sync()
            }
            check(temporary.length() > 0L) { "Stamped image is empty" }
            if (target.exists()) check(target.renameTo(backup)) { "Failed to backup original image" }
            check(temporary.renameTo(target)) { "Failed to commit stamped image" }
            backup.delete()
        } catch (e: Exception) {
            if (!target.exists() && backup.exists()) backup.renameTo(target)
            throw e
        } finally {
            temporary.delete()
            backup.delete()
        }
    }
}

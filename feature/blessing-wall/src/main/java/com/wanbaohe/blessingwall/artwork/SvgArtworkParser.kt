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

package com.wanbaohe.blessingwall.artwork

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.RectF
import android.util.LruCache
import android.util.Xml
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import org.xmlpull.v1.XmlPullParser
import java.util.ArrayDeque

/**
 * 轻量级原生 SVG -> Compose Path 解析器（零第三方依赖）。
 *
 * 支持 `<svg viewBox>`、嵌套 `<g transform>`（matrix / translate / scale / rotate）、
 * `<path>`、`<ellipse>`、`<circle>`、`<rect>` 及 fill / fill-opacity / opacity。
 * 解析结果按 raw 资源缓存，绘制期在 `drawWithCache` 中一次性预变换为屏幕像素路径，每帧零分配。
 */
@Immutable
internal data class ParsedSvgShape(
    val path: Path,
    val fillColor: Color,
    val bounds: Rect,
)

@Immutable
internal data class ParsedSvgDocument(
    val viewBox: Rect,
    val shapes: List<ParsedSvgShape>,
)

@Immutable
internal data class CachedSvgShape(
    val path: Path,
    val fillColor: Color,
    val normCenterX: Float,
    val normCenterY: Float,
)

private val parsedSvgCache = LruCache<Int, ParsedSvgDocument>(8)

@Composable
internal fun rememberParsedSvgDocument(@RawRes rawResId: Int): ParsedSvgDocument? {
    val context = LocalContext.current.applicationContext
    val cached = remember(rawResId) { parsedSvgCache.get(rawResId) }
    val state = produceState(initialValue = cached, key1 = rawResId) {
        if (value == null) {
            val parsed = withContext(Dispatchers.Default) {
                runCatching { parseSvgRawResource(context, rawResId) }.getOrNull()
            }
            if (parsed != null) {
                parsedSvgCache.put(rawResId, parsed)
                value = parsed
            }
        }
    }
    return state.value
}

internal fun ParsedSvgDocument.buildCachedShapes(
    targetLeft: Float,
    targetTop: Float,
    targetWidth: Float,
    targetHeight: Float,
): List<CachedSvgShape> {
    if (viewBox.width <= 0f || viewBox.height <= 0f) return emptyList()
    val scale = minOf(targetWidth / viewBox.width, targetHeight / viewBox.height)
    val scaledW = viewBox.width * scale
    val scaledH = viewBox.height * scale
    val offsetX = targetLeft + (targetWidth - scaledW) * 0.5f - viewBox.left * scale
    val offsetY = targetTop + (targetHeight - scaledH) * 0.5f - viewBox.top * scale

    val matrix = Matrix().apply {
        postScale(scale, scale)
        postTranslate(offsetX, offsetY)
    }

    return shapes.map { shape ->
        val transformedAndroidPath = android.graphics.Path(shape.path.asAndroidPath()).apply {
            transform(matrix)
        }
        val normX = ((shape.bounds.center.x - viewBox.left) / viewBox.width).coerceIn(0f, 1f)
        val normY = ((shape.bounds.center.y - viewBox.top) / viewBox.height).coerceIn(0f, 1f)
        CachedSvgShape(
            path = transformedAndroidPath.asComposePath(),
            fillColor = shape.fillColor,
            normCenterX = normX,
            normCenterY = normY,
        )
    }
}

private data class GroupState(
    val matrix: Matrix,
    val fill: String?,
    val opacity: Float,
)

private fun parseSvgRawResource(context: Context, @RawRes rawResId: Int): ParsedSvgDocument {
    val shapes = mutableListOf<ParsedSvgShape>()
    var viewBox = Rect(0f, 0f, 1024f, 1024f)
    val stack = ArrayDeque<GroupState>().apply {
        push(GroupState(Matrix(), fill = null, opacity = 1f))
    }

    context.resources.openRawResource(rawResId).use { input ->
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, "UTF-8")

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    val parent = stack.peek() ?: GroupState(Matrix(), null, 1f)

                    if (tag == "svg") {
                        parseViewBox(parser.getAttributeValue(null, "viewBox"))?.let {
                            viewBox = it
                        }
                    }

                    val localMatrix = parseTransform(parser.getAttributeValue(null, "transform"))
                    val combinedMatrix = Matrix(parent.matrix).apply {
                        preConcat(localMatrix)
                    }
                    val attrFill = parser.getAttributeValue(null, "fill")
                    val effectiveFill = attrFill ?: parent.fill
                    val groupOpacity = (parser.getAttributeValue(null, "opacity")?.toFloatOrNull() ?: 1f)
                        .coerceIn(0f, 1f)
                    val combinedOpacity = parent.opacity * groupOpacity

                    if (tag == "g" || tag == "svg") {
                        stack.push(GroupState(combinedMatrix, effectiveFill, combinedOpacity))
                    } else if (tag == "path" || tag == "ellipse" || tag == "circle" || tag == "rect") {
                        val fillOpacity = (parser.getAttributeValue(null, "fill-opacity")?.toFloatOrNull() ?: 1f)
                            .coerceIn(0f, 1f)
                        val fillColor = resolveFillColor(effectiveFill, combinedOpacity * fillOpacity)
                        if (fillColor != null && fillColor.alpha > 0.005f) {
                            val androidPath = when (tag) {
                                "path" -> parsePathElement(parser.getAttributeValue(null, "d"))
                                "ellipse" -> parseEllipseElement(parser)
                                "circle" -> parseCircleElement(parser)
                                "rect" -> parseRectElement(parser)
                                else -> null
                            }
                            if (androidPath != null && !androidPath.isEmpty) {
                                androidPath.transform(combinedMatrix)
                                val rectF = RectF()
                                androidPath.computeBounds(rectF, true)
                                if (rectF.width() > 0.1f || rectF.height() > 0.1f) {
                                    shapes.add(
                                        ParsedSvgShape(
                                            path = androidPath.asComposePath(),
                                            fillColor = fillColor,
                                            bounds = Rect(rectF.left, rectF.top, rectF.right, rectF.bottom),
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name
                    if ((tag == "g" || tag == "svg") && stack.size > 1) {
                        stack.pop()
                    }
                }
            }
            eventType = parser.next()
        }
    }

    return ParsedSvgDocument(viewBox = viewBox, shapes = shapes)
}

private fun parsePathElement(d: String?): android.graphics.Path? {
    if (d.isNullOrBlank()) return null
    return runCatching {
        val composePath = PathParser().parsePathString(d).toPath()
        android.graphics.Path(composePath.asAndroidPath())
    }.getOrNull()
}

private fun parseEllipseElement(parser: XmlPullParser): android.graphics.Path? {
    val cx = parser.getAttributeValue(null, "cx")?.toFloatOrNull() ?: 0f
    val cy = parser.getAttributeValue(null, "cy")?.toFloatOrNull() ?: 0f
    val rx = parser.getAttributeValue(null, "rx")?.toFloatOrNull() ?: return null
    val ry = parser.getAttributeValue(null, "ry")?.toFloatOrNull() ?: return null
    return android.graphics.Path().apply {
        addOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), android.graphics.Path.Direction.CW)
    }
}

private fun parseCircleElement(parser: XmlPullParser): android.graphics.Path? {
    val cx = parser.getAttributeValue(null, "cx")?.toFloatOrNull() ?: 0f
    val cy = parser.getAttributeValue(null, "cy")?.toFloatOrNull() ?: 0f
    val r = parser.getAttributeValue(null, "r")?.toFloatOrNull() ?: return null
    return android.graphics.Path().apply {
        addCircle(cx, cy, r, android.graphics.Path.Direction.CW)
    }
}

private fun parseRectElement(parser: XmlPullParser): android.graphics.Path? {
    val x = parser.getAttributeValue(null, "x")?.toFloatOrNull() ?: 0f
    val y = parser.getAttributeValue(null, "y")?.toFloatOrNull() ?: 0f
    val w = parser.getAttributeValue(null, "width")?.toFloatOrNull() ?: return null
    val h = parser.getAttributeValue(null, "height")?.toFloatOrNull() ?: return null
    val rx = parser.getAttributeValue(null, "rx")?.toFloatOrNull() ?: 0f
    val ry = parser.getAttributeValue(null, "ry")?.toFloatOrNull() ?: rx
    return android.graphics.Path().apply {
        addRoundRect(RectF(x, y, x + w, y + h), rx, ry, android.graphics.Path.Direction.CW)
    }
}

private fun parseViewBox(raw: String?): Rect? {
    if (raw.isNullOrBlank()) return null
    val nums = raw.trim().split(Regex("[\\s,]+")).mapNotNull { it.toFloatOrNull() }
    if (nums.size != 4) return null
    return Rect(nums[0], nums[1], nums[0] + nums[2], nums[1] + nums[3])
}

private fun resolveFillColor(fill: String?, alpha: Float): Color? {
    if (fill.isNullOrBlank() || fill.equals("none", ignoreCase = true) || fill.startsWith("url(")) {
        return null
    }
    return runCatching {
        val parsed = AndroidColor.parseColor(fill.trim())
        Color(parsed).copy(alpha = (AndroidColor.alpha(parsed) / 255f) * alpha)
    }.getOrNull()
}

private val TRANSFORM_REGEX = Regex("""(matrix|translate|scale|rotate)\s*\(([^)]*)\)""")

private fun parseTransform(raw: String?): Matrix {
    val result = Matrix()
    if (raw.isNullOrBlank()) return result
    TRANSFORM_REGEX.findAll(raw).forEach { match ->
        val op = match.groupValues[1]
        val args = match.groupValues[2].trim().split(Regex("[\\s,]+")).mapNotNull { it.toFloatOrNull() }
        val step = Matrix()
        when (op) {
            "matrix" -> if (args.size >= 6) {
                step.setValues(
                    floatArrayOf(
                        args[0], args[2], args[4],
                        args[1], args[3], args[5],
                        0f, 0f, 1f,
                    )
                )
            }
            "translate" -> if (args.isNotEmpty()) {
                step.setTranslate(args[0], args.getOrElse(1) { 0f })
            }
            "scale" -> if (args.isNotEmpty()) {
                step.setScale(args[0], args.getOrElse(1) { args[0] })
            }
            "rotate" -> if (args.isNotEmpty()) {
                if (args.size >= 3) {
                    step.setRotate(args[0], args[1], args[2])
                } else {
                    step.setRotate(args[0])
                }
            }
        }
        result.preConcat(step)
    }
    return result
}

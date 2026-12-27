package com.wanbaohe.engine.android.tilestage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.surface.GameSurface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private object TileStageCmd {
    const val SET_CONFIG = 256
    const val SET_PALETTE = 257
    const val SET_TILES = 258
    const val TRIGGER_RIPPLE = 259
    const val SPAWN_PARTICLES = 260
    const val SET_ATLAS = 261
    const val TRIGGER_IMPULSE = 262
    const val CLEAR_FX = 263
}

private const val TILE_WIRE_FLOATS = 32
private const val TILE_WIRE_BYTES = TILE_WIRE_FLOATS * 4
private const val MAX_TILES = 512

enum class TileEaseMode(val wireValue: Float) {
    EaseOut(0f),
    SpringPop(1f),
}

enum class TileStageViewMode(val code: Int, val label: String, val tiltRad: Float) {
    Mode2D(0, "2D", 0.001f),
    Mode25D(1, "2.5D", 0.16f),
    Mode3D(2, "3D", 0.34f),
    ;

    fun next(): TileStageViewMode = when (this) {
        Mode2D -> Mode25D
        Mode25D -> Mode3D
        Mode3D -> Mode2D
    }

    companion object {
        fun fromCode(code: Int): TileStageViewMode = entries.firstOrNull { it.code == code } ?: Mode2D
    }
}

@Immutable
data class GlTileStageConfig(
    val cols: Int,
    val rows: Int,
    val boardAspect: Float = cols.toFloat() / rows.coerceAtLeast(1).toFloat(),
    val tiltRad: Float = 0.08f,
    val yawRad: Float = 0f,
    val trayPadding: Float = 0.045f,
    val trayCornerRadius: Float = 0.09f,
    /** 0 = clean recessed slots (2048/Minesweeper), 1 = 3x3 palace dividers (Sudoku) */
    val trayStyle: Int = 0,
)

@Immutable
data class GlTileStagePalette(
    val trayColor: Color,
    val trayBorderColor: Color,
    val slotColor: Color,
    val gridLineColor: Color,
    val accentColor: Color,
    val isDarkTheme: Boolean,
    val isGlassTheme: Boolean,
)

@Immutable
data class GlTileSpec(
    val fromU: Float,
    val fromV: Float,
    val toU: Float = fromU,
    val toV: Float = fromV,
    val sizeU: Float,
    val sizeV: Float,
    val fromElevation: Float = 0.035f,
    val toElevation: Float = fromElevation,
    val fromScale: Float = 1f,
    val toScale: Float = 1f,
    val cornerRadius: Float = 0.18f,
    val glow: Float = 0f,
    val specular: Float = 0.45f,
    val glyphIndex: Int = -1,
    val delaySeconds: Float = 0f,
    val durationSeconds: Float = 0f,
    val flipFromRad: Float = 0f,
    val flipToRad: Float = 0f,
    val alpha: Float = 1f,
    val easeMode: TileEaseMode = TileEaseMode.EaseOut,
    val fillColor: Color,
    val accentColor: Color = fillColor,
    val glyphTint: Color = Color.White,
)

@Immutable
data class GlTileAtlas(
    val width: Int,
    val height: Int,
    val cols: Int,
    val rows: Int,
    val rgba: ByteArray,
)

@Immutable
data class GlTileRippleEvent(
    val seq: Int,
    val u: Float,
    val v: Float,
    val maxRadius: Float = 0.55f,
    val color: Color,
)

@Immutable
data class GlTileParticleBurst(
    val seq: Int,
    val u: Float,
    val v: Float,
    val elevation: Float = 0.05f,
    val speed: Float = 1.2f,
    val size: Float = 11f,
    val count: Int = 18,
    val color: Color,
)

@Immutable
data class GlTileImpulseEvent(
    val seq: Int,
    val tiltX: Float = 0f,
    val tiltZ: Float = 0f,
    val shakeStrength: Float = 0f,
)

/**
 * 与 C++ `GlTileStageRenderer.cpp` (`buildTileStageCamera`) 1:1 一致的 3D 相机射线投影：
 * FOV=34°, MARGIN=1.045, target=(0, -0.01, 0), 平面 y=0。
 * 屏幕归一化坐标 (0..1, 0..1, y 向下) 与棋盘归一化 UV (0..1, 0..1, v 沿世界 +Z) 双向转换。
 */
object TileStageCameraProjection {
    private const val FOV_DEG = 34f
    private const val MARGIN = 1.06f

    private class Basis(
        val eyeX: Float,
        val eyeY: Float,
        val eyeZ: Float,
        val fx: Float,
        val fy: Float,
        val fz: Float,
        val rx: Float,
        val ry: Float,
        val rz: Float,
        val ux: Float,
        val uy: Float,
        val uz: Float,
        val tanHalf: Float,
        val aspect: Float,
        val halfW: Float,
    )

    private fun computeBasis(
        viewportAspect: Float,
        boardAspect: Float,
        tiltRad: Float,
        yawRad: Float,
    ): Basis {
        val aspect = max(viewportAspect, 0.35f)
        val halfW = boardAspect
        val halfH = 1f
        val fovRad = FOV_DEG * (PI.toFloat() / 180f)
        val tanHalf = tan(fovRad * 0.5f)
        val tilt = tiltRad.coerceIn(0.001f, 0.65f)
        val distH = (halfH * MARGIN) / tanHalf
        val distW = (halfW * MARGIN) / (tanHalf * aspect)
        val dist = max(distH, distW) * (1f + tilt * 0.30f)

        val horiz = sin(tilt) * dist
        val eyeX = sin(yawRad) * horiz
        val eyeY = cos(tilt) * dist
        val eyeZ = cos(yawRad) * horiz

        // Forward = normalize(target - eye), target = (0, -0.01, 0)
        var fx = -eyeX
        var fy = -0.01f - eyeY
        var fz = -eyeZ
        val fLen = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-6f)
        fx /= fLen
        fy /= fLen
        fz /= fLen

        val upX = 0f
        val upY = if (tilt < 0.08f) 0f else 1f
        val upZ = if (tilt < 0.08f) -1f else 0f

        // Right = normalize(cross(f, up))
        var rx = fy * upZ - fz * upY
        var ry = fz * upX - fx * upZ
        var rz = fx * upY - fy * upX
        val rLen = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-6f)
        rx /= rLen
        ry /= rLen
        rz /= rLen

        // True up = cross(r, f)
        val ux = ry * fz - rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy - ry * fx

        return Basis(eyeX, eyeY, eyeZ, fx, fy, fz, rx, ry, rz, ux, uy, uz, tanHalf, aspect, halfW)
    }

    fun screenToBoardUv(
        nx: Float,
        ny: Float,
        viewportAspect: Float,
        boardAspect: Float,
        tiltRad: Float,
        yawRad: Float = 0f,
    ): Offset? {
        val b = computeBasis(viewportAspect, boardAspect, tiltRad, yawRad)
        val ndcX = nx * 2f - 1f
        val ndcY = 1f - ny * 2f
        val sx = ndcX * b.tanHalf * b.aspect
        val sy = ndcY * b.tanHalf
        val dx = b.fx + b.rx * sx + b.ux * sy
        val dy = b.fy + b.ry * sx + b.uy * sy
        val dz = b.fz + b.rz * sx + b.uz * sy
        if (dy >= -1e-5f) return null
        val t = -b.eyeY / dy
        if (t <= 0f) return null
        val wx = b.eyeX + t * dx
        val wz = b.eyeZ + t * dz
        val halfW = if (kotlin.math.abs(b.halfW) < 1e-5f) 1e-5f else b.halfW
        val u = (wx / halfW + 1f) * 0.5f
        val v = (wz + 1f) * 0.5f
        return Offset(u, v)
    }

    fun boardUvToScreen(
        u: Float,
        v: Float,
        viewportAspect: Float,
        boardAspect: Float,
        tiltRad: Float,
        yawRad: Float = 0f,
    ): Offset {
        val b = computeBasis(viewportAspect, boardAspect, tiltRad, yawRad)
        val wx = (u * 2f - 1f) * b.halfW
        val wy = 0f
        val wz = (v * 2f - 1f) * 1f
        val vx = wx - b.eyeX
        val vy = wy - b.eyeY
        val vz = wz - b.eyeZ
        val depth = (vx * b.fx + vy * b.fy + vz * b.fz).coerceAtLeast(0.05f)
        val camX = vx * b.rx + vy * b.ry + vz * b.rz
        val camY = vx * b.ux + vy * b.uy + vz * b.uz
        val ndcX = camX / (depth * b.tanHalf * b.aspect)
        val ndcY = camY / (depth * b.tanHalf)
        return Offset((ndcX + 1f) * 0.5f, (1f - ndcY) * 0.5f)
    }
}

/**
 * Runtime CPU-baked RGBA glyph atlas (< 3ms, 0 KB APK assets).
 * Renders white glyphs (so shader multiplies by per-tile glyphTint) into a cols x rows grid.
 * If [customDrawer] is supplied, it is called with `canvas` translated to the cell's top-left
 * corner and `cellSize = min(cellW, cellH)`; draw inside `[0, cellSize] x [0, cellSize]` and return
 * `true` to skip default centered text rendering for that cell.
 */
fun bakeTextGlyphAtlas(
    glyphs: List<String>,
    cols: Int = 4,
    rows: Int = 4,
    atlasSizePx: Int = 512,
    typeface: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD),
    customDrawer: ((canvas: Canvas, index: Int, cellSize: Float, paint: Paint) -> Boolean)? = null,
): GlTileAtlas {
    val safeCols = cols.coerceAtLeast(1)
    val safeRows = rows.coerceAtLeast(1)
    val sizePx = atlasSizePx.coerceAtLeast(16)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL
        this.typeface = typeface
    }

    val cellW = sizePx.toFloat() / safeCols
    val cellH = sizePx.toFloat() / safeRows
    val cellSize = min(cellW, cellH)
    val maxCells = safeCols * safeRows

    for (index in 0 until min(glyphs.size, maxCells)) {
        val col = index % safeCols
        val row = index / safeCols
        val ox = col * cellW
        val oy = row * cellH
        val text = glyphs[index]

        if (customDrawer != null) {
            canvas.save()
            try {
                canvas.translate(ox, oy)
                if (customDrawer(canvas, index, cellSize, paint)) {
                    continue
                }
            } finally {
                canvas.restore()
            }
        }

        paint.color = android.graphics.Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textScaleX = 1f
        paint.typeface = typeface
        paint.textSize = cellSize * 0.62f
        if (text.isNotEmpty()) {
            val measured = paint.measureText(text)
            val maxWidth = cellW * 0.80f
            if (measured > maxWidth && measured > 0f) {
                paint.textSize = paint.textSize * (maxWidth / measured)
            }
        }
        val fm = paint.fontMetrics
        val cx = ox + cellW * 0.5f
        val baseline = (oy + cellH * 0.5f) - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(text, cx, baseline, paint)
    }

    val buffer = ByteBuffer.allocate(sizePx * sizePx * 4).order(ByteOrder.LITTLE_ENDIAN)
    bmp.copyPixelsToBuffer(buffer)
    bmp.recycle()
    return GlTileAtlas(sizePx, sizePx, safeCols, safeRows, buffer.array())
}

@Composable
fun GlTileStage(
    config: GlTileStageConfig,
    palette: GlTileStagePalette,
    tiles: List<GlTileSpec>,
    modifier: Modifier = Modifier,
    atlas: GlTileAtlas? = null,
    rippleEvent: GlTileRippleEvent? = null,
    particleBurst: GlTileParticleBurst? = null,
    impulseEvent: GlTileImpulseEvent? = null,
    tilesRevision: Int = 0,
    overlayContent: @Composable BoxScope.() -> Unit = {},
) {
    val controller = remember { EngineController("tile_stage_3d") }
    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    // 256 SET_CONFIG: int32[3](cols, rows, trayStyle) + float[5](boardAspect, tiltRad, yawRad, trayPadding, trayCornerRadius) = 32B
    LaunchedEffect(config) {
        val buf = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(config.cols)
        buf.putInt(config.rows)
        buf.putInt(config.trayStyle)
        buf.putFloat(config.boardAspect)
        buf.putFloat(config.tiltRad)
        buf.putFloat(config.yawRad)
        buf.putFloat(config.trayPadding)
        buf.putFloat(config.trayCornerRadius)
        controller.dispatchPayload(TileStageCmd.SET_CONFIG, buf.array())
    }

    // 257 SET_PALETTE: float[22] = 5 RGBA (20) + isDarkTheme (1) + isGlassTheme (1) = 88B
    LaunchedEffect(palette) {
        val buf = ByteBuffer.allocate(88).order(ByteOrder.LITTLE_ENDIAN)
        fun putColor(c: Color) {
            buf.putFloat(c.red)
            buf.putFloat(c.green)
            buf.putFloat(c.blue)
            buf.putFloat(c.alpha)
        }
        putColor(palette.trayColor)
        putColor(palette.trayBorderColor)
        putColor(palette.slotColor)
        putColor(palette.gridLineColor)
        putColor(palette.accentColor)
        buf.putFloat(if (palette.isDarkTheme) 1f else 0f)
        buf.putFloat(if (palette.isGlassTheme) 1f else 0f)
        controller.dispatchPayload(TileStageCmd.SET_PALETTE, buf.array())
    }

    // 261 SET_ATLAS: int32[4](width, height, cols, rows) + width*height*4 bytes
    LaunchedEffect(atlas) {
        val a = atlas ?: return@LaunchedEffect
        val expectedBytes = a.width * a.height * 4
        if (a.width <= 0 || a.height <= 0 || a.rgba.size < expectedBytes) return@LaunchedEffect
        val buf = ByteBuffer.allocate(16 + expectedBytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(a.width)
        buf.putInt(a.height)
        buf.putInt(a.cols)
        buf.putInt(a.rows)
        buf.put(a.rgba, 0, expectedBytes)
        controller.dispatchPayload(TileStageCmd.SET_ATLAS, buf.array())
    }

    // 258 SET_TILES: int32[1] count + count * TileWire(32 floats = 128B)
    LaunchedEffect(tiles, tilesRevision) {
        val count = tiles.size.coerceIn(0, MAX_TILES)
        val buf = ByteBuffer.allocate(4 + count * TILE_WIRE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(count)
        for (i in 0 until count) {
            val g = tiles[i]
            buf.putFloat(g.fromU)
            buf.putFloat(g.fromV)
            buf.putFloat(g.toU)
            buf.putFloat(g.toV)
            buf.putFloat(g.sizeU)
            buf.putFloat(g.sizeV)
            buf.putFloat(g.fromElevation)
            buf.putFloat(g.toElevation)
            buf.putFloat(g.fromScale)
            buf.putFloat(g.toScale)
            buf.putFloat(g.cornerRadius)
            buf.putFloat(g.glow)
            buf.putFloat(g.specular)
            buf.putFloat(g.glyphIndex.toFloat())
            buf.putFloat(g.delaySeconds)
            buf.putFloat(g.durationSeconds)
            buf.putFloat(g.flipFromRad)
            buf.putFloat(g.flipToRad)
            buf.putFloat(g.alpha)
            buf.putFloat(g.easeMode.wireValue)
            buf.putFloat(g.fillColor.red)
            buf.putFloat(g.fillColor.green)
            buf.putFloat(g.fillColor.blue)
            buf.putFloat(g.fillColor.alpha)
            buf.putFloat(g.accentColor.red)
            buf.putFloat(g.accentColor.green)
            buf.putFloat(g.accentColor.blue)
            buf.putFloat(g.accentColor.alpha)
            buf.putFloat(g.glyphTint.red)
            buf.putFloat(g.glyphTint.green)
            buf.putFloat(g.glyphTint.blue)
            buf.putFloat(g.glyphTint.alpha)
        }
        controller.dispatchPayload(TileStageCmd.SET_TILES, buf.array())
    }

    // 259 TRIGGER_RIPPLE: float[7] = u, v, maxRadius, r, g, b, a (28B)
    LaunchedEffect(rippleEvent?.seq) {
        val e = rippleEvent ?: return@LaunchedEffect
        val buf = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(e.u)
        buf.putFloat(e.v)
        buf.putFloat(e.maxRadius)
        buf.putFloat(e.color.red)
        buf.putFloat(e.color.green)
        buf.putFloat(e.color.blue)
        buf.putFloat(e.color.alpha)
        controller.dispatchPayload(TileStageCmd.TRIGGER_RIPPLE, buf.array())
    }

    // 260 SPAWN_PARTICLES: float[9] (u, v, elevation, speed, size, r, g, b, a) + int32[1] count (40B)
    LaunchedEffect(particleBurst?.seq) {
        val e = particleBurst ?: return@LaunchedEffect
        val buf = ByteBuffer.allocate(40).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(e.u)
        buf.putFloat(e.v)
        buf.putFloat(e.elevation)
        buf.putFloat(e.speed)
        buf.putFloat(e.size)
        buf.putFloat(e.color.red)
        buf.putFloat(e.color.green)
        buf.putFloat(e.color.blue)
        buf.putFloat(e.color.alpha)
        buf.putInt(e.count.coerceIn(1, 48))
        controller.dispatchPayload(TileStageCmd.SPAWN_PARTICLES, buf.array())
    }

    // 262 TRIGGER_IMPULSE: float[3] = tiltX, tiltZ, shakeStrength (12B)
    LaunchedEffect(impulseEvent?.seq) {
        val e = impulseEvent ?: return@LaunchedEffect
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(e.tiltX)
        buf.putFloat(e.tiltZ)
        buf.putFloat(e.shakeStrength)
        controller.dispatchPayload(TileStageCmd.TRIGGER_IMPULSE, buf.array())
    }

    Box(modifier = modifier) {
        GameSurface(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            onSnapshot = {},
            translucent = true,
            hapticsStrength = 0,
            handleTouchInView = false,
        )
        overlayContent()
    }
}

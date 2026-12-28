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

package com.wanbaohe.boardgame.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.wanbaohe.boardgame.R
import com.wanbaohe.boardgame.model.BoardCameraMode
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.model.BoardPalette
import com.wanbaohe.boardgame.model.BoardViewMode
import com.wanbaohe.boardgame.model.BoardVisualConfig
import com.wanbaohe.boardgame.model.BoardVisualPrefs
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.surface.GameSurface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private object GlBoardCmd {
    const val SET_BOARD_CONFIG = 256
    const val SET_PALETTE = 257
    const val SET_PIECES = 258
    const val SET_WINNING_LINE = 259
    const val TRIGGER_IMPACT = 260
    const val SET_ATLAS = 261
    const val TRIGGER_MOVE_GLIDE = 262
}

@Immutable
data class GlPieceSpec(
    val u: Float,
    val v: Float,
    val lift: Float = 0f,
    val scale: Float = 1f,
    val radius: Float = 0.045f,
    val side: Int = 0,
    val glyphIndex: Int = -1,
    val alpha: Float = 1f,
    val selected: Boolean = false,
    val isLastMove: Boolean = false,
)

@Immutable
data class GlBoardAtlas(
    val width: Int,
    val height: Int,
    val cols: Int,
    val rows: Int,
    val rgba: ByteArray,
)

@Immutable
data class GlImpactEvent(
    val seq: Int,
    val u: Float,
    val v: Float,
    val isAlert: Boolean = false,
    val playAudio: Boolean = false,
    val soundProfile: Int = 0, // 0=wood, 1=stone, 2=capture, 3=check
)

@Immutable
data class GlGlideEvent(
    val seq: Int,
    val fromU: Float,
    val fromV: Float,
    val toU: Float,
    val toV: Float,
    val pieceIndex: Int,
)

/**
 * 与 C++ `GlBoardGameRenderer.cpp` 严格一致的 3D 相机数学：
 * 支持 2D/2.5D/3D 任意倾角下的精确屏幕点击 → 棋盘平面射线求交，以及棋盘 UV → 屏幕投影。
 */
object BoardCameraProjection {
    private const val FOV_DEG = 34f
    private const val MARGIN = 1.008f

    fun tiltFor(mode: BoardCameraMode): Float = when (mode) {
        BoardCameraMode.TOP_DOWN_2_5D -> 0.14f
        BoardCameraMode.TABLETOP_3D -> 0.44f
    }

    fun tiltFor(mode: BoardViewMode): Float = when (mode) {
        BoardViewMode.FLAT_2D -> 0.0f
        BoardViewMode.TOP_DOWN_2_5D -> 0.14f
        BoardViewMode.TABLETOP_3D -> 0.44f
    }

    fun depthFor(mode: BoardViewMode): Float = when (mode) {
        BoardViewMode.FLAT_2D -> 0.0f
        BoardViewMode.TOP_DOWN_2_5D -> 0.55f
        BoardViewMode.TABLETOP_3D -> 1.0f
    }

    private data class Basis(
        val eyeX: Float, val eyeY: Float, val eyeZ: Float,
        val fx: Float, val fy: Float, val fz: Float,
        val rx: Float, val ry: Float, val rz: Float,
        val ux: Float, val uy: Float, val uz: Float,
        val tanHalfFov: Float,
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
        val fovRad = FOV_DEG * (PI.toFloat() / 180f)
        val tanHalf = tan(fovRad * 0.5f)
        val distH = MARGIN / tanHalf
        val distW = (halfW * MARGIN) / (tanHalf * aspect)
        val tilt = tiltRad.coerceIn(0.0f, 0.72f)
        val dist = max(distH, distW) * (1f + tilt * 0.22f)
        val sinT = sin(tilt)
        val cosT = cos(tilt)
        val sinY = sin(yawRad)
        val cosY = cos(yawRad)
        val horiz = sinT * dist
        val eyeX = sinY * horiz
        val eyeY = cosT * dist
        val eyeZ = cosY * horiz

        // Forward = normalize(target - eye), target = (0, -0.055 * clamp(tilt/0.44), 0)
        val targetY = -0.055f * (tilt / 0.44f).coerceIn(0f, 1f)
        var fx = -eyeX
        var fy = targetY - eyeY
        var fz = -eyeZ
        val fLen = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-6f)
        fx /= fLen; fy /= fLen; fz /= fLen

        // 连续无奇点上向量，与 C++ GlBoardGameRenderer / GlDecisionWheelRenderer 严格一致
        val upX = -sinY * cosT
        val upY = sinT
        val upZ = -cosY * cosT

        // Right = normalize(cross(f, up))
        var rx = fy * upZ - fz * upY
        var ry = fz * upX - fx * upZ
        var rz = fx * upY - fy * upX
        val rLen = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-6f)
        rx /= rLen; ry /= rLen; rz /= rLen

        // True up = cross(r, f)
        val ux = ry * fz - rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy - ry * fx

        return Basis(eyeX, eyeY, eyeZ, fx, fy, fz, rx, ry, rz, ux, uy, uz, tanHalf, aspect, halfW)
    }

    /** 屏幕归一化坐标 (0..1, 0..1) → 棋盘平面 UV (0..1, 0..1)，若未击中返回 null。 */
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
        val sx = ndcX * b.tanHalfFov * b.aspect
        val sy = ndcY * b.tanHalfFov
        val dx = b.fx + b.rx * sx + b.ux * sy
        val dy = b.fy + b.ry * sx + b.uy * sy
        val dz = b.fz + b.rz * sx + b.uz * sy
        if (dy >= -1e-5f) return null
        val t = -b.eyeY / dy
        if (t <= 0f) return null
        val wx = b.eyeX + t * dx
        val wz = b.eyeZ + t * dz
        val u = (wx / b.halfW + 1f) * 0.5f
        val v = (wz + 1f) * 0.5f
        return Offset(u, v)
    }

    /** 3D 棋盘/棋子平面圆盘在屏幕像素空间中的精确椭圆投影结果。 */
    data class ProjectedDisc(
        val center: Offset,
        val rx: Float,
        val ry: Float,
    )

    /** 与 C++ `kPieceVert` 完全一致的棋子顶面世界高度，确保 2.5D/3D 选中环与棋子顶面严丝合缝。 */
    fun pieceTopY(
        kind: BoardGameKind,
        worldRadius: Float,
        lift: Float,
        selected: Boolean,
        depthFactor: Float,
    ): Float {
        val d = depthFactor.coerceIn(0f, 1f)
        val r = worldRadius * if (selected) 1.06f else 1f
        val baseH = when (kind) {
            BoardGameKind.WEIQI, BoardGameKind.GOMOKU -> r * 0.46f
            BoardGameKind.XIANGQI -> r * 0.42f
            BoardGameKind.CHESS -> r * 0.48f
        }
        val hScale = baseH * (0.06f + 0.94f * d)
        val scaledLift = lift * (0.15f + 0.85f * d)
        return scaledLift + 0.003f + hScale
    }

    private fun projectWorldPoint(b: Basis, wx: Float, wy: Float, wz: Float): Offset {
        val vx = wx - b.eyeX
        val vy = wy - b.eyeY
        val vz = wz - b.eyeZ
        val depth = (vx * b.fx + vy * b.fy + vz * b.fz).coerceAtLeast(0.05f)
        val camX = vx * b.rx + vy * b.ry + vz * b.rz
        val camY = vx * b.ux + vy * b.uy + vz * b.uz
        val ndcX = camX / (depth * b.tanHalfFov * b.aspect)
        val ndcY = camY / (depth * b.tanHalfFov)
        return Offset((ndcX + 1f) * 0.5f, (1f - ndcY) * 0.5f)
    }

    /** 棋盘平面 UV (0..1, 0..1) → 屏幕归一化坐标 (0..1, 0..1)，支持指定世界高度 [worldY]。 */
    fun boardUvToScreen(
        u: Float,
        v: Float,
        viewportAspect: Float,
        boardAspect: Float,
        tiltRad: Float,
        yawRad: Float = 0f,
        worldY: Float = 0.003f,
    ): Offset {
        val b = computeBasis(viewportAspect, boardAspect, tiltRad, yawRad)
        val wx = (u * 2f - 1f) * b.halfW
        val wz = v * 2f - 1f
        return projectWorldPoint(b, wx, worldY, wz)
    }

    /**
     * 将棋盘平面或棋子顶面的水平圆盘 (u, v, worldRadius, worldY) 精确投影为屏幕像素椭圆 (center, rx, ry)，
     * 自动适配 2D / 2.5D / 3D 任意倾角下的近大远小与纵轴透视压扁。
     */
    fun projectBoardDisc(
        u: Float,
        v: Float,
        worldRadius: Float,
        widthPx: Float,
        heightPx: Float,
        boardAspect: Float,
        tiltRad: Float,
        worldY: Float = 0.003f,
        yawRad: Float = 0f,
    ): ProjectedDisc {
        val viewportAspect = widthPx / heightPx.coerceAtLeast(1f)
        val b = computeBasis(viewportAspect, boardAspect, tiltRad, yawRad)
        val wx = (u * 2f - 1f) * b.halfW
        val wz = v * 2f - 1f
        val cNorm = projectWorldPoint(b, wx, worldY, wz)
        val rRight = projectWorldPoint(b, wx + worldRadius, worldY, wz)
        val rFront = projectWorldPoint(b, wx, worldY, wz + worldRadius)
        val rBack = projectWorldPoint(b, wx, worldY, wz - worldRadius)
        val rx = kotlin.math.abs(rRight.x - cNorm.x) * widthPx
        val ry = 0.5f * kotlin.math.abs(rFront.y - rBack.y) * heightPx
        return ProjectedDisc(
            center = Offset(cNorm.x * widthPx, cNorm.y * heightPx),
            rx = rx.coerceAtLeast(1f),
            ry = ry.coerceAtLeast(1f),
        )
    }
}

/**
 * 在 Kotlin 侧驱动平滑弹簧倾角与立体厚度因子，同时供给 GL 相机与 Compose 覆盖层投影，
 * 消除 2D <-> 2.5D <-> 3D 过渡期间的错位漂移。
 */
@Composable
fun rememberAnimatedBoardTilt(viewMode: BoardViewMode): Float {
    val tilt by animateFloatAsState(
        targetValue = BoardCameraProjection.tiltFor(viewMode),
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "boardgame_tilt_rad",
    )
    return tilt
}

@Composable
fun rememberAnimatedBoardDepth(viewMode: BoardViewMode): Float {
    val depth by animateFloatAsState(
        targetValue = BoardCameraProjection.depthFor(viewMode),
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "boardgame_depth_factor",
    )
    return depth
}

@Composable
fun rememberAnimatedBoardTilt(cameraMode: BoardCameraMode): Float {
    val tilt by animateFloatAsState(
        targetValue = BoardCameraProjection.tiltFor(cameraMode),
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "boardgame_cam_tilt_rad",
    )
    return tilt
}

/**
 * 共享 OpenGL ES 3.0 3D 器物棋盘宿主视图（统一承接 2D / 2.5D / 3D 渲染）：
 * - 透明 `GameTextureView` 无缝融入 OneBox Liquid Glass 与壁纸背景；
 * - 内置 `supportsIdle` 静止自动 0% GPU 休眠，声音/震动统一遵循各棋种原有静音设置避免双播。
 */
@Composable
fun GlBoardGameStage(
    kind: BoardGameKind,
    gridCols: Int,
    gridRows: Int,
    boardAspect: Float,
    flipped: Boolean,
    palette: BoardPalette,
    isDark: Boolean,
    visualConfig: BoardVisualConfig,
    pieces: List<GlPieceSpec>,
    modifier: Modifier = Modifier,
    tiltRad: Float = BoardCameraProjection.tiltFor(visualConfig.viewMode),
    depthFactor: Float = BoardCameraProjection.depthFor(visualConfig.viewMode),
    atlas: GlBoardAtlas? = null,
    impactEvent: GlImpactEvent? = null,
    glideEvent: GlGlideEvent? = null,
    winningLine: Pair<Offset, Offset>? = null,
    hapticsStrength: Int = 0,
    showCameraToggle: Boolean = false,
    overlayContent: @Composable BoxScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val controller = remember { EngineController("boardgame_3d") }
    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    LaunchedEffect(kind, gridCols, gridRows, boardAspect, flipped, tiltRad, depthFactor) {
        val buf = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(kind.id)
        buf.putInt(gridCols)
        buf.putInt(gridRows)
        buf.putInt(if (flipped) 1 else 0)
        buf.putFloat(boardAspect)
        buf.putFloat(tiltRad)
        buf.putFloat(0f)
        buf.putFloat(depthFactor)
        controller.dispatchPayload(GlBoardCmd.SET_BOARD_CONFIG, buf.array())
    }

    LaunchedEffect(palette, isDark, scheme.primary, scheme.surface, scheme.onSurface) {
        val buf = ByteBuffer.allocate(71 * 4).order(ByteOrder.LITTLE_ENDIAN)
        fun putColor(c: Color) {
            buf.putFloat(c.red)
            buf.putFloat(c.green)
            buf.putFloat(c.blue)
            buf.putFloat(c.alpha)
        }
        putColor(palette.surfacePrimary)
        putColor(palette.surfaceSecondary)
        putColor(palette.frameOuter)
        putColor(palette.frameInnerBevel)
        putColor(palette.gridLine)
        putColor(palette.pieceLightFill)
        putColor(palette.pieceLightEdge)
        putColor(palette.pieceDarkFill)
        putColor(palette.pieceDarkEdge)
        putColor(palette.redPieceInk)
        putColor(palette.blackPieceInk)
        putColor(palette.lastMoveAccent)
        putColor(palette.selectionAccent)
        putColor(palette.checkAccent)
        buf.putFloat(if (isDark) 1f else 0f)
        buf.putFloat(palette.woodGrainStrength)
        buf.putFloat(if (palette.isTranslucentGlass) 1f else 0f)
        putColor(scheme.primary)
        putColor(scheme.surface)
        putColor(scheme.onSurface)
        controller.dispatchPayload(GlBoardCmd.SET_PALETTE, buf.array())
    }

    LaunchedEffect(atlas) {
        val a = atlas ?: return@LaunchedEffect
        val buf = ByteBuffer.allocate(16 + a.rgba.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(a.width)
        buf.putInt(a.height)
        buf.putInt(a.cols)
        buf.putInt(a.rows)
        buf.put(a.rgba)
        controller.dispatchPayload(GlBoardCmd.SET_ATLAS, buf.array())
    }

    LaunchedEffect(pieces) {
        val count = pieces.size.coerceAtMost(400)
        val buf = ByteBuffer.allocate(4 + count * 40).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(count)
        for (i in 0 until count) {
            val p = pieces[i]
            buf.putFloat(p.u)
            buf.putFloat(p.v)
            buf.putFloat(p.lift)
            buf.putFloat(p.scale)
            buf.putFloat(p.radius)
            buf.putInt(p.side)
            buf.putInt(p.glyphIndex)
            buf.putFloat(p.alpha)
            buf.putFloat(if (p.selected) 1f else 0f)
            buf.putFloat(if (p.isLastMove) 1f else 0f)
        }
        controller.dispatchPayload(GlBoardCmd.SET_PIECES, buf.array())
    }

    LaunchedEffect(winningLine) {
        val buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        if (winningLine != null) {
            buf.putFloat(1f)
            buf.putFloat(winningLine.first.x)
            buf.putFloat(winningLine.first.y)
            buf.putFloat(winningLine.second.x)
            buf.putFloat(winningLine.second.y)
        } else {
            repeat(5) { buf.putFloat(0f) }
        }
        controller.dispatchPayload(GlBoardCmd.SET_WINNING_LINE, buf.array())
    }

    LaunchedEffect(glideEvent?.seq) {
        val g = glideEvent ?: return@LaunchedEffect
        val buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(g.fromU)
        buf.putFloat(g.fromV)
        buf.putFloat(g.toU)
        buf.putFloat(g.toV)
        buf.putInt(g.pieceIndex)
        controller.dispatchPayload(GlBoardCmd.TRIGGER_MOVE_GLIDE, buf.array())
    }

    LaunchedEffect(impactEvent?.seq) {
        val e = impactEvent ?: return@LaunchedEffect
        val buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        buf.putFloat(e.u)
        buf.putFloat(e.v)
        buf.putFloat(if (e.isAlert) 1f else 0f)
        buf.putFloat(if (e.playAudio) 1f else 0f)
        buf.putInt(e.soundProfile)
        controller.dispatchPayload(GlBoardCmd.TRIGGER_IMPACT, buf.array())
    }

    Box(modifier = modifier) {
        GameSurface(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            onSnapshot = {},
            translucent = true,
            hapticsStrength = hapticsStrength,
            handleTouchInView = false,
        )
        overlayContent()
        if (showCameraToggle) {
            val is3D = visualConfig.cameraMode == BoardCameraMode.TABLETOP_3D
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(ThemeCorners(999.dp))
                    .clickable(role = Role.Button) {
                        BoardVisualPrefs.toggleCameraMode(context)
                    },
                style = GlassStyle.Regular,
                shape = ThemeCorners(999.dp),
                color = if (is3D) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val tint = if (is3D) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    Icon(
                        imageVector = Icons.Outlined.LineMarkupLayers,
                        contentDescription = stringResource(R.string.boardgame_view_toggle),
                        tint = tint,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (is3D) "3D" else "2.5D",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = tint,
                    )
                }
            }
        }
    }
}

/**
 * 象棋 14 字楷书 + 楚河汉界 4×4 RGBA 字形图集烘焙器（单次 CPU 渲染 < 3ms，零 APK 贴图）。
 */
fun bakeXiangqiGlyphAtlas(typeface: Typeface): GlBoardAtlas {
    val size = 512
    val cols = 4
    val rows = 4
    val cell = size / cols
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        this.typeface = typeface
    }
    val glyphs = arrayOf(
        "帅", "仕", "相", "傌",
        "俥", "炮", "兵", "将",
        "士", "象", "馬", "車",
        "砲", "卒", "楚 河", "漢 界",
    )
    glyphs.forEachIndexed { idx, text ->
        val cx = (idx % cols) * cell + cell * 0.5f
        val cy = (idx / cols) * cell + cell * 0.5f
        if (idx >= 14) {
            // 河界矩形物理宽高比约 2:1，预压 0.5× 水平比例使盘面采样后恢复 1:1 自然楷书比例且清晰锐利
            paint.textScaleX = 0.50f
            paint.textSize = cell * 0.66f
        } else {
            paint.textScaleX = 1.0f
            paint.textSize = cell * 0.74f
        }
        val fm = paint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(text, cx, baseline, paint)
    }
    val rgba = bitmapToRgba(bmp)
    bmp.recycle()
    return GlBoardAtlas(size, size, cols, rows, rgba)
}

/**
 * 国际象棋 12 枚经典 Staunton 矢量剪影 4×4 RGBA 图集烘焙器（零 APK 位图，支持 2.5D/3D 高清浮雕）。
 * 索引 0..5 = 白子 (K, Q, R, B, N, P)，索引 6..11 = 黑子 (K, Q, R, B, N, P)。
 */
fun bakeChessStauntonAtlas(): GlBoardAtlas {
    val size = 512
    val cols = 4
    val rows = 4
    val cell = size / cols
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    for (side in 0..1) {
        val isWhite = side == 0
        for (typeIdx in 0..5) {
            val idx = side * 6 + typeIdx
            val ox = (idx % cols) * cell.toFloat()
            val oy = (idx / cols) * cell.toFloat()
            val scale = (cell * 0.86f) / 45f
            val pad = (cell - 45f * scale) * 0.5f

            canvas.save()
            canvas.translate(ox + pad, oy + pad)
            canvas.scale(scale, scale)

            // 白子深焦糖浮雕，黑子暖象牙金浮雕（在白/黑棋章底色上对比度极佳）
            fillPaint.color = if (isWhite) 0xFF3E3024.toInt() else 0xFFEFE4CE.toInt()
            strokePaint.color = if (isWhite) 0xFF281E16.toInt() else 0xFFB8A382.toInt()
            strokePaint.strokeWidth = 1.4f

            drawAndroidStauntonSilhouette(canvas, typeIdx, fillPaint, strokePaint)
            canvas.restore()
        }
    }

    val rgba = bitmapToRgba(bmp)
    bmp.recycle()
    return GlBoardAtlas(size, size, cols, rows, rgba)
}

private fun drawAndroidStauntonSilhouette(canvas: Canvas, typeIdx: Int, fill: Paint, stroke: Paint) {
    val p = Path()
    when (typeIdx) {
        0 -> { // King
            canvas.drawLine(22.5f, 5.5f, 22.5f, 13f, stroke.apply { strokeWidth = 2.6f })
            canvas.drawLine(18.8f, 8.2f, 26.2f, 8.2f, stroke)
            stroke.strokeWidth = 1.4f
            p.moveTo(12.5f, 32.5f)
            p.cubicTo(8f, 26.8f, 7.6f, 18.2f, 13.8f, 15.8f)
            p.cubicTo(17.5f, 14.4f, 20.6f, 16.5f, 22.5f, 19.6f)
            p.cubicTo(24.4f, 16.5f, 27.5f, 14.4f, 31.2f, 15.8f)
            p.cubicTo(37.4f, 18.2f, 37f, 26.8f, 32.5f, 32.5f)
            p.close()
            canvas.drawPath(p, fill)
            val base = Path().apply {
                moveTo(11f, 39.5f); lineTo(34f, 39.5f); lineTo(34f, 35.5f); lineTo(32f, 32.8f)
                lineTo(13f, 32.8f); lineTo(11f, 35.5f); close()
            }
            canvas.drawPath(base, fill)
        }
        1 -> { // Queen
            p.apply {
                moveTo(11.5f, 39.5f); lineTo(33.5f, 39.5f); lineTo(33.5f, 35.8f); lineTo(31.6f, 32.5f)
                lineTo(36.8f, 14.5f); lineTo(29.8f, 23f); lineTo(29.5f, 11.8f); lineTo(24.8f, 21.5f)
                lineTo(22.5f, 10.2f); lineTo(20.2f, 21.5f); lineTo(15.5f, 11.8f); lineTo(15.2f, 23f)
                lineTo(8.2f, 14.5f); lineTo(13.4f, 32.5f); lineTo(11.5f, 35.8f); close()
            }
            canvas.drawPath(p, fill)
            canvas.drawCircle(8f, 13f, 2.2f, fill)
            canvas.drawCircle(15.2f, 10.4f, 2.2f, fill)
            canvas.drawCircle(22.5f, 8.8f, 2.2f, fill)
            canvas.drawCircle(29.8f, 10.4f, 2.2f, fill)
            canvas.drawCircle(37f, 13f, 2.2f, fill)
        }
        2 -> { // Rook
            p.apply {
                moveTo(10.5f, 39.5f); lineTo(34.5f, 39.5f); lineTo(34.5f, 36.2f); lineTo(31.5f, 33.5f)
                lineTo(30.2f, 18.5f); lineTo(33.2f, 15.8f); lineTo(33.2f, 9.5f); lineTo(28.5f, 9.5f)
                lineTo(28.5f, 12.6f); lineTo(25.1f, 12.6f); lineTo(25.1f, 9.5f); lineTo(19.9f, 9.5f)
                lineTo(19.9f, 12.6f); lineTo(16.5f, 12.6f); lineTo(16.5f, 9.5f); lineTo(11.8f, 9.5f)
                lineTo(11.8f, 15.8f); lineTo(14.8f, 18.5f); lineTo(13.5f, 33.5f); lineTo(10.5f, 36.2f)
                close()
            }
            canvas.drawPath(p, fill)
        }
        3 -> { // Bishop
            canvas.drawCircle(22.5f, 8.0f, 2.5f, fill)
            p.apply {
                moveTo(16.2f, 31.2f)
                cubicTo(12.8f, 26.2f, 13f, 16.8f, 22.5f, 10.6f)
                cubicTo(32f, 16.8f, 32.2f, 26.2f, 28.8f, 31.2f)
                close()
            }
            canvas.drawPath(p, fill)
            val base = Path().apply {
                moveTo(10.5f, 39.5f); lineTo(34.5f, 39.5f)
                cubicTo(34f, 35.8f, 31.6f, 33.5f, 28.8f, 32f); lineTo(16.2f, 32f)
                cubicTo(13.4f, 33.5f, 11f, 35.8f, 10.5f, 39.5f); close()
            }
            canvas.drawPath(base, fill)
        }
        4 -> { // Knight
            p.apply {
                moveTo(11.5f, 39.5f); lineTo(34.5f, 39.5f); lineTo(34.5f, 36.2f)
                cubicTo(34.2f, 29.5f, 33.6f, 19.8f, 29.2f, 14f)
                cubicTo(27f, 11.1f, 23.6f, 9.6f, 21f, 9.6f)
                lineTo(18.6f, 6.8f); lineTo(16.8f, 10.6f)
                cubicTo(14.2f, 12.2f, 11.4f, 16.2f, 10f, 20.5f)
                cubicTo(9.4f, 22.4f, 10.7f, 24.4f, 12.8f, 24.2f)
                cubicTo(14.8f, 24f, 16.7f, 22.6f, 18.4f, 21.2f)
                cubicTo(19.6f, 22.4f, 18.4f, 25.8f, 15.2f, 28.6f)
                cubicTo(12.8f, 30.8f, 11.5f, 33.5f, 11.5f, 36.2f); close()
            }
            canvas.drawPath(p, fill)
        }
        else -> { // Pawn
            p.apply {
                moveTo(12f, 39.5f); lineTo(33f, 39.5f)
                cubicTo(33f, 35.5f, 30.2f, 33.2f, 27.6f, 32f)
                cubicTo(26.5f, 28.5f, 25.8f, 25f, 26.8f, 22.5f)
                lineTo(18.2f, 22.5f)
                cubicTo(19.2f, 25f, 18.5f, 28.5f, 17.4f, 32f)
                cubicTo(14.8f, 33.2f, 12f, 35.5f, 12f, 39.5f); close()
            }
            canvas.drawPath(p, fill)
            canvas.drawRoundRect(16f, 20.2f, 29f, 23.4f, 1.5f, 1.5f, fill)
            canvas.drawCircle(22.5f, 15.0f, 5.6f, fill)
        }
    }
}

private fun bitmapToRgba(bmp: Bitmap): ByteArray {
    val buf = ByteBuffer.allocate(bmp.byteCount)
    bmp.copyPixelsToBuffer(buf)
    return buf.array()
}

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

package com.wanbaohe.boardgame.model

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BoardGameKind(val id: Int, val prefKey: String) {
    XIANGQI(0, "xiangqi"),
    CHESS(1, "chess"),
    WEIQI(2, "weiqi"),
    GOMOKU(3, "gomoku"),
}

enum class BoardMaterialTheme(val id: Int) {
    GLASS(3),
    THEME(4),
    CRAFT(0),
    SLATE(1),
    PAPER(2),
}

enum class BoardCameraMode(val id: Int) {
    TOP_DOWN_2_5D(0),
    TABLETOP_3D(1),
}

enum class BoardRenderEngine(val id: Int) {
    GL_3D(0),
    CANVAS_2D(1),
}

enum class BoardViewMode(val id: Int) {
    FLAT_2D(0),
    TOP_DOWN_2_5D(1),
    TABLETOP_3D(2),
}

@Immutable
data class BoardVisualConfig(
    val theme: BoardMaterialTheme = BoardMaterialTheme.GLASS,
    val cameraMode: BoardCameraMode = BoardCameraMode.TOP_DOWN_2_5D,
    val renderEngine: BoardRenderEngine = BoardRenderEngine.CANVAS_2D,
) {
    val viewMode: BoardViewMode
        get() = when {
            renderEngine == BoardRenderEngine.CANVAS_2D -> BoardViewMode.FLAT_2D
            cameraMode == BoardCameraMode.TABLETOP_3D -> BoardViewMode.TABLETOP_3D
            else -> BoardViewMode.TOP_DOWN_2_5D
        }
}

@Immutable
data class BoardPalette(
    val surfacePrimary: Color,
    val surfaceSecondary: Color,
    val frameOuter: Color,
    val frameInnerBevel: Color,
    val gridLine: Color,
    val gridAccent: Color,
    val coordInk: Color,
    val pieceLightFill: Color,
    val pieceLightEdge: Color,
    val pieceDarkFill: Color,
    val pieceDarkEdge: Color,
    val redPieceInk: Color,
    val blackPieceInk: Color,
    val lastMoveAccent: Color,
    val selectionAccent: Color,
    val checkAccent: Color,
    val isTranslucentGlass: Boolean,
    val woodGrainStrength: Float,
)

object BoardVisualPrefs {
    private const val PREF_NAME = "onebox_boardgame_visuals"
    private const val KEY_CAMERA = "camera_mode"
    private const val KEY_ENGINE = "render_engine"

    private val flows = mutableMapOf<BoardGameKind, MutableStateFlow<BoardVisualConfig>>()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun stateFor(context: Context, kind: BoardGameKind): StateFlow<BoardVisualConfig> {
        synchronized(flows) {
            return flows.getOrPut(kind) {
                val p = prefs(context)
                MutableStateFlow(readConfig(p, kind))
            }.asStateFlow()
        }
    }

    private fun readConfig(p: android.content.SharedPreferences, kind: BoardGameKind): BoardVisualConfig {
        val themeOrd = p.getInt("theme_${kind.prefKey}", BoardMaterialTheme.GLASS.id)
        val camOrd = p.getInt(KEY_CAMERA, BoardCameraMode.TOP_DOWN_2_5D.id)
        val engOrd = p.getInt(KEY_ENGINE, BoardRenderEngine.CANVAS_2D.id)
        return BoardVisualConfig(
            theme = BoardMaterialTheme.entries.firstOrNull { it.id == themeOrd } ?: BoardMaterialTheme.GLASS,
            cameraMode = BoardCameraMode.entries.firstOrNull { it.id == camOrd } ?: BoardCameraMode.TOP_DOWN_2_5D,
            renderEngine = BoardRenderEngine.entries.firstOrNull { it.id == engOrd } ?: BoardRenderEngine.CANVAS_2D,
        )
    }

    fun setTheme(context: Context, kind: BoardGameKind, theme: BoardMaterialTheme) {
        prefs(context).edit().putInt("theme_${kind.prefKey}", theme.id).apply()
        synchronized(flows) {
            flows[kind]?.let { it.value = it.value.copy(theme = theme) }
        }
    }

    fun setCameraMode(context: Context, mode: BoardCameraMode) {
        prefs(context).edit().putInt(KEY_CAMERA, mode.id).apply()
        synchronized(flows) {
            flows.values.forEach { it.value = it.value.copy(cameraMode = mode) }
        }
    }

    fun toggleCameraMode(context: Context): BoardCameraMode {
        val p = prefs(context)
        val current = p.getInt(KEY_CAMERA, BoardCameraMode.TOP_DOWN_2_5D.id)
        val next = if (current == BoardCameraMode.TOP_DOWN_2_5D.id) {
            BoardCameraMode.TABLETOP_3D
        } else {
            BoardCameraMode.TOP_DOWN_2_5D
        }
        setCameraMode(context, next)
        return next
    }

    fun setRenderEngine(context: Context, engine: BoardRenderEngine) {
        prefs(context).edit().putInt(KEY_ENGINE, engine.id).apply()
        synchronized(flows) {
            flows.values.forEach { it.value = it.value.copy(renderEngine = engine) }
        }
    }

    fun setViewMode(context: Context, mode: BoardViewMode) {
        val (engine, cam) = when (mode) {
            BoardViewMode.FLAT_2D -> BoardRenderEngine.CANVAS_2D to BoardCameraMode.TOP_DOWN_2_5D
            BoardViewMode.TOP_DOWN_2_5D -> BoardRenderEngine.GL_3D to BoardCameraMode.TOP_DOWN_2_5D
            BoardViewMode.TABLETOP_3D -> BoardRenderEngine.GL_3D to BoardCameraMode.TABLETOP_3D
        }
        prefs(context).edit()
            .putInt(KEY_ENGINE, engine.id)
            .putInt(KEY_CAMERA, cam.id)
            .apply()
        synchronized(flows) {
            flows.values.forEach { it.value = it.value.copy(renderEngine = engine, cameraMode = cam) }
        }
    }

    /** 2D(默认平面) -> 2.5D -> 3D -> 2D 循环切换 */
    fun cycleViewMode(context: Context): BoardViewMode {
        val p = prefs(context)
        val eng = p.getInt(KEY_ENGINE, BoardRenderEngine.CANVAS_2D.id)
        val cam = p.getInt(KEY_CAMERA, BoardCameraMode.TOP_DOWN_2_5D.id)
        val next = when {
            eng == BoardRenderEngine.CANVAS_2D.id -> BoardViewMode.TOP_DOWN_2_5D
            cam == BoardCameraMode.TABLETOP_3D.id -> BoardViewMode.FLAT_2D
            else -> BoardViewMode.TABLETOP_3D
        }
        setViewMode(context, next)
        return next
    }
}

@Composable
fun rememberBoardVisualConfig(kind: BoardGameKind): BoardVisualConfig {
    val context = LocalContext.current
    val flow = remember(context, kind) { BoardVisualPrefs.stateFor(context, kind) }
    val state by flow.collectAsState()
    return state
}

@Composable
fun rememberBoardPalette(
    kind: BoardGameKind,
    theme: BoardMaterialTheme,
    forExport: Boolean = false,
): BoardPalette {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.42f
    val effectiveTheme = if (forExport && theme == BoardMaterialTheme.GLASS) BoardMaterialTheme.THEME else theme
    return remember(kind, effectiveTheme, isDark, scheme) {
        resolveBoardPalette(kind, effectiveTheme, isDark, scheme)
    }
}

fun resolveBoardPalette(
    kind: BoardGameKind,
    theme: BoardMaterialTheme,
    isDark: Boolean,
    scheme: ColorScheme,
): BoardPalette {
    if (theme == BoardMaterialTheme.THEME) {
        // 跟随 App 当前主题色系（Material3 Dynamic / 莫奈 / 全部自定义主题，明暗双态清晰高对比）
        val isChess = kind == BoardGameKind.CHESS
        val primarySurface = if (isChess) {
            lerp(scheme.surfaceContainerLowest, scheme.surfaceContainerLow, if (isDark) 0.45f else 0.25f)
        } else {
            lerp(scheme.surfaceContainerHigh, scheme.primaryContainer, if (isDark) 0.24f else 0.36f)
        }
        val secondarySurface = if (isChess) {
            lerp(scheme.primaryContainer, scheme.primary, if (isDark) 0.26f else 0.32f)
        } else {
            lerp(scheme.surfaceContainer, scheme.secondaryContainer, if (isDark) 0.22f else 0.34f)
        }
        val frame = lerp(scheme.surfaceContainerHighest, scheme.primary, if (isDark) 0.26f else 0.30f)
        val bevel = lerp(primarySurface, scheme.primary, 0.35f)
        return BoardPalette(
            surfacePrimary = primarySurface,
            surfaceSecondary = secondarySurface,
            frameOuter = frame,
            frameInnerBevel = bevel,
            gridLine = scheme.onSurface.copy(alpha = if (isDark) 0.64f else 0.74f),
            gridAccent = scheme.primary,
            coordInk = scheme.onSurfaceVariant,
            pieceLightFill = if (isDark) Color(0xFFF0ECE4) else Color(0xFFFCFBF8),
            pieceLightEdge = lerp(scheme.outlineVariant, Color(0xFF8C877E), 0.55f),
            pieceDarkFill = Color(0xFF1F2227),
            pieceDarkEdge = Color(0xFF474D57),
            redPieceInk = Color(0xFFC0342C),
            blackPieceInk = Color(0xFF1E262E),
            lastMoveAccent = scheme.primary,
            selectionAccent = scheme.tertiary,
            checkAccent = Color(0xFFC9382F),
            isTranslucentGlass = false,
            woodGrainStrength = 0.08f,
        )
    }
    if (theme == BoardMaterialTheme.GLASS) {
        val isChess = kind == BoardGameKind.CHESS
        val primaryGlass = if (isChess) {
            lerp(scheme.surfaceContainerLowest, scheme.primaryContainer, if (isDark) 0.20f else 0.22f)
        } else {
            // 严格沿用当前主题色相，配合 GL 饱和度补偿避免浅色背景下发灰发白
            lerp(scheme.surfaceContainerLow, scheme.primaryContainer, if (isDark) 0.56f else 0.68f)
        }
        val secondaryGlass = if (isChess) {
            lerp(scheme.primaryContainer, scheme.primary, if (isDark) 0.38f else 0.30f)
        } else {
            lerp(scheme.surfaceContainer, scheme.secondaryContainer, if (isDark) 0.52f else 0.62f)
        }
        return BoardPalette(
            surfacePrimary = primaryGlass,
            surfaceSecondary = secondaryGlass,
            frameOuter = lerp(scheme.surfaceContainerHigh, scheme.primary, if (isDark) 0.30f else 0.24f),
            frameInnerBevel = if (isDark) lerp(Color.White, scheme.primaryContainer, 0.35f) else Color.White,
            gridLine = scheme.onSurface.copy(alpha = if (isDark) 0.82f else 0.76f),
            gridAccent = scheme.primary,
            coordInk = scheme.onSurface.copy(alpha = if (isDark) 0.76f else 0.72f),
            pieceLightFill = if (isDark) Color(0xFFF0ECE4) else Color(0xFFFEFDFB),
            pieceLightEdge = lerp(scheme.outlineVariant, Color(0xFF9C958B), 0.55f),
            pieceDarkFill = Color(0xFF1E2126),
            pieceDarkEdge = Color(0xFF474C55),
            redPieceInk = if (isDark) Color(0xFFE8483E) else Color(0xFFC42820),
            blackPieceInk = Color(0xFF1A222A),
            lastMoveAccent = scheme.primary,
            selectionAccent = scheme.tertiary,
            checkAccent = Color(0xFFC9382F),
            isTranslucentGlass = true,
            woodGrainStrength = 0.0f,
        )
    }
    if (theme == BoardMaterialTheme.SLATE) {
        return BoardPalette(
            surfacePrimary = if (isDark) Color(0xFF272B32) else Color(0xFF39404A),
            surfaceSecondary = if (isDark) Color(0xFF1B1E24) else Color(0xFF262B33),
            frameOuter = Color(0xFF1A1D22),
            frameInnerBevel = Color(0xFF565E6B),
            gridLine = Color(0xFFC5BDAF).copy(alpha = 0.62f),
            gridAccent = Color(0xFFD9B878),
            coordInk = Color(0xFFB5AEA2),
            pieceLightFill = Color(0xFFF2ECE0),
            pieceLightEdge = Color(0xFFB5AA96),
            pieceDarkFill = Color(0xFF16191D),
            pieceDarkEdge = Color(0xFF4B535E),
            redPieceInk = Color(0xFFD6453A),
            blackPieceInk = Color(0xFF1F2A33),
            lastMoveAccent = Color(0xFFE0B45C),
            selectionAccent = Color(0xFF5CB88A),
            checkAccent = Color(0xFFE04B40),
            isTranslucentGlass = false,
            woodGrainStrength = 0.14f,
        )
    }
    if (theme == BoardMaterialTheme.PAPER) {
        return BoardPalette(
            surfacePrimary = if (isDark) Color(0xFF3A3631) else Color(0xFFF4EFE4),
            surfaceSecondary = if (isDark) Color(0xFF2D2925) else Color(0xFFDCD3C2),
            frameOuter = if (isDark) Color(0xFF282420) else Color(0xFFD6CCBA),
            frameInnerBevel = if (isDark) Color(0xFF595249) else Color(0xFFB4A894),
            gridLine = if (isDark) Color(0xFFD2C8B8).copy(alpha = 0.58f) else Color(0xFF494138).copy(alpha = 0.72f),
            gridAccent = if (isDark) Color(0xFFD4AC6E) else Color(0xFF7B5A38),
            coordInk = if (isDark) Color(0xFFB3A99A) else Color(0xFF6B6054),
            pieceLightFill = Color(0xFFFAF6EE),
            pieceLightEdge = Color(0xFFB3A795),
            pieceDarkFill = Color(0xFF222427),
            pieceDarkEdge = Color(0xFF494E54),
            redPieceInk = Color(0xFFB62F28),
            blackPieceInk = Color(0xFF222A30),
            lastMoveAccent = Color(0xFFC48E3A),
            selectionAccent = Color(0xFF367D59),
            checkAccent = Color(0xFFC9322B),
            isTranslucentGlass = false,
            woodGrainStrength = 0.10f,
        )
    }

    // CRAFT: Each game gets its own signature museum-grade cultural palette
    return when (kind) {
        BoardGameKind.XIANGQI -> BoardPalette(
            // 金丝楠 · 宋刻 (Warm aged huanghuali / golden nanmu)
            surfacePrimary = if (isDark) Color(0xFF4A3A2B) else Color(0xFFEAD7B7),
            surfaceSecondary = if (isDark) Color(0xFF3D2F22) else Color(0xFFDEC59E),
            frameOuter = if (isDark) Color(0xFF2D2118) else Color(0xFF9C764D),
            frameInnerBevel = if (isDark) Color(0xFF6E5740) else Color(0xFFC8A575),
            gridLine = if (isDark) Color(0xFFE6D3B3).copy(alpha = 0.65f) else Color(0xFF4D341F).copy(alpha = 0.80f),
            gridAccent = Color(0xFFC08A3E),
            coordInk = if (isDark) Color(0xFFC7B293) else Color(0xFF6B4E33),
            pieceLightFill = if (isDark) Color(0xFFF0E4CE) else Color(0xFFF8EEDB),
            pieceLightEdge = Color(0xFFBFA278),
            pieceDarkFill = Color(0xFF22201E),
            pieceDarkEdge = Color(0xFF544B42),
            redPieceInk = Color(0xFFB32922),
            blackPieceInk = Color(0xFF1E2B33),
            lastMoveAccent = Color(0xFFD29A3A),
            selectionAccent = Color(0xFF2F7D57),
            checkAccent = Color(0xFFC83228),
            isTranslucentGlass = false,
            woodGrainStrength = 0.34f,
        )

        BoardGameKind.CHESS -> BoardPalette(
            // 胡桃木 · Staunton (Warm maple light + satin walnut dark)
            surfacePrimary = if (isDark) Color(0xFFC8BA9F) else Color(0xFFF0E3CC),
            surfaceSecondary = if (isDark) Color(0xFF664F3C) else Color(0xFF916E4F),
            frameOuter = if (isDark) Color(0xFF2A2018) else Color(0xFF5D432E),
            frameInnerBevel = if (isDark) Color(0xFF8C7259) else Color(0xFFB99570),
            gridLine = Color(0xFF3F2D1E).copy(alpha = 0.45f),
            gridAccent = Color(0xFFC89643),
            coordInk = if (isDark) Color(0xFFE2D3BC) else Color(0xFFF4E9D6),
            pieceLightFill = Color(0xFFFAF4E8),
            pieceLightEdge = Color(0xFF4B3A2C),
            pieceDarkFill = Color(0xFF231F1D),
            pieceDarkEdge = Color(0xFF5A4E45),
            redPieceInk = Color(0xFFB62F28),
            blackPieceInk = Color(0xFF1F1D1B),
            lastMoveAccent = Color(0xFFD9A338),
            selectionAccent = Color(0xFF3B8C5E),
            checkAccent = Color(0xFFD1342C),
            isTranslucentGlass = false,
            woodGrainStrength = 0.30f,
        )

        BoardGameKind.WEIQI -> BoardPalette(
            // 本榧木 · 云子蛤石 (Authentic warm Kaya wood goban)
            surfacePrimary = if (isDark) Color(0xFF564229) else Color(0xFFE3BE82),
            surfaceSecondary = if (isDark) Color(0xFF473620) else Color(0xFFD6AE6E),
            frameOuter = if (isDark) Color(0xFF2F2315) else Color(0xFF8E6738),
            frameInnerBevel = if (isDark) Color(0xFF7B603C) else Color(0xFFC49959),
            gridLine = if (isDark) Color(0xFFEBD9B7).copy(alpha = 0.56f) else Color(0xFF332312).copy(alpha = 0.82f),
            gridAccent = Color(0xFFC99238),
            coordInk = if (isDark) Color(0xFFD2BE9B) else Color(0xFF573E23),
            pieceLightFill = Color(0xFFF9F6EE),
            pieceLightEdge = Color(0xFFC4BBA9),
            pieceDarkFill = Color(0xFF181B1D),
            pieceDarkEdge = Color(0xFF3A4544),
            redPieceInk = Color(0xFFB32922),
            blackPieceInk = Color(0xFF1A1E20),
            lastMoveAccent = Color(0xFFD49A3A),
            selectionAccent = Color(0xFF33805A),
            checkAccent = Color(0xFFC83228),
            isTranslucentGlass = false,
            woodGrainStrength = 0.38f,
        )

        BoardGameKind.GOMOKU -> BoardPalette(
            // 竹韵青岚 · 现代连珠 (Clean pale bamboo / modern hinoki, visibly distinct from Weiqi)
            surfacePrimary = if (isDark) Color(0xFF3E4037) else Color(0xFFECE3CF),
            surfaceSecondary = if (isDark) Color(0xFF33352D) else Color(0xFFE1D6BE),
            frameOuter = if (isDark) Color(0xFF242620) else Color(0xFF948A73),
            frameInnerBevel = if (isDark) Color(0xFF5E6152) else Color(0xFFC2B79E),
            gridLine = if (isDark) Color(0xFFD8D4C5).copy(alpha = 0.58f) else Color(0xFF464238).copy(alpha = 0.72f),
            gridAccent = Color(0xFFBF9243),
            coordInk = if (isDark) Color(0xFFB8B4A6) else Color(0xFF696354),
            pieceLightFill = Color(0xFFFBFAF6),
            pieceLightEdge = Color(0xFFB8B2A6),
            pieceDarkFill = Color(0xFF1A1D21),
            pieceDarkEdge = Color(0xFF434A54),
            redPieceInk = Color(0xFFB32922),
            blackPieceInk = Color(0xFF1C2026),
            lastMoveAccent = Color(0xFFD69E3B),
            selectionAccent = Color(0xFF2D7F68),
            checkAccent = Color(0xFFC83228),
            isTranslucentGlass = false,
            woodGrainStrength = 0.24f,
        )
    }
}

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

package com.wanbaohe.game2048.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.unit.dp
import com.wanbaohe.engine.android.tilestage.GlTileImpulseEvent
import com.wanbaohe.engine.android.tilestage.GlTileParticleBurst
import com.wanbaohe.engine.android.tilestage.GlTileRippleEvent
import com.wanbaohe.engine.android.tilestage.GlTileSpec
import com.wanbaohe.engine.android.tilestage.GlTileStage
import com.wanbaohe.engine.android.tilestage.GlTileStageConfig
import com.wanbaohe.engine.android.tilestage.GlTileStagePalette
import com.wanbaohe.engine.android.tilestage.TileEaseMode
import com.wanbaohe.engine.android.tilestage.TileStageViewMode
import com.wanbaohe.engine.android.tilestage.bakeTextGlyphAtlas
import com.wanbaohe.game2048.component.Direction
import com.wanbaohe.game2048.component.Game2048UiState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private val GLYPH_STRINGS = listOf(
    "2", "4", "8", "16", "32", "64", "128", "256",
    "512", "1024", "2048", "4096", "8192", "16384", "32768", "65536",
)

private data class TileMaterial(
    val fill: Color,
    val accent: Color,
    val ink: Color,
)

private fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
}

private fun ensureLegibleInk(bg: Color, preferred: Color): Color {
    if (contrastRatio(bg, preferred) >= 4.8f) return preferred
    val darkInk = Color(0xFF141218)
    val whiteInk = Color(0xFFFFFFFF)
    val target = if (contrastRatio(bg, darkInk) >= contrastRatio(bg, whiteInk)) darkInk else whiteInk
    for (step in 1..10) {
        val candidate = lerp(preferred, target, step / 10f)
        if (contrastRatio(bg, candidate) >= 4.8f) return candidate
    }
    return target
}

private fun buildTileMaterials(cs: ColorScheme, isGlassTheme: Boolean): List<TileMaterial> {
    val isDark = cs.surface.luminance() < 0.5f
    val raw = listOf(
        // Clean 3-container progression: primaryContainer -> secondaryContainer -> tertiaryContainer -> vibrant blends
        Triple(cs.primaryContainer, cs.primary, cs.onPrimaryContainer),
        Triple(cs.secondaryContainer, cs.secondary, cs.onSecondaryContainer),
        Triple(cs.tertiaryContainer, cs.tertiary, cs.onTertiaryContainer),
        Triple(lerp(cs.primaryContainer, cs.secondaryContainer, 0.5f), cs.secondary, cs.onSecondaryContainer),
        Triple(lerp(cs.secondaryContainer, cs.tertiaryContainer, 0.5f), cs.tertiary, cs.onTertiaryContainer),
        Triple(lerp(cs.tertiaryContainer, cs.primaryContainer, 0.5f), cs.primary, cs.onPrimaryContainer),
        Triple(lerp(cs.primaryContainer, cs.primary, 0.24f), cs.primary, cs.onPrimaryContainer),
        Triple(lerp(cs.secondaryContainer, cs.secondary, 0.28f), cs.secondary, cs.onSecondaryContainer),
        Triple(lerp(cs.tertiaryContainer, cs.tertiary, 0.30f), cs.tertiary, cs.onTertiaryContainer),
        Triple(lerp(cs.primaryContainer, cs.primary, 0.55f), cs.tertiary, cs.onPrimary),
        Triple(cs.primary, cs.tertiary, cs.onPrimary),
        Triple(lerp(cs.primary, cs.tertiary, 0.45f), cs.tertiary, cs.onTertiary),
        Triple(cs.tertiary, cs.primary, cs.onTertiary),
        Triple(lerp(cs.tertiary, cs.error, 0.45f), cs.error, cs.onError),
        Triple(lerp(cs.tertiary, cs.error, 0.78f), cs.tertiary, cs.onError),
        Triple(cs.error, cs.tertiary, cs.onError),
    )
    return raw.mapIndexed { idx, (fill, accent, ink) ->
        // Translucent crystal top alpha target: 0.35..0.45 (side walls auto-boosted to 0.50..0.64 in shader)
        val minAlpha = if (isDark) 0.35f else 0.37f
        val maxAlpha = if (isDark) 0.44f else 0.46f
        val glassAlpha = if (isGlassTheme) {
            minAlpha + (idx / 11f).coerceIn(0f, 1f) * (maxAlpha - minAlpha)
        } else {
            1f
        }
        val effectiveBg = if (isGlassTheme) lerp(cs.surface, fill, (glassAlpha * 1.25f).coerceIn(0f, 1f)) else fill
        TileMaterial(
            fill = fill.copy(alpha = glassAlpha),
            accent = accent,
            ink = ensureLegibleInk(effectiveBg, ink).copy(alpha = 0.98f),
        )
    }
}

private fun tileIndex(value: Int): Int {
    val safe = value.coerceAtLeast(2)
    return (30 - Integer.numberOfLeadingZeros(safe)).coerceIn(0, 15)
}

@Composable
fun GameBoard(
    state: Game2048UiState,
    onSwipe: (Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f
    // Always render the 3D crystal acrylic stage (matching Decision Wheel & Board Games' default crystal glass style)
    val isGlassTheme = true

    val atlas = remember {
        bakeTextGlyphAtlas(
            glyphs = GLYPH_STRINGS,
            cols = 4,
            rows = 4,
            atlasSizePx = 512,
        )
    }

    val materials = remember(colorScheme, isGlassTheme) { buildTileMaterials(colorScheme, isGlassTheme) }
    val currentMaterials by rememberUpdatedState(materials)

    val stagePalette = remember(colorScheme, isDarkTheme, isGlassTheme) {
        val trayGlass = lerp(
            colorScheme.surfaceContainerLow,
            colorScheme.primaryContainer,
            if (isDarkTheme) 0.54f else 0.68f,
        )
        val slotBase = if (isDarkTheme) {
            lerp(colorScheme.surfaceContainerHigh, colorScheme.primaryContainer, 0.32f)
        } else {
            lerp(colorScheme.surfaceContainerLow, colorScheme.secondaryContainer, 0.58f)
        }
        GlTileStagePalette(
            trayColor = trayGlass,
            trayBorderColor = if (isDarkTheme) colorScheme.primaryContainer else colorScheme.primary,
            slotColor = slotBase.copy(alpha = if (isDarkTheme) 0.44f else 0.48f),
            gridLineColor = Color.Transparent,
            accentColor = colorScheme.primary,
            isDarkTheme = isDarkTheme,
            isGlassTheme = isGlassTheme,
        )
    }

    val tiltRad by animateFloatAsState(
        targetValue = state.viewMode.tiltRad,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "boardCameraTilt",
    )

    val stageConfig = GlTileStageConfig(
        cols = state.boardSize,
        rows = state.boardSize,
        boardAspect = 1f,
        tiltRad = tiltRad,
        yawRad = 0f,
        trayPadding = 0.022f,
        trayCornerRadius = 0.065f,
        trayStyle = 0,
    )

    val glTiles: List<GlTileSpec> = remember(state.tiles, state.boardSize, materials, isGlassTheme) {
        val n = state.boardSize.coerceAtLeast(1)
        val size = 0.85f / n
        val mergedTargets = state.tiles.filter { it.isMerged }.map { it.toRow to it.toCol }.toSet()
        // Height smoothly extrudes via depthFactor in kTileVert across 2D -> 2.5D -> 3D
        val elevScale = 1.32f

        state.tiles.map { item ->
            val fromU = (item.fromCol + 0.5f) / n
            val fromV = (item.fromRow + 0.5f) / n
            val toU = (item.toCol + 0.5f) / n
            val toV = (item.toRow + 0.5f) / n
            val idx = tileIndex(item.value)
            val mat = materials[idx]
            val tier = (idx + 1).coerceAtLeast(1)
            val tierFrac = (idx / 11f).coerceIn(0f, 1f)
            val restElev = (0.042f + tierFrac * 0.022f) * elevScale
            val baseSpec = if (isGlassTheme) (0.62f + tierFrac * 0.18f) else 0.44f

            when {
                item.isMerged -> GlTileSpec(
                    fromU = fromU,
                    fromV = fromV,
                    toU = toU,
                    toV = toV,
                    sizeU = size,
                    sizeV = size,
                    fromElevation = restElev + 0.022f,
                    toElevation = restElev + 0.005f,
                    fromScale = 0.88f,
                    toScale = 1.0f,
                    cornerRadius = 0.16f,
                    glow = (tier / 11f).coerceIn(0.16f, 0.92f),
                    specular = (baseSpec + 0.10f).coerceAtMost(0.88f),
                    glyphIndex = idx,
                    durationSeconds = 0.20f,
                    easeMode = TileEaseMode.SpringPop,
                    fillColor = mat.fill,
                    accentColor = mat.accent,
                    glyphTint = mat.ink,
                )

                item.isSpawned -> GlTileSpec(
                    fromU = toU,
                    fromV = toV,
                    toU = toU,
                    toV = toV,
                    sizeU = size,
                    sizeV = size,
                    fromElevation = restElev + 0.010f,
                    toElevation = restElev,
                    fromScale = 0.15f,
                    toScale = 1.0f,
                    cornerRadius = 0.16f,
                    glow = 0f,
                    specular = baseSpec,
                    glyphIndex = idx,
                    delaySeconds = 0.08f,
                    durationSeconds = 0.16f,
                    easeMode = TileEaseMode.SpringPop,
                    fillColor = mat.fill,
                    accentColor = mat.accent,
                    glyphTint = mat.ink,
                )

                else -> {
                    val isAbsorbedIntoMerge = (item.toRow to item.toCol) in mergedTargets
                    GlTileSpec(
                        fromU = fromU,
                        fromV = fromV,
                        toU = toU,
                        toV = toV,
                        sizeU = size,
                        sizeV = size,
                        fromElevation = restElev,
                        toElevation = if (isAbsorbedIntoMerge) restElev - 0.008f else restElev,
                        fromScale = 1.0f,
                        toScale = if (isAbsorbedIntoMerge) 0.72f else 1.0f,
                        cornerRadius = 0.16f,
                        glow = if (idx >= 6) 0.10f else 0f,
                        specular = baseSpec,
                        glyphIndex = idx,
                        durationSeconds = 0.135f,
                        easeMode = TileEaseMode.EaseOut,
                        fillColor = mat.fill,
                        accentColor = mat.accent,
                        glyphTint = mat.ink,
                    )
                }
            }
        }
    }

    var rippleEvent by remember { mutableStateOf<GlTileRippleEvent?>(null) }
    var particleBurst by remember { mutableStateOf<GlTileParticleBurst?>(null) }
    var impulseEvent by remember { mutableStateOf<GlTileImpulseEvent?>(null) }

    LaunchedEffect(state.moveSeq) {
        val direction = state.lastDirection
        if (state.moveSeq == 0 || direction == null) return@LaunchedEffect

        val (tiltX, tiltZ) = when (direction) {
            Direction.Up -> 0.055f to 0f
            Direction.Down -> -0.055f to 0f
            Direction.Left -> 0f to 0.055f
            Direction.Right -> 0f to -0.055f
        }
        impulseEvent = GlTileImpulseEvent(
            seq = state.moveSeq,
            tiltX = tiltX,
            tiltZ = tiltZ,
        )

        if (state.highestMergedValue > 0 && state.mergedCoords.isNotEmpty()) {
            val n = state.boardSize.coerceAtLeast(1)
            val coord = state.mergedCoords.firstOrNull { (r, c) ->
                state.grid.getOrNull(r)?.getOrNull(c) == state.highestMergedValue
            } ?: state.mergedCoords.last()
            val u = (coord.second + 0.5f) / n
            val v = (coord.first + 0.5f) / n
            val idx = tileIndex(state.highestMergedValue)
            val accent = currentMaterials[idx].accent

            rippleEvent = GlTileRippleEvent(
                seq = state.moveSeq,
                u = u,
                v = v,
                maxRadius = if (state.highestMergedValue >= 2048) 1.35f else 0.62f,
                color = accent,
            )

            if (state.highestMergedValue >= 64) {
                val isCelebration = state.highestMergedValue >= 2048
                particleBurst = GlTileParticleBurst(
                    seq = state.moveSeq,
                    u = u,
                    v = v,
                    elevation = 0.06f,
                    speed = if (isCelebration) 2.1f else 1.2f,
                    size = if (isCelebration) 14f else 10f,
                    count = if (isCelebration) 44 else (14 + idx * 2).coerceIn(16, 36),
                    color = accent,
                )
            }
        }
    }

    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 32.dp.toPx() } }
    val currentOnSwipe by rememberUpdatedState(onSwipe)

    SoundEffectOnInteraction(enabled = false) {
        GlTileStage(
            config = stageConfig,
            palette = stagePalette,
            tiles = glTiles,
            atlas = atlas,
            rippleEvent = rippleEvent,
            particleBurst = particleBurst,
            impulseEvent = impulseEvent,
            modifier = modifier
                .aspectRatio(1f)
                .systemGestureExclusion()
                .pointerInput(swipeThresholdPx) {
                    var accumX = 0f
                    var accumY = 0f
                    var fired = false
                    detectDragGestures(
                        onDragStart = {
                            accumX = 0f
                            accumY = 0f
                            fired = false
                        },
                        onDrag = { change, dragAmount ->
                            if (!fired) {
                                accumX += dragAmount.x
                                accumY += dragAmount.y
                                if (max(abs(accumX), abs(accumY)) >= swipeThresholdPx) {
                                    val direction = if (abs(accumX) > abs(accumY)) {
                                        if (accumX > 0f) Direction.Right else Direction.Left
                                    } else {
                                        if (accumY > 0f) Direction.Down else Direction.Up
                                    }
                                    fired = true
                                    currentOnSwipe(direction)
                                }
                            }
                            change.consume()
                        },
                        onDragEnd = {
                            accumX = 0f
                            accumY = 0f
                            fired = false
                        },
                        onDragCancel = {
                            accumX = 0f
                            accumY = 0f
                            fired = false
                        },
                    )
                },
        )
    }
}

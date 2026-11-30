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

package com.wanbaohe.gradientmaker.presentation.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import kotlin.random.Random

@Immutable
internal data class GradientPreset(
    val id: String,
    val colors: List<Color>,
    val angle: Float = 45f,
)

@Immutable
internal data class AspectRatioPreset(
    val id: String,
    val label: String,
    val size: IntegerSize,
)

internal val StandardGradientPresets: List<GradientPreset> = listOf(
    GradientPreset("aurora", listOf(Color(0xFF0EA5E9), Color(0xFF6366F1), Color(0xFFA855F7)), 45f),
    GradientPreset("sunset", listOf(Color(0xFFFF6B6B), Color(0xFFFF8E53), Color(0xFFFFD166)), 35f),
    GradientPreset("mint", listOf(Color(0xFF10B981), Color(0xFF06B6D4), Color(0xFF3B82F6)), 135f),
    GradientPreset("peach", listOf(Color(0xFFFDA4AF), Color(0xFFFDBA74), Color(0xFFFDE68A)), 60f),
    GradientPreset("midnight", listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF4F46E5)), 120f),
    GradientPreset("rose", listOf(Color(0xFFEC4899), Color(0xFFF43F5E), Color(0xFFFB923C)), 45f),
    GradientPreset("forest", listOf(Color(0xFF064E3B), Color(0xFF059669), Color(0xFF6EE7B7)), 150f),
    GradientPreset("lavender", listOf(Color(0xFFC4B5FD), Color(0xFFE879F9), Color(0xFF818CF8)), 30f),
    GradientPreset("ocean", listOf(Color(0xFF0284C7), Color(0xFF2DD4BF), Color(0xFF99F6E4)), 90f),
    GradientPreset("amber", listOf(Color(0xFF78350F), Color(0xFFD97706), Color(0xFFFDE047)), 40f),
)

internal val MeshGradientPresets: List<GradientPreset> = listOf(
    GradientPreset(
        "mesh_dream",
        listOf(
            Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFF38BDF8),
            Color(0xFF8B5CF6), Color(0xFFF472B6), Color(0xFF22D3EE),
            Color(0xFF3B82F6), Color(0xFFA78BFA), Color(0xFF34D399),
        ),
    ),
    GradientPreset(
        "mesh_sunset",
        listOf(
            Color(0xFFFB7185), Color(0xFFFB923C), Color(0xFFFACC15),
            Color(0xFFF43F5E), Color(0xFFF97316), Color(0xFFFDE047),
            Color(0xFFBE123C), Color(0xFFEA580C), Color(0xFFFDBA74),
        ),
    ),
    GradientPreset(
        "mesh_aurora",
        listOf(
            Color(0xFF0F172A), Color(0xFF0D9488), Color(0xFF38BDF8),
            Color(0xFF1E293B), Color(0xFF10B981), Color(0xFF6366F1),
            Color(0xFF020617), Color(0xFF0284C7), Color(0xFFA855F7),
        ),
    ),
    GradientPreset(
        "mesh_pastel",
        listOf(
            Color(0xFFFBCFE8), Color(0xFFDDD6FE), Color(0xFFBAE6FD),
            Color(0xFFFDE68A), Color(0xFFFECDD3), Color(0xFFA7F3D0),
            Color(0xFFE0E7FF), Color(0xFFFED7AA), Color(0xFFC7D2FE),
        ),
    ),
    GradientPreset(
        "mesh_cyber",
        listOf(
            Color(0xFF312E81), Color(0xFFDB2777), Color(0xFF06B6D4),
            Color(0xFF4C1D95), Color(0xFF9333EA), Color(0xFF2563EB),
            Color(0xFF1E1B4B), Color(0xFF7C3AED), Color(0xFF0891B2),
        ),
    ),
    GradientPreset(
        "mesh_citrus",
        listOf(
            Color(0xFF84CC16), Color(0xFFFACC15), Color(0xFFFB923C),
            Color(0xFF22C55E), Color(0xFFA3E635), Color(0xFFFDE047),
            Color(0xFF10B981), Color(0xFF4ADE80), Color(0xFFFDBA74),
        ),
    ),
)

internal val QuickColorSwatches: List<Color> = listOf(
    Color(0xFFFFFFFF),
    Color(0xFF0F172A),
    Color(0xFFEF4444),
    Color(0xFFF97316),
    Color(0xFFF59E0B),
    Color(0xFFEAB308),
    Color(0xFF22C55E),
    Color(0xFF14B8A6),
    Color(0xFF06B6D4),
    Color(0xFF3B82F6),
    Color(0xFF6366F1),
    Color(0xFF8B5CF6),
    Color(0xFFA855F7),
    Color(0xFFEC4899),
    Color(0xFFF43F5E),
)

internal val CanvasAspectRatioPresets: List<AspectRatioPreset> = listOf(
    AspectRatioPreset("1_1", "1:1", IntegerSize(1080, 1080)),
    AspectRatioPreset("3_4", "3:4", IntegerSize(1080, 1440)),
    AspectRatioPreset("9_16", "9:16", IntegerSize(1080, 1920)),
    AspectRatioPreset("16_9", "16:9", IntegerSize(1920, 1080)),
)

internal fun generateRandomPalette(count: Int): List<Color> {
    val baseHue = Random.nextFloat() * 360f
    val hueStep = 28f + Random.nextFloat() * 42f
    return List(count.coerceAtLeast(2)) { i ->
        val hue = (baseHue + i * hueStep) % 360f
        val sat = 0.62f + Random.nextFloat() * 0.28f
        val light = 0.48f + (i % 3) * 0.08f
        Color.hsl(hue, sat.coerceIn(0f, 1f), light.coerceIn(0.25f, 0.82f))
    }
}

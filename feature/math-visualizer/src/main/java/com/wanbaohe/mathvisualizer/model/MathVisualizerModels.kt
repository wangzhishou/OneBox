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

package com.wanbaohe.mathvisualizer.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

enum class MathVisualizerPage {
    GALLERY,
    STAGE,
}

enum class MathCategory {
    PLANE_CURVE,
    SPACE_CURVE,
    SPACE_SURFACE,
}

enum class PresetFilter {
    ALL,
    PLANE,
    SPACE_CURVE,
    SPACE_SURFACE,
}

enum class PlaneCurveKind(val specCode: String) {
    EXPLICIT("EXPLICIT"),
    PARAMETRIC("PARAM"),
    POLAR("POLAR"),
    IMPLICIT("IMPLICIT"),
}

enum class SurfaceRenderStyle(val code: Int) {
    AURORA(0),
    HOLOGRAM(1),
    WIREFRAME(2),
}

@Immutable
data class PlaneFunctionItem(
    val id: String,
    val kind: PlaneCurveKind,
    val expr1: String,
    val expr2: String = "",
    val tMin: Float = 0f,
    val tMax: Float = 6.2831855f,
    val colorIndex: Int = 0,
    val enabled: Boolean = true,
) {
    fun displayFormula(): String = when (kind) {
        PlaneCurveKind.EXPLICIT -> "y = $expr1"
        PlaneCurveKind.PARAMETRIC -> "x = $expr1,  y = $expr2"
        PlaneCurveKind.POLAR -> "r = $expr1"
        PlaneCurveKind.IMPLICIT -> "$expr1 = 0"
    }
}

@Immutable
data class SpaceCurveSpec(
    val exprX: String,
    val exprY: String,
    val exprZ: String,
    val tMin: Float = 0f,
    val tMax: Float = 12.566371f,
    val samples: Int = 340,
    val radius: Float = 0.056f,
) {
    fun displayFormula(): String = "x = $exprX\ny = $exprY\nz = $exprZ"
}

@Immutable
data class SpaceSurfaceSpec(
    val isExplicit: Boolean = false,
    val exprX: String = "",
    val exprY: String = "",
    val exprZ: String,
    val uMin: Float = 0f,
    val uMax: Float = 6.2831855f,
    val vMin: Float = 0f,
    val vMax: Float = 6.2831855f,
    val segU: Int = 64,
    val segV: Int = 64,
    val gridDensityU: Float = 24f,
    val gridDensityV: Float = 24f,
) {
    fun displayFormula(): String = if (isExplicit) {
        "z = $exprZ"
    } else {
        "x = $exprX\ny = $exprY\nz = $exprZ"
    }
}

@Immutable
data class MathPreset(
    val id: String,
    val category: MathCategory,
    @param:StringRes val nameRes: Int,
    @param:StringRes val descRes: Int,
    val formulaLines: List<String>,
    val domainNote: String,
    val paramA: Float = 1f,
    val paramAMin: Float = 0.2f,
    val paramAMax: Float = 3f,
    val hasParamA: Boolean = true,
    val paramB: Float = 1f,
    val paramBMin: Float = 0.2f,
    val paramBMax: Float = 4f,
    val hasParamB: Boolean = false,
    val defaultView2DExtent: Float = 4.5f,
    val planeFunctions: List<PlaneFunctionItem> = emptyList(),
    val spaceCurve: SpaceCurveSpec? = null,
    val spaceSurface: SpaceSurfaceSpec? = null,
)

@Immutable
data class AxisOverlayState(
    val is3D: Boolean = true,
    val minX: Float = -5f,
    val maxX: Float = 5f,
    val minY: Float = -5f,
    val maxY: Float = 5f,
    val gridStep2D: Float = 1f,
    val xEndNormX: Float = -2f,
    val xEndNormY: Float = -2f,
    val yEndNormX: Float = -2f,
    val yEndNormY: Float = -2f,
    val zEndNormX: Float = -2f,
    val zEndNormY: Float = -2f,
)

@Immutable
data class MathThemeColors(
    val bgColor: Int,
    val surfaceColor: Int,
    val primaryColor: Int,
    val secondaryColor: Int,
    val tertiaryColor: Int,
    val gridColor: Int,
    val axisColor: Int,
    val curveColors: IntArray,
    val isDark: Boolean,
)

@Immutable
data class MathVisualizerUiState(
    val currentPage: MathVisualizerPage = MathVisualizerPage.GALLERY,
    val galleryFilter: PresetFilter = PresetFilter.ALL,
    val category: MathCategory = MathCategory.SPACE_SURFACE,
    val activePresetId: String = "torus",
    @param:StringRes val activeNameRes: Int = 0,
    val customTitle: String? = null,
    val planeFunctions: List<PlaneFunctionItem> = emptyList(),
    val spaceCurve: SpaceCurveSpec? = null,
    val spaceSurface: SpaceSurfaceSpec? = null,
    val paramA: Float = 1f,
    val paramAMin: Float = 0.35f,
    val paramAMax: Float = 1.8f,
    val hasParamA: Boolean = true,
    val paramB: Float = 1f,
    val paramBMin: Float = 0.2f,
    val paramBMax: Float = 4f,
    val hasParamB: Boolean = false,
    val view2DExtent: Float = 4.2f,
    val surfaceStyle: SurfaceRenderStyle = SurfaceRenderStyle.AURORA,
    val showGrid: Boolean = true,
    val showAxes: Boolean = true,
    val autoRotate: Boolean = true,
    val animateParam: Boolean = false,
    val panelExpanded: Boolean = false,
    val showFormulaSheet: Boolean = false,
    val editingPlaneId: String? = null,
    val compileErrorMask: Int = 0,
    val axisOverlay: AxisOverlayState = AxisOverlayState(),
)

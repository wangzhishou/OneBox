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

package com.wanbaohe.mathvisualizer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.mathvisualizer.R
import com.wanbaohe.mathvisualizer.model.MathCategory
import com.wanbaohe.mathvisualizer.model.PlaneCurveKind
import com.wanbaohe.mathvisualizer.model.PlaneFunctionItem
import com.wanbaohe.mathvisualizer.model.SpaceCurveSpec
import com.wanbaohe.mathvisualizer.model.SpaceSurfaceSpec

private val QUICK_TOKENS = listOf(
    "sin(", "cos(", "tan(", "sinh(", "cosh(", "exp(", "sqrt(", "abs(",
    "^2", "^", "π", "a", "b", "x", "y", "t", "u", "v", "θ", "(", ")",
)

/**
 * 自定义函数公式编辑抽屉（基于现代 TextFieldState，支持 2D 四种形式与 3D 曲线/曲面）。
 */
@Composable
fun FormulaEditorSheet(
    visible: Boolean,
    category: MathCategory,
    editingPlane: PlaneFunctionItem?,
    currentSpaceCurve: SpaceCurveSpec?,
    currentSpaceSurface: SpaceSurfaceSpec?,
    onDismiss: () -> Unit,
    onSavePlane: (String?, PlaneCurveKind, String, String, Float, Float) -> Unit,
    onSaveSpaceCurve: (String, String, String, Float, Float) -> Unit,
    onSaveSpaceSurface: (Boolean, String, String, String, Float, Float, Float, Float) -> Unit,
) {
    if (!visible) return

    var planeKind by remember(editingPlane?.id, visible) {
        mutableStateOf(editingPlane?.kind ?: PlaneCurveKind.EXPLICIT)
    }
    var surfaceExplicit by remember(currentSpaceSurface, visible) {
        mutableStateOf(currentSpaceSurface?.isExplicit ?: false)
    }

    val field1 = rememberTextFieldState(
        initialText = when (category) {
            MathCategory.PLANE_CURVE -> editingPlane?.expr1 ?: "a * sin(x)"
            MathCategory.SPACE_CURVE -> currentSpaceCurve?.exprX ?: "(2 + cos(3*t)) * cos(2*t)"
            MathCategory.SPACE_SURFACE -> currentSpaceSurface?.exprX ?: "(2 + 0.68 * a * cos(v)) * cos(u)"
        }
    )
    val field2 = rememberTextFieldState(
        initialText = when (category) {
            MathCategory.PLANE_CURVE -> editingPlane?.expr2 ?: "cos(t)"
            MathCategory.SPACE_CURVE -> currentSpaceCurve?.exprY ?: "(2 + cos(3*t)) * sin(2*t)"
            MathCategory.SPACE_SURFACE -> currentSpaceSurface?.exprY ?: "(2 + 0.68 * a * cos(v)) * sin(u)"
        }
    )
    val field3 = rememberTextFieldState(
        initialText = when (category) {
            MathCategory.PLANE_CURVE -> ""
            MathCategory.SPACE_CURVE -> currentSpaceCurve?.exprZ ?: "a * sin(3*t)"
            MathCategory.SPACE_SURFACE -> currentSpaceSurface?.exprZ ?: "0.68 * a * sin(v)"
        }
    )

    var activeFieldIndex by remember { mutableIntStateOf(0) }

    fun activeState(): TextFieldState = when (activeFieldIndex) {
        1 -> field2
        2 -> field3
        else -> field1
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        title = stringResource(
            if (editingPlane == null && category == MathCategory.PLANE_CURVE) {
                R.string.math_add_function
            } else {
                R.string.math_edit_formula
            }
        ),
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (category) {
                    MathCategory.PLANE_CURVE -> {
                        GlassSegmentedButtonRow(
                            options = PlaneCurveKind.entries,
                            selectedOption = planeKind,
                            onOptionSelected = { planeKind = it },
                            modifier = Modifier.fillMaxWidth(),
                            rowStyle = GlassStyle.Thin,
                            selectedStyle = GlassStyle.Medium,
                            rowBorderWidth = 0.dp,
                            buttonBorderWidth = 0.dp,
                            label = { k ->
                                val res = when (k) {
                                    PlaneCurveKind.EXPLICIT -> R.string.math_kind_explicit
                                    PlaneCurveKind.PARAMETRIC -> R.string.math_kind_parametric
                                    PlaneCurveKind.POLAR -> R.string.math_kind_polar
                                    PlaneCurveKind.IMPLICIT -> R.string.math_kind_implicit
                                }
                                Text(
                                    text = stringResource(res),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )

                        val label1 = when (planeKind) {
                            PlaneCurveKind.EXPLICIT -> "y = f(x)"
                            PlaneCurveKind.PARAMETRIC -> "x(t)"
                            PlaneCurveKind.POLAR -> "r(θ)"
                            PlaneCurveKind.IMPLICIT -> "F(x, y) = 0"
                        }
                        FormulaField(
                            label = label1,
                            state = field1,
                            onFocused = { activeFieldIndex = 0 },
                        )
                        if (planeKind == PlaneCurveKind.PARAMETRIC) {
                            FormulaField(
                                label = "y(t)",
                                state = field2,
                                onFocused = { activeFieldIndex = 1 },
                            )
                        }
                    }

                    MathCategory.SPACE_CURVE -> {
                        FormulaField(label = "x(t)", state = field1, onFocused = { activeFieldIndex = 0 })
                        FormulaField(label = "y(t)", state = field2, onFocused = { activeFieldIndex = 1 })
                        FormulaField(label = "z(t)", state = field3, onFocused = { activeFieldIndex = 2 })
                    }

                    MathCategory.SPACE_SURFACE -> {
                        val surfaceModes = listOf(false, true)
                        GlassSegmentedButtonRow(
                            options = surfaceModes,
                            selectedOption = surfaceExplicit,
                            onOptionSelected = { surfaceExplicit = it },
                            modifier = Modifier.fillMaxWidth(),
                            rowStyle = GlassStyle.Thin,
                            selectedStyle = GlassStyle.Medium,
                            rowBorderWidth = 0.dp,
                            buttonBorderWidth = 0.dp,
                            label = { isExp ->
                                Text(
                                    text = stringResource(
                                        if (isExp) R.string.math_surface_explicit else R.string.math_surface_parametric
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            },
                        )
                        if (surfaceExplicit) {
                            FormulaField(label = "z = f(x, y)", state = field3, onFocused = { activeFieldIndex = 2 })
                        } else {
                            FormulaField(label = "x(u, v)", state = field1, onFocused = { activeFieldIndex = 0 })
                            FormulaField(label = "y(u, v)", state = field2, onFocused = { activeFieldIndex = 1 })
                            FormulaField(label = "z(u, v)", state = field3, onFocused = { activeFieldIndex = 2 })
                        }
                    }
                }

                // 快捷数学符号栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QUICK_TOKENS.forEach { token ->
                        val chipShape = RoundedCornerShape(10.dp)
                        GlassSurface(
                            modifier = Modifier
                                .clip(chipShape)
                                .clickable {
                                    val target = activeState()
                                    target.edit {
                                        insert(selection.end, token)
                                    }
                                },
                            style = GlassStyle.Thin,
                            shape = chipShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = token,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                GlassButton(
                    onClick = {
                        when (category) {
                            MathCategory.PLANE_CURVE -> onSavePlane(
                                editingPlane?.id,
                                planeKind,
                                field1.text.toString(),
                                field2.text.toString(),
                                editingPlane?.tMin ?: 0f,
                                editingPlane?.tMax ?: 6.2831855f,
                            )
                            MathCategory.SPACE_CURVE -> onSaveSpaceCurve(
                                field1.text.toString(),
                                field2.text.toString(),
                                field3.text.toString(),
                                currentSpaceCurve?.tMin ?: 0f,
                                currentSpaceCurve?.tMax ?: 6.2831855f,
                            )
                            MathCategory.SPACE_SURFACE -> onSaveSpaceSurface(
                                surfaceExplicit,
                                field1.text.toString(),
                                field2.text.toString(),
                                field3.text.toString(),
                                currentSpaceSurface?.uMin ?: if (surfaceExplicit) -3f else 0f,
                                currentSpaceSurface?.uMax ?: if (surfaceExplicit) 3f else 6.2831855f,
                                currentSpaceSurface?.vMin ?: if (surfaceExplicit) -3f else 0f,
                                currentSpaceSurface?.vMax ?: if (surfaceExplicit) 3f else 6.2831855f,
                            )
                        }
                    },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.math_apply_formula),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
        },
    )
}

@Composable
private fun FormulaField(
    label: String,
    state: TextFieldState,
    onFocused: () -> Unit,
) {
    GlassOutlinedTextField(
        state = state,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) onFocused() },
        lineLimits = TextFieldLineLimits.SingleLine,
        label = {
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
            )
        },
        style = GlassStyle.Regular,
    )
}

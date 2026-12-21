package com.wanbaohe.constellation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSend
import com.wanbaohe.constellation.R
import com.wanbaohe.constellation.model.ConstellationUiState
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface

private val OracleText = Color(0xFFF3F6FF)
private val OracleSubtle = Color(0xFFB8C6E8)
private val OracleGold = Color(0xFFFFD882)

/**
 * 半透明悬浮液态玻璃 AI 星语解读浮层：
 * 仅占据屏幕下半区，保持上方 3D 星空舞台全实时可见，方便用户直观看到 AI 反向控屏效果。
 */
@Composable
internal fun ConstellationAiOraclePanel(
    state: ConstellationUiState,
    onAsk: (String) -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inputState = rememberTextFieldState()
    val scrollState = rememberScrollState()

    LaunchedEffect(state.aiAnswer) {
        if (state.aiStreaming) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val quickPrompts = buildList {
        when {
            state.mode == ConstellationStageMode.SYNASTRY -> {
                add(stringResource(R.string.constellation_prompt_synastry_chemistry))
                add(stringResource(R.string.constellation_prompt_synastry_conflict))
                add(stringResource(R.string.constellation_prompt_synastry_advice))
            }
            state.skySystem == SkySystem.EASTERN_MANSIONS -> {
                add(stringResource(R.string.constellation_prompt_mansion_compare))
                add(stringResource(R.string.constellation_prompt_star_depth))
                add(stringResource(R.string.constellation_prompt_daily_energy))
            }
            else -> {
                add(stringResource(R.string.constellation_prompt_star_depth))
                add(stringResource(R.string.constellation_prompt_birth_sky))
                add(stringResource(R.string.constellation_prompt_daily_energy))
            }
        }
    }

    StarGlassPanel(
        style = GlassStyle.Thick,
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineAutoFix,
                        contentDescription = null,
                        tint = OracleGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.constellation_ai_oracle_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = OracleText,
                    )
                }
                GlassIconButton(
                    onClick = {
                        if (state.aiStreaming) onStop()
                        onClose()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.constellation_close),
                        tint = OracleText,
                    )
                }
            }

            // 场景化快捷星语芯片
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts, key = { it }) { prompt ->
                    StarGlassPanel(
                        style = GlassStyle.Thin,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !state.aiStreaming) { onAsk(prompt) },
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = OracleText,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 流式回答区域
            if (state.aiAnswer.isNotBlank() || state.aiStreaming || state.aiError != null) {
                StarGlassPanel(
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp, max = 210.dp),
                ) {
                    Column(modifier = Modifier.verticalScroll(scrollState)) {
                        when {
                            state.aiError != null -> Text(
                                text = state.aiError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            state.aiAnswer.isBlank() && state.aiStreaming -> Text(
                                text = stringResource(R.string.constellation_ai_thinking),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OracleSubtle,
                            )
                            else -> Text(
                                text = state.aiAnswer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OracleText,
                            )
                        }
                    }
                }
            }

            // 自由追问输入框（使用现代 TextFieldState API）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassOutlinedTextField(
                    state = inputState,
                    modifier = Modifier.weight(1f),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.constellation_ai_input_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = OracleSubtle,
                        )
                    },
                )
                GlassIconButton(
                    onClick = {
                        if (state.aiStreaming) {
                            onStop()
                        } else {
                            val q = inputState.text.toString().trim()
                            inputState.clearText()
                            onAsk(q)
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (state.aiStreaming) Icons.Outlined.LineClose else Icons.Outlined.LineSend,
                        contentDescription = stringResource(R.string.constellation_ai_send),
                        tint = OracleGold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

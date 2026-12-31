package com.wanbaohe.constellation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSend
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.wanbaohe.base.ui.StreamingMarkdownContent
import com.wanbaohe.constellation.R
import com.wanbaohe.constellation.model.ConstellationUiState
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton

/**
 * 半透明悬浮液态玻璃 AI 星语解读浮层（全量跟随当前系统主题配色）：
 * 仅占据屏幕下半区，保持上方 3D 星空舞台全实时可见，方便直观看到 AI 反向控屏效果。
 */
@Composable
internal fun ConstellationAiOraclePanel(
    state: ConstellationUiState,
    harmony: ConstellationThemeHarmony,
    onAsk: (String) -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit,
    onOpenDeepChat: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onShareTextCard: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val inputState = rememberTextFieldState()
    val scrollState = rememberScrollState()
    val colorScheme = MaterialTheme.colorScheme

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
                        tint = colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.constellation_ai_oracle_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(onClick = onOpenHistory) {
                        Icon(
                            imageVector = Icons.Outlined.LineHistory,
                            contentDescription = stringResource(CoreR.string.ai_history_center_title),
                            tint = colorScheme.onSurface,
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
                            tint = colorScheme.onSurface,
                        )
                    }
                }
            }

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
                            color = colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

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
                                color = colorScheme.error,
                            )
                            state.aiAnswer.isBlank() && state.aiStreaming -> Text(
                                text = stringResource(R.string.constellation_ai_thinking),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                            else -> StreamingMarkdownContent(
                                content = state.aiAnswer,
                                isStreaming = state.aiStreaming,
                                contentColor = colorScheme.onSurface,
                                textStyle = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            if (!state.aiStreaming && state.aiAnswer.isNotBlank()) {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(8.dp)
                        rowGap(6.dp)
                    },
                ) {
                    GlassTonalButton(onClick = onShareTextCard) {
                        Icon(
                            imageVector = Icons.Outlined.LineNote,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = stringResource(R.string.constellation_ai_text_card),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    GlassTonalButton(onClick = onOpenDeepChat) {
                        Icon(
                            imageVector = Icons.Outlined.LineAiChat,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = stringResource(R.string.constellation_ai_followup),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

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
                            color = colorScheme.onSurfaceVariant,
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
                        imageVector = if (state.aiStreaming) Icons.Outlined.LineStop else Icons.Outlined.LineSend,
                        contentDescription = stringResource(
                            if (state.aiStreaming) CoreR.string.ai_duel_stop else R.string.constellation_ai_send
                        ),
                        tint = colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

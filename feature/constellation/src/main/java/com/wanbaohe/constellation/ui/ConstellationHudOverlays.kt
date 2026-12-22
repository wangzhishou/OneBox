package com.wanbaohe.constellation.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.constellation.R
import com.wanbaohe.constellation.model.AiDirectorCue
import com.wanbaohe.constellation.model.AiDirectorStatus
import com.wanbaohe.constellation.model.ConstellationUiState
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.MansionProfile
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import java.util.Locale

@Composable
internal fun CelestialStageHeader(
    state: ConstellationUiState,
    harmony: ConstellationThemeHarmony,
    onHeaderClick: () -> Unit,
    onFocusStar: (Int) -> Unit,
    onTodayMansionClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isChinese = Locale.getDefault().language.startsWith("zh")
    val colorScheme = MaterialTheme.colorScheme
    val primaryText = colorScheme.onSurface
    val subtleText = colorScheme.onSurfaceVariant
    val accentColor = colorScheme.primary
    val tertiaryColor = colorScheme.tertiary

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StarGlassPanel(
            style = GlassStyle.Thin,
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onHeaderClick),
        ) {
            if (state.skySystem == SkySystem.EASTERN_MANSIONS && state.mode != ConstellationStageMode.SYNASTRY) {
                val m = state.activeMansion
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = m.charZh,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                    )
                    Column {
                        Text(
                            text = if (isChinese) "${m.charZh}宿 · ${m.determinantStarZh}" else "${m.pinyin} (${m.charZh}) · ${m.determinantStarEn}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${stringResource(fourSymbolLabelRes(m.symbol))} · ${stringResource(R.string.constellation_ly_format, m.distanceLy)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = subtleText,
                            maxLines = 1,
                        )
                    }
                }
            } else if (state.mode == ConstellationStageMode.SYNASTRY) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = zodiacLineIcon(state.activeSign.index),
                        contentDescription = null,
                        tint = harmony.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "${stringResource(zodiacNameRes(state.activeSign.index))} × ${stringResource(zodiacNameRes(state.partnerSign.index))}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        maxLines = 1,
                    )
                    StarGlassPanel(
                        style = GlassStyle.Medium,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "${state.synastry.overallScore}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tertiaryColor,
                        )
                    }
                }
            } else {
                val sign = state.activeSign
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = zodiacLineIcon(sign.index),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp),
                    )
                    Column {
                        Text(
                            text = "${stringResource(zodiacNameRes(sign.index))} · ${stringResource(elementLabelRes(sign.element))}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText,
                            maxLines = 1,
                        )
                        val alphaLabel = if (isChinese) sign.alphaStar.nameZh else sign.alphaStar.nameEn
                        Text(
                            text = "${sign.startMonth}/${sign.startDay}–${sign.endMonth}/${sign.endDay} · $alphaLabel (${stringResource(R.string.constellation_ly_format, sign.alphaStar.distanceLy)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 单星座模式下可点击的真实主星光年胶囊条
        if (state.mode == ConstellationStageMode.CONSTELLATION && state.skySystem == SkySystem.WESTERN_ZODIAC) {
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                items(
                    state.activeSign.stars,
                    key = { "${state.activeSign.index}_${it.index}" },
                    contentType = { "star" },
                ) { star ->
                    val focused = state.focusedStarIndex == star.index
                    val starName = if (isChinese) star.nameZh else star.nameEn
                    StarGlassPanel(
                        style = if (focused) GlassStyle.Medium else GlassStyle.Thin,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                onFocusStar(star.index)
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineStar,
                                contentDescription = null,
                                tint = if (focused) accentColor else subtleText,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "$starName · ${star.distanceLy} ly",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (focused) accentColor else primaryText,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 东方二十八星宿模式下，若当前正好是今日值宿，展示可点跳万年历的微徽章
        val dutyMansionIdx = state.todayAlmanac?.mansionIndex
        if (state.skySystem == SkySystem.EASTERN_MANSIONS &&
            state.mode != ConstellationStageMode.SYNASTRY &&
            dutyMansionIdx != null &&
            dutyMansionIdx == state.activeMansion.index
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            StarGlassPanel(
                style = GlassStyle.Thin,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onTodayMansionClick),
            ) {
                Text(
                    text = stringResource(R.string.constellation_today_mansion_badge_fmt, state.activeMansion.charZh),
                    style = MaterialTheme.typography.labelSmall,
                    color = tertiaryColor,
                    maxLines = 1,
                )
            }
        }

        // AI 反向控屏导演实时提示条
        AnimatedVisibility(
            visible = state.aiDirectorStatus != null && state.aiDirectorStatus.cue !is AiDirectorCue.ClearMood,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
        ) {
            state.aiDirectorStatus?.let { status ->
                Spacer(modifier = Modifier.height(8.dp))
                AiDirectorBadge(status = status, accentColor = tertiaryColor)
            }
        }
    }
}

@Composable
private fun AiDirectorBadge(
    status: AiDirectorStatus,
    accentColor: androidx.compose.ui.graphics.Color,
) {
    val label = when (val cue = status.cue) {
        is AiDirectorCue.FocusStar -> stringResource(R.string.constellation_ai_cue_focus_star, cue.label)
        is AiDirectorCue.MorphDepth -> stringResource(R.string.constellation_ai_cue_depth, (cue.targetDepth * 100).toInt())
        is AiDirectorCue.SetMood -> stringResource(R.string.constellation_ai_cue_mood, cue.moodKey)
        AiDirectorCue.OrbitRing -> stringResource(R.string.constellation_ai_cue_ring)
        AiDirectorCue.SynastryPulse -> stringResource(R.string.constellation_ai_cue_synastry)
        AiDirectorCue.EnergyBurst -> stringResource(R.string.constellation_ai_cue_burst)
        AiDirectorCue.ClearMood -> ""
    }
    if (label.isBlank()) return
    StarGlassPanel(
        style = GlassStyle.Medium,
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineAutoFix,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 陀螺仪免摄像头寻星准星 + 实时锁定星座/星宿卡片（跟随主题色与互补色）
 */
@Composable
internal fun GyroSkyReticleOverlay(
    skySystem: SkySystem,
    harmony: ConstellationThemeHarmony,
    lockedZodiac: ZodiacProfile,
    lockedMansion: MansionProfile,
    lockedAngleDeg: Float,
    onLockAndInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isChinese = Locale.getDefault().language.startsWith("zh")
    val colorScheme = MaterialTheme.colorScheme
    val isLocked = lockedAngleDeg < 22f
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(112.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(112.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val ringColor = if (isLocked) harmony.complementary else harmony.primary.copy(alpha = 0.65f)
                drawCircle(color = ringColor, radius = size.minDimension * 0.44f, style = Stroke(width = 1.5.dp.toPx()))
                drawCircle(color = ringColor.copy(alpha = 0.35f), radius = size.minDimension * 0.22f, style = Stroke(width = 1.dp.toPx()))
                val tick = 10.dp.toPx()
                val gap = 16.dp.toPx()
                drawLine(ringColor, Offset(center.x - gap - tick, center.y), Offset(center.x - gap, center.y), strokeWidth = 1.5.dp.toPx())
                drawLine(ringColor, Offset(center.x + gap, center.y), Offset(center.x + gap + tick, center.y), strokeWidth = 1.5.dp.toPx())
                drawLine(ringColor, Offset(center.x, center.y - gap - tick), Offset(center.x, center.y - gap), strokeWidth = 1.5.dp.toPx())
                drawLine(ringColor, Offset(center.x, center.y + gap), Offset(center.x, center.y + gap + tick), strokeWidth = 1.5.dp.toPx())
                drawCircle(color = harmony.inverted, radius = 2.5.dp.toPx(), center = center)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        StarGlassPanel(
            style = GlassStyle.Medium,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onLockAndInspect),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (skySystem == SkySystem.WESTERN_ZODIAC) {
                    Icon(
                        imageVector = zodiacLineIcon(lockedZodiac.index),
                        contentDescription = null,
                        tint = harmony.complementary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(zodiacNameRes(lockedZodiac.index)),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.constellation_gyro_tap_inspect),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = lockedMansion.charZh,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = harmony.complementary,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Column {
                        Text(
                            text = if (isChinese) "${lockedMansion.charZh}宿 · ${lockedMansion.determinantStarZh}" else "${lockedMansion.pinyin} · ${lockedMansion.determinantStarEn}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.constellation_gyro_tap_inspect),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

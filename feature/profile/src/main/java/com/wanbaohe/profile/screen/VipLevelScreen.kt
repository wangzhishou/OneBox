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

package com.wanbaohe.profile.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWorkspacePremium
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.profile.ui.AboutGlassCard
import com.wanbaohe.profile.ui.AboutSectionTitle
import java.math.BigDecimal


data class VipLevelInfo(
    val level: Int,
    val nameRes: Int,
    val descRes: Int,
    val requiredAmount: Double,
)

val vipLevelList: List<VipLevelInfo> = listOf(
    VipLevelInfo(0, R.string.vip_level_0_name, R.string.vip_level_0_desc, 0.0),
    VipLevelInfo(1, R.string.vip_level_1_name, R.string.vip_level_1_desc, 0.01),
    VipLevelInfo(2, R.string.vip_level_2_name, R.string.vip_level_2_desc, 6.0),
    VipLevelInfo(3, R.string.vip_level_3_name, R.string.vip_level_3_desc, 30.0),
    VipLevelInfo(4, R.string.vip_level_4_name, R.string.vip_level_4_desc, 100.0),
    VipLevelInfo(5, R.string.vip_level_5_name, R.string.vip_level_5_desc, 300.0),
    VipLevelInfo(6, R.string.vip_level_6_name, R.string.vip_level_6_desc, 600.0),
    VipLevelInfo(7, R.string.vip_level_7_name, R.string.vip_level_7_desc, 1200.0),
    VipLevelInfo(8, R.string.vip_level_8_name, R.string.vip_level_8_desc, 3000.0),
    VipLevelInfo(9, R.string.vip_level_9_name, R.string.vip_level_9_desc, 6000.0),
)

internal fun formatVipRechargeAmount(amount: Double): String =
    BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()

internal fun vipProgressFraction(currentLevel: Int, totalRecharged: Double): Float {
    if (currentLevel <= 0) return if (totalRecharged >= 0.01) 1f else 0f
    val currentRequired = vipLevelList.getOrNull(currentLevel)?.requiredAmount ?: 0.0
    val nextRequired = vipLevelList.getOrNull(currentLevel + 1)?.requiredAmount ?: return 1f
    val range = nextRequired - currentRequired
    if (range <= 0.0) return 1f
    return ((totalRecharged - currentRequired) / range).coerceIn(0.0, 1.0).toFloat()
}

@Composable
fun VipLevelScreen(
    onGoBack: () -> Unit = {}
) {
    val loginState = LocalLoginState.current
    val currentLevel = loginState.vipLevel
    val totalRecharged = loginState.totalRechargeAmount

    BaseScreen(
        title = stringResource(id = R.string.vip_level_title),
        onGoBack = onGoBack,
        supportGlassEffect = true,
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                horizontal = AppTheme.dimens.pageHorizontal,
                vertical = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Current level hero card
            item(key = "current_level", contentType = "hero") {
                VipCurrentLevelCard(
                    currentLevel = currentLevel,
                    totalRecharged = totalRecharged,
                )
            }

            // Progress to next level
            if (currentLevel < vipLevelList.last().level) {
                item(key = "progress", contentType = "progress") {
                    VipProgressCard(
                        currentLevel = currentLevel,
                        totalRecharged = totalRecharged,
                    )
                }
            }

            // Section header
            item(key = "section_header", contentType = "header") {
                Spacer(modifier = Modifier.height(4.dp))
                AboutSectionTitle(
                    text = stringResource(R.string.vip_level_description),
                )
            }

            // Level list
            items(
                items = vipLevelList,
                key = { it.level },
                contentType = { "level_item" },
            ) { levelInfo ->
                VipLevelItem(
                    levelInfo = levelInfo,
                    isCurrentLevel = levelInfo.level == currentLevel,
                    isUnlocked = levelInfo.level <= currentLevel,
                )
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VipCurrentLevelCard(
    currentLevel: Int,
    totalRecharged: Double,
) {
    val levelInfo = vipLevelList.getOrNull(currentLevel) ?: vipLevelList[0]

    AboutGlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Level badge
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .glassBackground(
                        style = GlassStyle.Medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWorkspacePremium,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "${stringResource(R.string.vip_level_current)} · VIP $currentLevel",
                style = MaterialTheme.typography.labelLarge.copy(
                    letterSpacing = 2.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(levelInfo.nameRes),
                style = MaterialTheme.typography.headlineMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(levelInfo.descRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(
                    R.string.vip_level_recharge_from_zero,
                    formatVipRechargeAmount(totalRecharged)
                ),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VipProgressCard(
    currentLevel: Int,
    totalRecharged: Double,
) {
    val nextLevel = currentLevel + 1
    val nextLevelInfo = vipLevelList.getOrNull(nextLevel) ?: vipLevelList.last()
    val nextRequired = nextLevelInfo.requiredAmount

    val progress = vipProgressFraction(currentLevel, totalRecharged)

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "vip_progress",
    )

    val remaining = (nextRequired - totalRecharged).coerceAtLeast(0.0)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "VIP $currentLevel",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "VIP $nextLevel",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            GlassLinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(ThemeCorners(OneBoxDesignSystem.pillRadius)),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
                strokeCap = StrokeCap.Round,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (currentLevel == 0) {
                    stringResource(com.wanbaohe.profile.R.string.vip_level_any_recharge_progress)
                } else {
                    stringResource(
                        R.string.vip_level_next_level_progress,
                        formatVipRechargeAmount(remaining)
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VipLevelItem(
    levelInfo: VipLevelInfo,
    isCurrentLevel: Boolean,
    isUnlocked: Boolean,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = if (isCurrentLevel) GlassStyle.Thick else GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Level number badge
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .glassBackground(
                        style = GlassStyle.Medium,
                        color = if (isUnlocked) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = CircleShape,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isUnlocked && !isCurrentLevel) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    Text(
                        text = "${levelInfo.level}",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = if (isUnlocked) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(levelInfo.nameRes),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = if (isCurrentLevel) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                    )
                    if (isCurrentLevel) {
                        Box(
                            modifier = Modifier
                                .glassBackground(
                                    style = GlassStyle.Medium,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = ThemeCorners(4.dp),
                                    borderWidth = 0.dp,
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(com.wanbaohe.profile.R.string.vip_level_current_tag),
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = stringResource(levelInfo.descRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = when (levelInfo.level) {
                    0 -> stringResource(R.string.price_free)
                    1 -> stringResource(com.wanbaohe.profile.R.string.vip_level_any_recharge)
                    else -> stringResource(
                        com.wanbaohe.profile.R.string.vip_level_required_amount,
                        levelInfo.requiredAmount.toInt(),
                    )
                },
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = if (isUnlocked) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

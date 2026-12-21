package com.wanbaohe.constellation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.wanbaohe.constellation.R
import com.wanbaohe.constellation.data.ConstellationCatalog
import com.wanbaohe.core.interfaces.constellation.BirthSkyProfile
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton

@Composable
internal fun BirthSkyPickerSheet(
    visible: Boolean,
    currentBirthSky: BirthSkyProfile,
    onDismiss: () -> Unit,
    onApply: (year: Int, month: Int, day: Int, hour: Int) -> Unit,
) {
    var year by remember(currentBirthSky) { mutableIntStateOf(currentBirthSky.year) }
    var month by remember(currentBirthSky) { mutableIntStateOf(currentBirthSky.month) }
    var day by remember(currentBirthSky) { mutableIntStateOf(currentBirthSky.day) }
    var hour by remember(currentBirthSky) { mutableIntStateOf(currentBirthSky.hour) }

    val previewSign = remember(month, day) { ConstellationCatalog.zodiacForDate(month, day) }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineCalendar,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.constellation_birth_sky_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NumberStepperRow(
                    label = stringResource(R.string.constellation_birth_year),
                    value = year,
                    min = 1920,
                    max = 2035,
                    onValueChange = { year = it },
                )
                NumberStepperRow(
                    label = stringResource(R.string.constellation_birth_month),
                    value = month,
                    min = 1,
                    max = 12,
                    onValueChange = {
                        month = it
                        day = day.coerceAtMost(maxDaysInMonth(year, month))
                    },
                )
                NumberStepperRow(
                    label = stringResource(R.string.constellation_birth_day),
                    value = day,
                    min = 1,
                    max = maxDaysInMonth(year, month),
                    onValueChange = { day = it },
                )
                NumberStepperRow(
                    label = stringResource(R.string.constellation_birth_hour),
                    value = hour,
                    min = 0,
                    max = 23,
                    onValueChange = { hour = it },
                )

                StarGlassPanel(
                    style = GlassStyle.Medium,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = zodiacLineIcon(previewSign.index),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                        Column {
                            Text(
                                text = "${stringResource(zodiacNameRes(previewSign.index))} · ${stringResource(elementLabelRes(previewSign.element))}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.constellation_birth_sky_preview_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    GlassButton(
                        onClick = { onApply(year, month, day, hour) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineAutoFix,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = stringResource(R.string.constellation_birth_sky_apply))
                    }
                }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun NumberStepperRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
) {
    StarGlassPanel(
        style = GlassStyle.Thin,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassTonalButton(
                    onClick = { onValueChange((value - 1).coerceAtLeast(min)) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(text = "−")
                }
                Text(
                    text = value.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                GlassTonalButton(
                    onClick = { onValueChange((value + 1).coerceAtMost(max)) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(text = "+")
                }
            }
        }
    }
}

private fun maxDaysInMonth(year: Int, month: Int): Int = when (month) {
    2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
    4, 6, 9, 11 -> 30
    else -> 31
}

@Composable
internal fun SynastryPartnerSheet(
    visible: Boolean,
    primarySign: ZodiacProfile,
    currentPartner: ZodiacProfile,
    allZodiacs: List<ZodiacProfile>,
    onDismiss: () -> Unit,
    onSelectPartner: (Int) -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.constellation_pick_partner_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        sheetContent = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .navigationBarsPadding(),
            ) {
                items(allZodiacs, key = { it.index }) { zodiac ->
                    val selected = zodiac.index == currentPartner.index
                    val score = remember(primarySign.index, zodiac.index) {
                        ConstellationCatalog.computeSynastry(primarySign.index, zodiac.index).overallScore
                    }
                    StarGlassPanel(
                        style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectPartner(zodiac.index) },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = zodiacLineIcon(zodiac.index),
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = stringResource(zodiacNameRes(zodiac.index)),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$score%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
    )
}

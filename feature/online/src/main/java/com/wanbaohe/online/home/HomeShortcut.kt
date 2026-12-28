package com.wanbaohe.online.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.wanbaohe.base.ui.card.CardDropdownMenu
import com.wanbaohe.base.ui.card.TonalCardIcon
import com.wanbaohe.base.ui.card.TonalCardPalette
import com.wanbaohe.base.ui.icon.BuildCustomIcon
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground

enum class HomeCardRole { Catalog, Recent, Pinned }

@Composable
internal fun HomeShortcut(
    entry: ItemWithCategoriesAndStats,
    role: HomeCardRole,
    palette: TonalCardPalette,
    modifier: Modifier,
    onClick: () -> Unit,
    menu: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val item = entry.item
    var expanded by remember(item.id) { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val recent = role == HomeCardRole.Recent
    val shape = MaterialTheme.shapes.medium
    val container = if (recent) modifier else modifier.glassBackground(
        shape = shape,
        color = palette.containerColor,
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    )
    Box(
        container.clip(shape).combinedClickable(
            role = Role.Button,
            onClick = onClick,
            onLongClick = {
                AppSharedStorage.markOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_CARD_LONG_PRESS)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                expanded = true
            },
        )
    ) {
        @Composable
        fun leading() {
            Box {
                TonalCardIcon(palette, size = if (recent) 38.dp else 32.dp) { iconModifier, tint ->
                    BuildCustomIcon(
                        iconName = item.iconName,
                        fallbackName = item.title,
                        modifier = iconModifier,
                        tint = tint,
                    )
                }
                if (entry.requiresAuth) {
                    Icon(
                        imageVector = Icons.Outlined.LineLock,
                        contentDescription = stringResource(R.string.item_locked_preview),
                        modifier = Modifier.align(Alignment.BottomEnd).size(13.dp),
                        tint = palette.iconContentColor,
                    )
                }
            }
        }
        if (recent) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                leading()
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.titleColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                leading()
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (expanded) CardDropdownMenu(onDismiss = { expanded = false }, content = menu)
    }
}

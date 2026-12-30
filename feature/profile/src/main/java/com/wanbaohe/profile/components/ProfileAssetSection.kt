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

package com.wanbaohe.profile.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.CompactItemGroup
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.profile.service.ProfileAssetStatsService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.text.NumberFormat

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ProfileAssetStatsEntryPoint {
    fun assetStatsService(): ProfileAssetStatsService
}

private data class Asset(
    val label: String,
    val icon: ImageVector,
    val value: String?,
    val open: () -> Unit,
)

@Composable
internal fun ProfileAssetSection() {
    val app = LocalContext.current.applicationContext
    val service = remember(app) {
        EntryPointAccessors.fromApplication(app, ProfileAssetStatsEntryPoint::class.java).assetStatsService()
    }
    val login = LocalLoginState.current
    val settings = LocalSettingsState.current
    val navigate = LocalOnNavigate.current
    val favorites by remember(service) { service.observeVisibleFavoritedCount() }.collectAsState(initial = null)
    val recent by remember(service) { service.observeRecentActivityCount() }.collectAsState(initial = null)
    val folder by produceState<ProfileAssetStatsService.FolderSummary?>(null, settings.saveFolderUri) {
        value = null
        value = service.folderSummary()
    }
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val pointsLabel = if (login.isLogin) R.string.profile_stats_points else R.string.profile_stats_points_earn_hint
    val assets = listOf(
        Asset(
            stringResource(pointsLabel), Icons.Outlined.LineMedal,
            if (login.isLogin) formatter.format(login.points) else null,
        ) { navigate(Screen.BuyCoffee()) },
        Asset(
            stringResource(R.string.profile_stats_files), Icons.Outlined.LineFolder,
            folder?.let { it.count?.let(formatter::format) ?: stringResource(R.string.profile_asset_unavailable) },
        ) {
            // 核验失败时打开浏览器默认位置，避免再次访问已失效的授权目录。
            navigate(Screen.FileBrowser(if (folder == null) settings.saveFolderUri else folder?.uri))
        },
        Asset(
            stringResource(R.string.favorite_description), Icons.Outlined.LineFavorite,
            favorites?.let(formatter::format),
        ) { navigate(Screen.Favorites()) },
        Asset(
            stringResource(R.string.recent_activity_title), Icons.Outlined.LineHistory,
            recent?.let(formatter::format),
        ) { navigate(Screen.RecentActivity()) },
    )
    if (settings.itemListStyle == ItemListStyle.Columns) {
        AssetStrip(assets)
    } else {
        val capsule = settings.itemListStyle == ItemListStyle.Capsule
        CompactItemGroup(count = assets.size) { index, cell ->
            val palette = TonalCardPaletteDefaults.forIndex(index)
            GlassSurface(
                modifier = cell,
                shape = if (capsule) OneBoxDesignSystem.pillShape else TonalCardPaletteDefaults.shape,
                style = if (capsule) GlassStyle.Regular else GlassStyle.Thin,
                color = palette.containerColor,
                borderWidth = 0.dp,
            ) {
                AssetCell(assets[index], index, capsule)
            }
        }
    }
}

@Composable
private fun AssetStrip(assets: List<Asset>) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        color = TonalCardPaletteDefaults.forIndex(0).containerColor,
        style = GlassStyle.Thin,
        shape = OneBoxDesignSystem.sectionCardShape,
        borderWidth = 0.dp,
    ) {
        BoxWithConstraints(Modifier.padding(4.dp)) {
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val minWidth = maxOf(80.dp, 16.dp + 9.dp * assets.maxOf { it.value?.length ?: 0 }) * scale
            val count = when {
                maxWidth >= minWidth * 4 -> 4
                maxWidth >= minWidth * 2 -> 2
                else -> 1
            }
            Grid(
                modifier = Modifier.fillMaxWidth(),
                config = { repeat(count) { column(1.fr) } },
            ) {
                assets.forEachIndexed { index, asset -> AssetCell(asset, index) }
            }
        }
    }
}

@Composable
private fun AssetCell(asset: Asset, index: Int, capsule: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val secondary = MaterialTheme.typography.bodySmall.copy(
        color = colors.onSurfaceVariant, fontFeatureSettings = "tnum",
    ).toSpanStyle()
    val text = remember(asset.label, asset.value, secondary) {
        buildAnnotatedString {
            append(asset.label)
            asset.value?.let { value ->
                withStyle(secondary) {
                    append("  ")
                    append(value)
                }
            }
        }
    }
    if (capsule) {
        val palette = TonalCardPaletteDefaults.forIndex(index)
        val tint = if (index == 0) colors.primary else colors.onSurface
        Row(
            modifier = Modifier.clip(OneBoxDesignSystem.pillShape)
                .clickable(role = Role.Button, onClick = asset.open)
                .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(asset.icon, null, Modifier.size(18.dp), palette.iconContentColor)
            Text(text, style = MaterialTheme.typography.labelLarge, color = tint)
        }
    } else {
        ProfileGridCell(
            text = text,
            icon = asset.icon,
            themeIndex = index,
            emphasized = index == 0,
            onClick = asset.open,
        )
    }
}

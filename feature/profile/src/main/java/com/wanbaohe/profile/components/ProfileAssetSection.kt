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
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val value: String,
    val isAction: Boolean = false,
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
    val pending = stringResource(R.string.profile_asset_unavailable)
    val fileCount = folder?.count
    val assets = listOf(
        Asset(
            stringResource(R.string.profile_stats_points), Icons.Outlined.LineMedal,
            if (login.isLogin) formatter.format(login.points) else stringResource(R.string.profile_stats_earn),
            isAction = !login.isLogin,
        ) { navigate(Screen.BuyCoffee()) },
        Asset(
            stringResource(R.string.profile_stats_files), Icons.Outlined.LineFolder,
            when {
                fileCount != null -> formatter.format(fileCount)
                folder == null -> pending
                else -> stringResource(R.string.manage)
            },
            isAction = folder != null && fileCount == null,
        ) {
            // 核验失败时打开浏览器默认位置，避免再次访问已失效的授权目录。
            navigate(Screen.FileBrowser(if (folder == null) settings.saveFolderUri else folder?.uri))
        },
        Asset(
            stringResource(R.string.favorite_description), Icons.Outlined.LineFavorite,
            favorites?.let(formatter::format) ?: pending,
        ) { navigate(Screen.Favorites()) },
        Asset(
            stringResource(R.string.recent_activity_title), Icons.Outlined.LineHistory,
            recent?.let(formatter::format) ?: pending,
        ) { navigate(Screen.RecentActivity()) },
    )
    val style = settings.itemListStyle
    if (style == ItemListStyle.Columns) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            color = TonalCardPaletteDefaults.forIndex(0).containerColor,
            style = GlassStyle.Thin,
            shape = OneBoxDesignSystem.sectionCardShape,
            borderWidth = 0.dp,
        ) {
            AssetGrid(assets, style, Modifier.padding(4.dp))
        }
    } else {
        AssetGrid(assets, style)
    }
}

@Composable
private fun AssetGrid(assets: List<Asset>, style: ItemListStyle, modifier: Modifier = Modifier) {
    val strip = style == ItemListStyle.Columns
    val capsule = style == ItemListStyle.Capsule
    val spacing = if (strip) 0.dp else 8.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // 按可用宽度和字号成对换行，计数加载或位数改变时不移动入口。
        val minWidth = (if (capsule) 112.dp else 76.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val columns = when {
            maxWidth >= minWidth * 4 + spacing * 3 -> 4
            maxWidth >= minWidth * 2 + spacing -> 2
            else -> 1
        }
        Grid(
            modifier = Modifier.fillMaxWidth(),
            config = {
                repeat(columns) { column(minmax(0.dp, 1.fr)) }
                gap(spacing)
            },
        ) {
            assets.forEachIndexed { index, asset ->
                if (strip) {
                    AssetCell(asset, index)
                } else {
                    GlassSurface(
                        shape = if (capsule) OneBoxDesignSystem.pillShape else TonalCardPaletteDefaults.shape,
                        style = if (capsule) GlassStyle.Regular else GlassStyle.Thin,
                        color = TonalCardPaletteDefaults.forIndex(index).containerColor,
                        borderWidth = 0.dp,
                    ) {
                        AssetCell(asset, index, capsule)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetCell(asset: Asset, index: Int, capsule: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val palette = TonalCardPaletteDefaults.forIndex(index)
    val typography = MaterialTheme.typography
    val shape = if (capsule) OneBoxDesignSystem.pillShape else MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Button, onClick = asset.open)
            .heightIn(min = 72.dp)
            .padding(horizontal = if (capsule) 16.dp else 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(asset.icon, null, Modifier.size(16.dp), palette.iconContentColor)
            Text(
                text = asset.label,
                style = typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.5.sp, maxFontSize = 11.sp),
            )
        }
        Text(
            text = asset.value,
            style = if (asset.isAction) {
                typography.titleSmallEmphasized
            } else {
                typography.titleMediumEmphasized.copy(fontFeatureSettings = "tnum")
            },
            color = if (index == 0) colors.onPrimaryContainer else colors.onSurface,
            maxLines = 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 10.sp,
                maxFontSize = if (asset.isAction) 14.sp else 18.sp,
            ),
        )
    }
}

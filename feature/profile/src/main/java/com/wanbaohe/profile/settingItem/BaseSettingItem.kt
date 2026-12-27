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

package com.wanbaohe.profile.settingItem

import com.shifenmiao.common.components.CompactSetting
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.network.update.OpenSourceReleaseEntryPoint
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.feature.settings.presentation.screenLogic.SettingsComponent
import com.wanbaohe.core.ui.utils.helper.ContextUtils.getCurrentLocaleString
import com.wanbaohe.core.ui.utils.helper.toUiPath
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxListItem
import com.wanbaohe.core.ui.widget.system.OneBoxThemedIconBadge
import com.wanbaohe.profile.model.ProfileSetting
import dagger.hilt.android.EntryPointAccessors

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BaseSettingItem(
    modifier: Modifier,
    setting: ProfileSetting,
    themeIndex: Int = 0,
    onclick: () -> Unit = {},
    settingsComponent: SettingsComponent,
    appComponent: AppComponent? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val settingsState = LocalSettingsState.current
    val icon = if (setting.drawableIcon != 0) ImageVector.vectorResource(setting.drawableIcon) else setting.icon
    if (settingsState.itemListStyle != ItemListStyle.Columns) {
        CompactSetting(
            title = stringResource(setting.title),
            icon = icon,
            themeIndex = themeIndex,
            modifier = modifier,
            onClick = onclick,
            control = trailingContent,
        )
        return
    }
    val context = LocalContext.current
    var subtitle = stringResource(setting.subtitle)
    // 有新版本时把副标题染成主题色并加粗：默认就比灰字显眼，无需用户点开任何东西
    var emphasizeSubtitle = false
    val currentFolderUri = settingsState.saveFolderUri
    when (setting) {
        ProfileSetting.FontFamilySetting -> {
            subtitle = settingsState.font.name ?: stringResource(R.string.system)
        }

        ProfileSetting.ClearCache -> {
            subtitle = settingsComponent.getReadableCacheSize()
        }

        ProfileSetting.FolderSetting -> {
            subtitle = currentFolderUri?.toUiPath(
                context = context,
                default = stringResource(R.string.unspecified)
            )
                ?: stringResource(R.string.default_folder)
        }

        ProfileSetting.LanguageSetting -> {
            subtitle = context.getCurrentLocaleString()
        }

        ProfileSetting.AIModelWorkSettings -> {
            val engine = appComponent?.aiEngineManager?.currentAIEngine?.collectAsState()
            subtitle = engine?.value?.let {
                val modelName = it.model.name
                if (modelName.isNotBlank() && modelName != it.title) {
                    "${it.title} · $modelName"
                } else {
                    it.title
                }
            } ?: ""
        }

        ProfileSetting.UpdateSetting -> {
            val release = remember {
                EntryPointAccessors.fromApplication(
                    context = context.applicationContext,
                    entryPoint = OpenSourceReleaseEntryPoint::class.java,
                ).openSourceReleaseChecker()
            }.latestRelease.collectAsState().value
            release?.let {
                subtitle = if (it.isNewer) {
                    stringResource(CoreR.string.profile_item_open_source_update, it.tag)
                } else {
                    stringResource(CoreR.string.profile_item_open_source_latest)
                }
                emphasizeSubtitle = it.isNewer
            }
        }

        else -> {

        }
    }
    OneBoxListItem(
        modifier = modifier,
        onClick = onclick,
        headlineContent = {
            Text(
                text = stringResource(setting.title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = if (subtitle.isNotEmpty()) {
            {
                Text(
                    text = subtitle,
                    style = if (emphasizeSubtitle) {
                        MaterialTheme.typography.labelMediumEmphasized
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = if (emphasizeSubtitle) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            null
        },
        trailingContent = trailingContent ?: {
            Icon(
                modifier = Modifier.size(
                    if (setting.trailingIcon == com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight) {
                        OneBoxDesignSystem.chevronSize
                    } else {
                        16.dp
                    }
                ),
                imageVector = setting.trailingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        leadingContent = {
            OneBoxThemedIconBadge(icon = icon, themeIndex = themeIndex)
        }
    )
}

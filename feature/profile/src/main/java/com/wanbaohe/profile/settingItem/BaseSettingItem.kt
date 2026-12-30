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

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import com.shifenmiao.common.components.CompactSetting
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.network.update.OpenSourceReleaseEntryPoint
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.feature.settings.presentation.screenLogic.SettingsComponent
import com.wanbaohe.core.ui.widget.system.OneBoxSettingRow
import com.wanbaohe.profile.components.ProfileGridCell
import com.wanbaohe.profile.model.ProfileSetting
import dagger.hilt.android.EntryPointAccessors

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
    val style = settingsState.itemListStyle
    val title = stringResource(setting.title)
    val featured = setting == ProfileSetting.AIModelWorkSettings
    if (setting.isShortcut(style)) {
        val short = setting == ProfileSetting.AIPersonalization
        val label = if (short) stringResource(CoreR.string.profile_prompts_short) else title
        ProfileGridCell(
            text = remember(label) { AnnotatedString(label) },
            icon = icon,
            themeIndex = themeIndex,
            modifier = if (short) modifier.semantics { contentDescription = title } else modifier,
            onClick = onclick,
        )
        return
    }
    if (style == ItemListStyle.Capsule || (style == ItemListStyle.Grid && !featured)) {
        CompactSetting(
            title = title,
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
    when (setting) {
        ProfileSetting.FontFamilySetting -> {
            subtitle = settingsState.font.name ?: stringResource(R.string.system)
        }

        ProfileSetting.ImageSourceSetting -> {
            subtitle = stringResource(settingsState.picturePickerMode.title)
        }

        ProfileSetting.ClearCache -> {
            subtitle = produceState("", settingsComponent) {
                value = settingsComponent.getReadableCacheSize()
            }.value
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

        else -> Unit
    }
    val inline = setting == ProfileSetting.ClearCache &&
        LocalDensity.current.fontScale <= 1.15f && subtitle.length <= 14
    OneBoxSettingRow(
        modifier = modifier,
        title = title,
        icon = icon,
        subtitle = if (inline) null else subtitle,
        endValue = if (inline) subtitle else null,
        featured = featured,
        emphasizeSubtitle = emphasizeSubtitle,
        onClick = onclick,
        trailingIcon = setting.trailingIcon,
        control = trailingContent,
    )
}

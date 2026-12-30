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

package com.wanbaohe.lifetime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.lifetime.R
import com.wanbaohe.base.ui.icon.IconRegistry
import com.wanbaohe.base.ui.icon.IconSelector
import com.wanbaohe.base.ui.icon.IconSelectorDisplayMode
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader

@Composable
internal fun EventFormFields(
    name: TextFieldState,
    title: Int,
    placeholder: Int,
    error: Int?,
    icon: String,
    onIcon: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OneBoxSectionHeader(stringResource(title))
        OneBoxOutlinedTextField(
            state = name,
            placeholder = { Text(stringResource(placeholder)) },
            modifier = Modifier.fillMaxWidth(),
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.titleLarge,
            isError = error != null,
            supportingText = if (error != null) ({ Text(stringResource(error)) }) else null
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OneBoxSectionHeader(stringResource(R.string.lifetime_choose_icon))
        IconSelector(
            selectedIconKey = icon, onIconSelected = onIcon,
            iconKeys = IconRegistry.allKeys, displayMode = IconSelectorDisplayMode.ROW,
            modifier = Modifier.height(56.dp)
        )
    }
}

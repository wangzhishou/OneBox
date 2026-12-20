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

package com.shifenmiao.common.localmodel

import androidx.compose.runtime.Composable

import kotlinx.coroutines.flow.Flow

data class BoardGameModelItem(
    val title: String,
    val badge: String,
    val description: String,
    val size: String,
    val progress: Float?,
    val onDownload: () -> Unit,
    val onCancel: () -> Unit,
    val onDelete: () -> Unit,
)

interface BoardGameModelCatalog {
    val sections: List<BoardGameModelSection>
}

interface BoardGameModelSection {
    val key: String
    /** null 表示当前构建未包含引擎。 */
    val installed: Flow<Boolean?>

    @Composable
    fun Content(item: @Composable (BoardGameModelItem) -> Unit)
}

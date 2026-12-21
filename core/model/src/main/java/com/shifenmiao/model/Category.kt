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

package com.shifenmiao.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Parcelize
@Serializable
data class Category(
    val id: Int,
    val name: String = "",
    val canEdit: Boolean = false,
    val source: Source = Source.REMOTE,
    val updatedAt: Long = 0L,
    /** Strapi v5 文档级 cuid；服务端分类定位（chip 过滤等）统一用它，数字 id 重发后会漂移。 */
    @SerialName("documentId")
    val documentId: String? = null,
    /** 服务端分类排序权重（> 0 时按升序排列，0 表示未配置走默认顺序）。 */
    val order: Int = 0,
    /** Unix ms；仅 /api/categories/sync 下发，0 表示服务端已取消发布（删除信号），嵌套在 item.categories 里缺省为 null。 */
    val publishedAt: Long? = null,
) : Parcelable
